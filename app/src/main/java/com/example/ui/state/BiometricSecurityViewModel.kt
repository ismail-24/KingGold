package com.example.ui.state

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.security.AndroidCredentialBiometricGateway
import com.example.security.BiometricAuthGateway
import com.example.security.BiometricCapability
import com.example.security.BiometricPromptRequest
import com.example.security.BiometricSecuritySettings
import com.example.security.BiometricSecurityStore
import com.example.security.BiometricVerificationPurpose
import com.example.security.BiometricVerificationResult
import com.example.security.InMemoryBiometricSecurityStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BiometricSecurityUiState(
    val isLoaded: Boolean = false,
    val settings: BiometricSecuritySettings = BiometricSecuritySettings(),
    val capability: BiometricCapability = BiometricCapability.UNAVAILABLE,
    val isAppLocked: Boolean = false,
    val isAuthenticating: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val needsBiometricEnrollment: Boolean = false,
)

class BiometricSecurityViewModel(
    private val userId: String = "local_user",
    private val store: BiometricSecurityStore = InMemoryBiometricSecurityStore(),
    private val gateway: BiometricAuthGateway = AndroidCredentialBiometricGateway(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(BiometricSecurityUiState())
    val uiState: StateFlow<BiometricSecurityUiState> = _uiState.asStateFlow()

    @Volatile
    private var promptInFlight = false
    private var leftForegroundAtMs: Long? = null

    init {
        viewModelScope.launch {
            val saved = store.readSettings(userId)
            _uiState.update { current ->
                current.copy(
                    isLoaded = true,
                    settings = saved,
                    isAppLocked = saved.appUnlockEnabled,
                )
            }
        }
    }

    fun refreshCapability(context: Context) {
        val capability = gateway.checkCapability(context)
        _uiState.update {
            it.copy(
                capability = capability,
                needsBiometricEnrollment = capability == BiometricCapability.NONE_ENROLLED,
            )
        }
    }

    fun onAppEnteredBackground(nowMs: Long = System.currentTimeMillis()) {
        if (promptInFlight) return
        if (_uiState.value.settings.appUnlockEnabled) {
            leftForegroundAtMs = nowMs
        }
    }

    fun onAppReturnedForeground(nowMs: Long = System.currentTimeMillis()) {
        val backgroundAt = leftForegroundAtMs ?: return
        leftForegroundAtMs = null
        if (promptInFlight) return
        if (_uiState.value.settings.appUnlockEnabled && (nowMs - backgroundAt) >= RE_LOCK_GRACE_MS) {
            _uiState.update { it.copy(isAppLocked = true, errorMessage = null) }
        }
    }

    fun lockAppNow() {
        if (_uiState.value.settings.appUnlockEnabled) {
            _uiState.update { it.copy(isAppLocked = true, errorMessage = null, statusMessage = null) }
        }
    }

    fun clearFeedbackMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun unlockAppWithBiometrics(context: Context, isArabic: Boolean = true) {
        runUnlockVerification(
            context = context,
            useCredentialManager = false,
            isArabic = isArabic,
        )
    }

    fun unlockAppWithCredentialManager(context: Context, isArabic: Boolean = true) {
        runUnlockVerification(
            context = context,
            useCredentialManager = true,
            isArabic = isArabic,
        )
    }

    fun enableOrToggleAppLock(context: Context, enabled: Boolean, isArabic: Boolean = true) {
        if (!enabled) {
            persistSettings(_uiState.value.settings.copy(appUnlockEnabled = false))
            _uiState.update {
                it.copy(
                    isAppLocked = false,
                    statusMessage = if (isArabic) "تم تعطيل قفل التطبيق بالبصمة." else "Biometric app lock disabled.",
                    errorMessage = null,
                )
            }
            return
        }

        if (_uiState.value.isAuthenticating) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthenticating = true, errorMessage = null, statusMessage = null) }
            val request = BiometricPromptRequest(
                purpose = BiometricVerificationPurpose.SECURITY_ENROLLMENT_CHECK,
                titleAr = "تفعيل قفل KingGold بالبصمة",
                titleEn = "Enable KingGold Biometric Lock",
                subtitleAr = "تحقق بالبصمة أو التعرف على الوجه لتأمين فتح التطبيق.",
                subtitleEn = "Verify with Fingerprint or Face Unlock to protect app access.",
                isArabic = isArabic,
            )
            val result = executePrompt(context, request, useCredentialManager = false)
            when (result) {
                is BiometricVerificationResult.Verified -> {
                    val label = if (isArabic) result.methodLabelAr else result.methodLabelEn
                    persistSettings(
                        _uiState.value.settings.copy(
                            appUnlockEnabled = true,
                            lastVerifiedMethodLabel = label,
                        ),
                    )
                    _uiState.update {
                        it.copy(
                            isAuthenticating = false,
                            isAppLocked = false,
                            needsBiometricEnrollment = false,
                            statusMessage = if (isArabic) {
                                "تم تفعيل قفل التطبيق ($label)"
                            } else {
                                "Biometric app lock enabled ($label)"
                            },
                        )
                    }
                }

                BiometricVerificationResult.Cancelled -> {
                    _uiState.update {
                        it.copy(
                            isAuthenticating = false,
                            errorMessage = if (isArabic) "تم إلغاء التحقق. لم يتم تفعيل قفل التطبيق." else "Verification cancelled. App lock was not enabled.",
                        )
                    }
                }

                is BiometricVerificationResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isAuthenticating = false,
                            needsBiometricEnrollment = result.needsEnrollment,
                            errorMessage = if (isArabic) result.messageAr else result.messageEn,
                        )
                    }
                }
            }
        }
    }

    fun setConfirmHighValueTrades(enabled: Boolean, isArabic: Boolean = true) {
        persistSettings(_uiState.value.settings.copy(confirmHighValueTrades = enabled))
        _uiState.update {
            it.copy(
                statusMessage = if (enabled) {
                    if (isArabic) "تم تفعيل تأكيد البصمة للصفقات عالية القيمة." else "Biometric confirmation enabled for high-value trades."
                } else {
                    if (isArabic) "تم إيقاف تأكيد البصمة للصفقات عالية القيمة." else "Biometric confirmation disabled for high-value trades."
                },
                errorMessage = null,
            )
        }
    }

    fun setHighValueThresholdEgp(thresholdEgp: Double) {
        if (thresholdEgp <= 0.0) return
        persistSettings(_uiState.value.settings.copy(highValueThresholdEgp = thresholdEgp))
    }

    fun testBiometricOrCredentialManager(
        context: Context,
        useCredentialManager: Boolean,
        isArabic: Boolean = true,
    ) {
        if (_uiState.value.isAuthenticating) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthenticating = true, errorMessage = null, statusMessage = null) }
            val request = BiometricPromptRequest(
                purpose = BiometricVerificationPurpose.SECURITY_ENROLLMENT_CHECK,
                titleAr = if (useCredentialManager) "التحقق عبر Credential Manager" else "اختبار البصمة / الوجه",
                titleEn = if (useCredentialManager) "Android Credential Manager Check" else "Test Fingerprint / Face Unlock",
                subtitleAr = "تأكيد جاهزية وسيلة التحقق الحيوي أو بيانات الاعتماد.",
                subtitleEn = "Verify your biometric sensor or saved Credential Manager identity.",
                isArabic = isArabic,
            )
            when (val result = executePrompt(context, request, useCredentialManager = useCredentialManager)) {
                is BiometricVerificationResult.Verified -> {
                    val label = if (isArabic) result.methodLabelAr else result.methodLabelEn
                    persistSettings(_uiState.value.settings.copy(lastVerifiedMethodLabel = label))
                    _uiState.update {
                        it.copy(
                            isAuthenticating = false,
                            needsBiometricEnrollment = false,
                            statusMessage = if (isArabic) "نجح التحقق عبر: $label" else "Verified via: $label",
                        )
                    }
                }

                BiometricVerificationResult.Cancelled -> {
                    _uiState.update {
                        it.copy(
                            isAuthenticating = false,
                            errorMessage = if (isArabic) "تم إلغاء عملية التحقق." else "Verification cancelled.",
                        )
                    }
                }

                is BiometricVerificationResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isAuthenticating = false,
                            needsBiometricEnrollment = result.needsEnrollment,
                            errorMessage = if (isArabic) result.messageAr else result.messageEn,
                        )
                    }
                }
            }
        }
    }

    suspend fun verifyHighValueTrade(
        context: Context,
        symbol: String,
        actionLabelAr: String,
        actionLabelEn: String,
        formattedTotalAr: String,
        formattedTotalEn: String,
        useCredentialManager: Boolean = false,
        isArabic: Boolean = true,
    ): BiometricVerificationResult {
        _uiState.update { it.copy(isAuthenticating = true, errorMessage = null, statusMessage = null) }
        val request = BiometricPromptRequest(
            purpose = BiometricVerificationPurpose.HIGH_VALUE_TRADE,
            titleAr = "تأكيد صفقة عالية القيمة · $symbol",
            titleEn = "Confirm High-Value Trade · $symbol",
            subtitleAr = "$actionLabelAr بقيمة $formattedTotalAr — يلزم تأكيد البصمة أو الوجه.",
            subtitleEn = "$actionLabelEn of $formattedTotalEn — Biometric confirmation required.",
            tradePayloadToSign = "KINGGOLD_TRADE|$symbol|${System.currentTimeMillis()}",
            isArabic = isArabic,
        )
        val result = executePrompt(context, request, useCredentialManager = useCredentialManager)
        when (result) {
            is BiometricVerificationResult.Verified -> {
                val label = if (isArabic) result.methodLabelAr else result.methodLabelEn
                persistSettings(_uiState.value.settings.copy(lastVerifiedMethodLabel = label))
                _uiState.update {
                    it.copy(
                        isAuthenticating = false,
                        needsBiometricEnrollment = false,
                    )
                }
            }

            BiometricVerificationResult.Cancelled -> {
                _uiState.update {
                    it.copy(
                        isAuthenticating = false,
                        errorMessage = if (isArabic) "تم إلغاء التحقق الحيوي ولم يتم تنفيذ الصفقة." else "Biometric verification cancelled; trade was not submitted.",
                    )
                }
            }

            is BiometricVerificationResult.Error -> {
                _uiState.update {
                    it.copy(
                        isAuthenticating = false,
                        needsBiometricEnrollment = result.needsEnrollment,
                        errorMessage = if (isArabic) result.messageAr else result.messageEn,
                    )
                }
            }
        }
        return result
    }

    fun openDeviceBiometricEnrollment(context: Context) {
        promptInFlight = true
        gateway.launchBiometricEnrollmentSettings(context)
        promptInFlight = false
    }

    private fun runUnlockVerification(
        context: Context,
        useCredentialManager: Boolean,
        isArabic: Boolean,
    ) {
        if (_uiState.value.isAuthenticating) return
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthenticating = true, errorMessage = null, statusMessage = null) }
            val request = BiometricPromptRequest(
                purpose = BiometricVerificationPurpose.APP_UNLOCK,
                titleAr = "فتح تطبيق KingGold",
                titleEn = "Unlock KingGold",
                subtitleAr = "استخدم بصمة الإصبع أو التعرف على الوجه للمتابعة.",
                subtitleEn = "Verify with Fingerprint, Face Unlock, or Credential Manager.",
                isArabic = isArabic,
            )
            when (val result = executePrompt(context, request, useCredentialManager = useCredentialManager)) {
                is BiometricVerificationResult.Verified -> {
                    val label = if (isArabic) result.methodLabelAr else result.methodLabelEn
                    persistSettings(_uiState.value.settings.copy(lastVerifiedMethodLabel = label))
                    _uiState.update {
                        it.copy(
                            isAuthenticating = false,
                            isAppLocked = false,
                            needsBiometricEnrollment = false,
                            errorMessage = null,
                        )
                    }
                }

                BiometricVerificationResult.Cancelled -> {
                    _uiState.update {
                        it.copy(
                            isAuthenticating = false,
                            errorMessage = if (isArabic) "تم إلغاء المصادقة. اضغط لإعادة المحاولة." else "Authentication cancelled. Tap to try again.",
                        )
                    }
                }

                is BiometricVerificationResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isAuthenticating = false,
                            needsBiometricEnrollment = result.needsEnrollment,
                            errorMessage = if (isArabic) result.messageAr else result.messageEn,
                        )
                    }
                }
            }
        }
    }

    private suspend fun executePrompt(
        context: Context,
        request: BiometricPromptRequest,
        useCredentialManager: Boolean,
    ): BiometricVerificationResult {
        promptInFlight = true
        return try {
            val capability = gateway.checkCapability(context)
            _uiState.update { it.copy(capability = capability) }
            if (useCredentialManager) {
                gateway.authenticateWithCredentialManager(context, request)
            } else {
                val primary = gateway.authenticateWithBiometrics(context, request)
                if (primary is BiometricVerificationResult.Error &&
                    primary.needsEnrollment &&
                    _uiState.value.settings.preferCredentialManagerFallback
                ) {
                    primary
                } else {
                    primary
                }
            }
        } finally {
            promptInFlight = false
        }
    }

    private fun persistSettings(updated: BiometricSecuritySettings) {
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch {
            store.saveSettings(userId, updated)
        }
    }

    private companion object {
        const val RE_LOCK_GRACE_MS = 3_000L
    }
}
