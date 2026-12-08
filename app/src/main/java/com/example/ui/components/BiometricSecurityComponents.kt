package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.security.BiometricCapability
import com.example.security.BiometricSecuritySettings
import com.example.ui.state.BiometricSecurityUiState
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppText
import java.text.NumberFormat
import java.util.Locale

@Composable
fun BiometricAppLockScreen(
    uiState: BiometricSecurityUiState,
    userDisplayName: String,
    userEmail: String,
    isArabic: Boolean = true,
    autoPromptOnShow: Boolean = true,
    onUnlockBiometrics: () -> Unit,
    onUnlockCredentialManager: () -> Unit,
    onOpenEnrollmentSettings: () -> Unit,
    onSignOut: () -> Unit,
) {
    var hasAutoPrompted by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(autoPromptOnShow, uiState.isAppLocked) {
        if (autoPromptOnShow && uiState.isAppLocked && !hasAutoPrompted) {
            hasAutoPrompted = true
            onUnlockBiometrics()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Ink)
            .statusBarsPadding()
            .padding(24.dp)
            .testTag("kinggold_biometric_lock_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 460.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(AppColors.Brass.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Fingerprint,
                    contentDescription = if (isArabic) "قفل البصمة" else "Biometric Lock",
                    tint = AppColors.BrassLight,
                    modifier = Modifier.size(46.dp),
                )
            }

            Text(
                text = if (isArabic) "تطبيق KingGold مقفل" else "KingGold Is Locked",
                style = AppText.display.copy(color = AppColors.Parchment, fontSize = 24.sp),
                textAlign = TextAlign.Center,
            )

            val subtitle = buildString {
                if (userDisplayName.isNotBlank()) append(userDisplayName)
                if (userEmail.isNotBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(userEmail)
                }
            }.ifBlank {
                if (isArabic) "حساب موثّق" else "Verified Account"
            }

            Text(
                text = subtitle,
                style = AppText.body.copy(color = AppColors.BrassLight, fontSize = 13.sp),
                textAlign = TextAlign.Center,
            )

            Text(
                text = if (isArabic) {
                    "تحقق باستخدام بصمة الإصبع أو التعرف على الوجه أو عبر Android Credential Manager للوصول إلى محفظتك وصفقاتك."
                } else {
                    "Verify with Fingerprint, Face Unlock, or Android Credential Manager to access your gold vault and portfolio."
                },
                style = AppText.body.copy(color = AppColors.Parchment.copy(alpha = 0.78f), fontSize = 13.sp),
                textAlign = TextAlign.Center,
            )

            uiState.errorMessage?.let { err ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("biometric_lock_error_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = AppColors.Alert.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AppColors.Alert.copy(alpha = 0.6f)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFFFB4AB),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = err,
                            style = AppText.body.copy(color = Color(0xFFFFDAD6), fontSize = 12.sp),
                        )
                    }
                }
            }

            Button(
                onClick = onUnlockBiometrics,
                enabled = !uiState.isAuthenticating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("biometric_unlock_primary_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.Brass,
                    contentColor = Color.White,
                ),
            ) {
                if (uiState.isAuthenticating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isArabic) "فتح بالبصمة أو الوجه" else "Unlock with Fingerprint / Face",
                    style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.ExtraBold),
                )
            }

            OutlinedButton(
                onClick = onUnlockCredentialManager,
                enabled = !uiState.isAuthenticating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("biometric_unlock_credential_mgr_btn"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AppColors.BrassLight),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Key,
                    contentDescription = null,
                    tint = AppColors.BrassLight,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isArabic) "التحقق عبر Credential Manager" else "Verify via Credential Manager",
                    style = AppText.body.copy(color = AppColors.BrassLight, fontWeight = FontWeight.Bold),
                )
            }

            if (uiState.needsBiometricEnrollment) {
                OutlinedButton(
                    onClick = onOpenEnrollmentSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("biometric_enroll_settings_btn"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, AppColors.Parchment.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = if (isArabic) "تسجيل البصمة في إعدادات الجهاز" else "Enroll Biometrics in Settings",
                        style = AppText.body.copy(color = AppColors.Parchment, fontWeight = FontWeight.Bold),
                    )
                }
            }

            TextButton(
                onClick = onSignOut,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("biometric_lock_signout_btn"),
            ) {
                Text(
                    text = if (isArabic) "تسجيل الخروج" else "Sign Out",
                    style = AppText.body.copy(color = AppColors.Muted, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BiometricSecurityModalSheet(
    uiState: BiometricSecurityUiState,
    isArabic: Boolean = true,
    onDismiss: () -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleHighValueTradeConfirm: (Boolean) -> Unit,
    onSelectThreshold: (Double) -> Unit,
    onTestBiometric: () -> Unit,
    onTestCredentialManager: () -> Unit,
    onOpenEnrollmentSettings: () -> Unit,
    onLockAppNow: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Parchment,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
        ) {
            BiometricSecurityControlsCard(
                uiState = uiState,
                isArabic = isArabic,
                surfaceColor = Color.White,
                elevatedColor = AppColors.ParchmentDeep,
                primaryTextColor = AppColors.Ink,
                secondaryTextColor = AppColors.Muted,
                accentColor = AppColors.Brass,
                borderColor = AppColors.Line,
                onToggleAppLock = onToggleAppLock,
                onToggleHighValueTradeConfirm = onToggleHighValueTradeConfirm,
                onSelectThreshold = onSelectThreshold,
                onTestBiometric = onTestBiometric,
                onTestCredentialManager = onTestCredentialManager,
                onOpenEnrollmentSettings = onOpenEnrollmentSettings,
                onLockAppNow = {
                    onDismiss()
                    onLockAppNow()
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BiometricSecurityControlsCard(
    uiState: BiometricSecurityUiState,
    isArabic: Boolean,
    surfaceColor: Color,
    elevatedColor: Color,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    accentColor: Color,
    borderColor: Color,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleHighValueTradeConfirm: (Boolean) -> Unit,
    onSelectThreshold: (Double) -> Unit,
    onTestBiometric: () -> Unit,
    onTestCredentialManager: () -> Unit,
    onOpenEnrollmentSettings: () -> Unit,
    onLockAppNow: () -> Unit,
) {
    val context = LocalContext.current
    val settings = uiState.settings

    val capabilityLabel = when (uiState.capability) {
        BiometricCapability.STRONG_BIOMETRIC ->
            if (isArabic) "مستشعر أمان عالٍ جاهز (بصمة / وجه + Keystore)" else "Class 3 Biometric + Hardware Keystore Ready"
        BiometricCapability.WEAK_OR_DEVICE_CREDENTIAL ->
            if (isArabic) "التحقق الحيوي أو قفل الشاشة جاهز" else "Biometric / Device Screen Lock Ready"
        BiometricCapability.NONE_ENROLLED ->
            if (isArabic) "لم يتم تسجيل بصمة أو وجه على الجهاز بعد" else "No biometric enrolled on this device yet"
        BiometricCapability.UNAVAILABLE ->
            if (isArabic) "مستشعر البصمة غير متاح (يتوفر Credential Manager)" else "Biometric sensor unavailable (Credential Manager supported)"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invest_biometric_security_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = surfaceColor),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Fingerprint,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "الأمان البيومتري و Credential Manager" else "Biometrics & Credential Manager",
                        style = AppText.display.copy(fontSize = 15.5.sp, color = primaryTextColor),
                    )
                    Text(
                        text = capabilityLabel,
                        modifier = Modifier.testTag("biometric_capability_status"),
                        style = AppText.body.copy(fontSize = 11.5.sp, color = secondaryTextColor),
                    )
                }
            }

            uiState.statusMessage?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("biometric_settings_status"),
                    shape = RoundedCornerShape(10.dp),
                    color = AppColors.TrustSoft,
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = AppColors.Trust, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(msg, style = AppText.body.copy(color = AppColors.Trust, fontSize = 11.5.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }

            uiState.errorMessage?.let { err ->
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("biometric_settings_error"),
                    shape = RoundedCornerShape(10.dp),
                    color = AppColors.AlertSoft,
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = AppColors.Alert, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(err, style = AppText.body.copy(color = AppColors.Alert, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold))
                    }
                }
            }

            // Toggle 1: App Unlock Lock Screen
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "قفل التطبيق بالبصمة أو الوجه" else "Biometric App Unlock",
                        style = AppText.body.copy(color = primaryTextColor, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = if (isArabic) {
                            "طلب التحقق البيومتري عند فتح التطبيق أو العودة من الخلفية"
                        } else {
                            "Require Fingerprint/Face Unlock when opening or resuming app"
                        },
                        style = AppText.body.copy(color = secondaryTextColor, fontSize = 11.5.sp),
                    )
                }
                Switch(
                    checked = settings.appUnlockEnabled,
                    onCheckedChange = onToggleAppLock,
                    enabled = !uiState.isAuthenticating,
                    modifier = Modifier.testTag("biometric_app_lock_switch"),
                    colors = SwitchDefaults.colors(checkedTrackColor = accentColor),
                )
            }

            // Toggle 2: High-value Trade Biometric Confirmation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) "تأكيد الصفقات عالية القيمة" else "Confirm High-Value Trades",
                        style = AppText.body.copy(color = primaryTextColor, fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = if (isArabic) {
                            "إلزام البصمة أو الوجه أو Credential Manager قبل تنفيذ الأوامر الكبيرة"
                        } else {
                            "Require Biometrics or Credential Manager before submitting large trades"
                        },
                        style = AppText.body.copy(color = secondaryTextColor, fontSize = 11.5.sp),
                    )
                }
                Switch(
                    checked = settings.confirmHighValueTrades,
                    onCheckedChange = onToggleHighValueTradeConfirm,
                    modifier = Modifier.testTag("biometric_trade_confirm_switch"),
                    colors = SwitchDefaults.colors(checkedTrackColor = accentColor),
                )
            }

            if (settings.confirmHighValueTrades) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isArabic) "الحد الأدنى لطلب البصمة للصفقة:" else "High-Value Trade Threshold:",
                        style = AppText.body.copy(color = primaryTextColor, fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BiometricSecuritySettings.PRESET_THRESHOLDS_EGP.forEach { threshold ->
                            val selected = settings.highValueThresholdEgp.toInt() == threshold.toInt()
                            val formatted = NumberFormat.getNumberInstance(Locale.US).format(threshold.toInt())
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectThreshold(threshold) },
                                modifier = Modifier.testTag("biometric_threshold_${threshold.toInt()}"),
                                label = {
                                    Text(
                                        text = if (isArabic) "$formatted ج.م" else "$formatted EGP",
                                        style = AppText.body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = accentColor,
                                    selectedLabelColor = Color.White,
                                    containerColor = elevatedColor,
                                    labelColor = primaryTextColor,
                                ),
                            )
                        }
                    }
                }
            }

            if (settings.lastVerifiedMethodLabel.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, tint = accentColor, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isArabic) {
                            "آخر وسيلة تحقق ناجحة: ${settings.lastVerifiedMethodLabel}"
                        } else {
                            "Last verified method: ${settings.lastVerifiedMethodLabel}"
                        },
                        style = AppText.body.copy(color = secondaryTextColor, fontSize = 11.5.sp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onTestBiometric,
                    enabled = !uiState.isAuthenticating,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("biometric_test_prompt_btn"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isArabic) "اختبار البصمة" else "Test Biometric",
                        style = AppText.body.copy(color = primaryTextColor, fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                    )
                }
                OutlinedButton(
                    onClick = onTestCredentialManager,
                    enabled = !uiState.isAuthenticating,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("biometric_test_cred_mgr_btn"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Icon(Icons.Outlined.Key, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Credential Mgr",
                        style = AppText.body.copy(color = primaryTextColor, fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                    )
                }
            }

            if (settings.appUnlockEnabled) {
                Button(
                    onClick = onLockAppNow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("biometric_lock_now_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Ink, contentColor = Color.White),
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isArabic) "قفل التطبيق الآن" else "Lock App Now",
                        style = AppText.body.copy(color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                    )
                }
            }

            if (uiState.needsBiometricEnrollment) {
                TextButton(
                    onClick = onOpenEnrollmentSettings,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("biometric_settings_enroll_btn"),
                ) {
                    Text(
                        text = if (isArabic) "فتح إعدادات البصمة والوجه في النظام" else "Open System Biometric Enrollment Settings",
                        style = AppText.body.copy(color = accentColor, fontWeight = FontWeight.Bold, fontSize = 12.sp),
                    )
                }
            }
        }
    }
}
