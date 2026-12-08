package com.example.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import kotlin.coroutines.resume

interface BiometricAuthGateway {
    fun checkCapability(context: Context): BiometricCapability

    suspend fun authenticateWithBiometrics(
        context: Context,
        request: BiometricPromptRequest,
    ): BiometricVerificationResult

    suspend fun authenticateWithCredentialManager(
        context: Context,
        request: BiometricPromptRequest,
    ): BiometricVerificationResult

    fun launchBiometricEnrollmentSettings(context: Context): Boolean
}

class AndroidCredentialBiometricGateway : BiometricAuthGateway {

    override fun checkCapability(context: Context): BiometricCapability {
        val biometricManager = BiometricManager.from(context)
        val strongStatus = biometricManager.canAuthenticate(BIOMETRIC_STRONG)
        if (strongStatus == BiometricManager.BIOMETRIC_SUCCESS) {
            return BiometricCapability.STRONG_BIOMETRIC
        }

        val weakOrCredentialStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            biometricManager.canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
        } else {
            biometricManager.canAuthenticate(BIOMETRIC_WEAK)
        }
        if (weakOrCredentialStatus == BiometricManager.BIOMETRIC_SUCCESS) {
            return BiometricCapability.WEAK_OR_DEVICE_CREDENTIAL
        }

        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguardManager?.isDeviceSecure == true &&
            strongStatus != BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
        ) {
            return BiometricCapability.WEAK_OR_DEVICE_CREDENTIAL
        }

        if (strongStatus == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ||
            weakOrCredentialStatus == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
        ) {
            return BiometricCapability.NONE_ENROLLED
        }

        return BiometricCapability.UNAVAILABLE
    }

    override suspend fun authenticateWithBiometrics(
        context: Context,
        request: BiometricPromptRequest,
    ): BiometricVerificationResult {
        val activity = context.findFragmentActivity()
            ?: return BiometricVerificationResult.Error(
                messageAr = "تعذّر تشغيل نافذة التحقق الحيوي من هذه الشاشة.",
                messageEn = "Unable to launch biometric prompt from this host context.",
            )

        val capability = checkCapability(context)
        if (capability == BiometricCapability.NONE_ENROLLED) {
            return BiometricVerificationResult.Error(
                messageAr = "لم يتم تسجيل بصمة إصبع أو وجه على هذا الجهاز. فعّلها من إعدادات الأمان أو استخدم Credential Manager.",
                messageEn = "No fingerprint or face biometric is enrolled on this device. Enroll one in Settings or use Credential Manager.",
                needsEnrollment = true,
            )
        }
        if (capability == BiometricCapability.UNAVAILABLE) {
            return BiometricVerificationResult.Error(
                messageAr = "مستشعر البصمة أو التعرف على الوجه غير متاح حالياً على هذا الجهاز.",
                messageEn = "Biometric hardware is unavailable on this device.",
            )
        }

        val cryptoObject = if (
            capability == BiometricCapability.STRONG_BIOMETRIC &&
            !request.tradePayloadToSign.isNullOrBlank()
        ) {
            createTradeSigningCryptoObject()
        } else {
            null
        }

        return withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { continuation ->
                val executor = ContextCompat.getMainExecutor(activity)
                var settled = false

                val prompt = BiometricPrompt(
                    activity,
                    executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(
                            result: BiometricPrompt.AuthenticationResult,
                        ) {
                            if (settled) return
                            settled = true
                            val payload = request.tradePayloadToSign
                            val signatureHex = if (!payload.isNullOrBlank()) {
                                signPayloadSafely(result.cryptoObject?.signature, payload)
                            } else {
                                null
                            }
                            val isBiometricType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                result.authenticationType == BiometricPrompt.AUTHENTICATION_RESULT_TYPE_BIOMETRIC
                            } else {
                                true
                            }
                            val labelAr = if (isBiometricType) "بصمة / التعرف الحيوي" else "رمز قفل الجهاز"
                            val labelEn = if (isBiometricType) "Fingerprint / Face Unlock" else "Device Screen Lock"
                            continuation.resume(
                                BiometricVerificationResult.Verified(
                                    methodLabelAr = labelAr,
                                    methodLabelEn = labelEn,
                                    cryptoSignatureHex = signatureHex,
                                ),
                            )
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            if (settled) return
                            settled = true
                            val isCancel = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                                errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                                errorCode == BiometricPrompt.ERROR_CANCELED
                            if (isCancel) {
                                continuation.resume(BiometricVerificationResult.Cancelled)
                            } else {
                                val errText = errString.toString().ifBlank {
                                    if (request.isArabic) "فشل التحقق الحيوي ($errorCode)" else "Biometric error ($errorCode)"
                                }
                                continuation.resume(
                                    BiometricVerificationResult.Error(
                                        messageAr = errText,
                                        messageEn = errText,
                                        needsEnrollment = errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS,
                                    ),
                                )
                            }
                        }
                    },
                )

                val promptInfo = buildPromptInfo(
                    request = request,
                    capability = capability,
                    hasCryptoObject = cryptoObject != null,
                )

                continuation.invokeOnCancellation {
                    runCatching { prompt.cancelAuthentication() }
                }

                try {
                    if (cryptoObject != null) {
                        prompt.authenticate(promptInfo, cryptoObject)
                    } else {
                        prompt.authenticate(promptInfo)
                    }
                } catch (e: Exception) {
                    if (!settled) {
                        settled = true
                        Log.w(TAG, "BiometricPrompt authenticate failed", e)
                        val msg = e.localizedMessage.orEmpty()
                        continuation.resume(
                            BiometricVerificationResult.Error(
                                messageAr = msg.ifBlank { "تعذّر عرض نافذة البصمة على الجهاز" },
                                messageEn = msg.ifBlank { "Unable to display biometric dialog" },
                            ),
                        )
                    }
                }
            }
        }
    }

    override suspend fun authenticateWithCredentialManager(
        context: Context,
        request: BiometricPromptRequest,
    ): BiometricVerificationResult {
        val activity = context.findActivity()
            ?: return BiometricVerificationResult.Error(
                messageAr = "تعذّر تشغيل مدير بيانات الاعتماد من هذا السياق.",
                messageEn = "Unable to launch Android Credential Manager from this context.",
            )

        val credentialManager = CredentialManager.create(activity)
        val clientId = runCatching { activity.getString(R.string.default_web_client_id) }.getOrNull()
        val requestBuilder = GetCredentialRequest.Builder()
            .addCredentialOption(GetPasswordOption())

        if (!clientId.isNullOrBlank()) {
            requestBuilder.addCredentialOption(
                GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(true)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .build(),
            )
            requestBuilder.addCredentialOption(
                GetSignInWithGoogleOption.Builder(serverClientId = clientId).build(),
            )
        }

        val currentEmail = runCatching { Firebase.auth.currentUser?.email }.getOrNull()?.trim()

        return try {
            val response = credentialManager.getCredential(activity, requestBuilder.build())
            when (val cred = response.credential) {
                is CustomCredential -> {
                    if (cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val googleToken = GoogleIdTokenCredential.createFrom(cred.data)
                        val selectedId = googleToken.id.trim()
                        if (!currentEmail.isNullOrBlank() &&
                            selectedId.isNotBlank() &&
                            !selectedId.equals(currentEmail, ignoreCase = true)
                        ) {
                            BiometricVerificationResult.Error(
                                messageAr = "الحساب المختار ($selectedId) لا يطابق الحساب المسجل حالياً ($currentEmail).",
                                messageEn = "Selected account ($selectedId) does not match signed-in user ($currentEmail).",
                            )
                        } else {
                            BiometricVerificationResult.Verified(
                                methodLabelAr = "Credential Manager (حساب Google)",
                                methodLabelEn = "Credential Manager (Google Identity)",
                            )
                        }
                    } else {
                        BiometricVerificationResult.Verified(
                            methodLabelAr = "Credential Manager",
                            methodLabelEn = "Credential Manager",
                        )
                    }
                }

                is PasswordCredential -> {
                    BiometricVerificationResult.Verified(
                        methodLabelAr = "Credential Manager (بيانات الاعتماد)",
                        methodLabelEn = "Credential Manager (Saved Credential)",
                    )
                }

                else -> {
                    BiometricVerificationResult.Verified(
                        methodLabelAr = "Credential Manager",
                        methodLabelEn = "Credential Manager",
                    )
                }
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Credential Manager verification cancelled", e)
            BiometricVerificationResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No credential available in Credential Manager", e)
            BiometricVerificationResult.Error(
                messageAr = "لا توجد بيانات اعتماد أو مفتاح مرور محفوظ في Credential Manager لهذا الحساب.",
                messageEn = "No saved credential or passkey found in Credential Manager.",
            )
        } catch (e: GetCredentialUnsupportedException) {
            BiometricVerificationResult.Error(
                messageAr = "خدمة Credential Manager غير مدعومة على هذا الجهاز.",
                messageEn = "Credential Manager is not supported on this device.",
            )
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Credential Manager verification error: ${e.type}", e)
            BiometricVerificationResult.Error(
                messageAr = e.localizedMessage ?: "تعذّر التحقق عبر Credential Manager",
                messageEn = e.localizedMessage ?: "Credential Manager verification failed",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected Credential Manager failure", e)
            BiometricVerificationResult.Error(
                messageAr = e.localizedMessage ?: "تعذّر إتمام التحقق عبر Credential Manager",
                messageEn = e.localizedMessage ?: "Credential Manager error",
            )
        }
    }

    override fun launchBiometricEnrollmentSettings(context: Context): Boolean {
        val activity = context.findActivity()
        val enrollIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    BIOMETRIC_STRONG or DEVICE_CREDENTIAL,
                )
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
        if (activity == null) {
            enrollIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            (activity ?: context).startActivity(enrollIntent)
            true
        }.getOrElse {
            runCatching {
                val fallback = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                    if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                (activity ?: context).startActivity(fallback)
                true
            }.getOrDefault(false)
        }
    }

    private fun buildPromptInfo(
        request: BiometricPromptRequest,
        capability: BiometricCapability,
        hasCryptoObject: Boolean,
    ): BiometricPrompt.PromptInfo {
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(request.activeTitle)
            .setSubtitle(request.activeSubtitle)
            .setConfirmationRequired(request.purpose == BiometricVerificationPurpose.HIGH_VALUE_TRADE)

        if (!hasCryptoObject && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val authenticators = if (capability == BiometricCapability.STRONG_BIOMETRIC) {
                BIOMETRIC_STRONG or DEVICE_CREDENTIAL
            } else {
                BIOMETRIC_WEAK or DEVICE_CREDENTIAL
            }
            builder.setAllowedAuthenticators(authenticators)
        } else {
            builder.setAllowedAuthenticators(
                if (capability == BiometricCapability.STRONG_BIOMETRIC) BIOMETRIC_STRONG else BIOMETRIC_WEAK,
            )
            builder.setNegativeButtonText(if (request.isArabic) "إلغاء" else "Cancel")
        }
        return builder.build()
    }

    private fun createTradeSigningCryptoObject(): BiometricPrompt.CryptoObject? {
        return try {
            val privateKey = getOrCreateSigningPrivateKey() ?: return null
            val signature = Signature.getInstance("SHA256withECDSA")
            try {
                signature.initSign(privateKey)
            } catch (_: KeyPermanentlyInvalidatedException) {
                deleteSigningKey()
                val regenerated = getOrCreateSigningPrivateKey() ?: return null
                signature.initSign(regenerated)
            }
            BiometricPrompt.CryptoObject(signature)
        } catch (e: Exception) {
            Log.w(TAG, "Hardware Keystore CryptoObject unavailable; falling back to PromptInfo", e)
            null
        }
    }

    private fun getOrCreateSigningPrivateKey(): PrivateKey? {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = runCatching { keyStore.getKey(TRADE_KEY_ALIAS, null) as? PrivateKey }.getOrNull()
        if (existing != null) return existing

        val generator = KeyPairGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_EC,
            KEYSTORE_PROVIDER,
        )
        val builder = KeyGenParameterSpec.Builder(
            TRADE_KEY_ALIAS,
            KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
        )
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setUserAuthenticationRequired(true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        generator.initialize(builder.build())
        return generator.generateKeyPair().private
    }

    private fun deleteSigningKey() {
        runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            keyStore.deleteEntry(TRADE_KEY_ALIAS)
        }
    }

    private fun signPayloadSafely(signature: Signature?, payload: String): String? {
        if (signature == null) return null
        return runCatching {
            signature.update(payload.toByteArray(Charsets.UTF_8))
            signature.sign().joinToString("") { byte -> "%02x".format(byte) }
        }.getOrNull()
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
        is FragmentActivity -> this
        is ContextWrapper -> baseContext.findFragmentActivity()
        else -> null
    }

    private companion object {
        const val TAG = "BiometricAuth"
        const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val TRADE_KEY_ALIAS = "kinggold_trade_biometric_ec_key_v1"
    }
}
