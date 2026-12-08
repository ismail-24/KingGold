package com.example.security

import android.content.Context
import androidx.annotation.Keep
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.biometricSecurityDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kinggold_biometric_security",
)

@Keep
enum class BiometricCapability {
    STRONG_BIOMETRIC,
    WEAK_OR_DEVICE_CREDENTIAL,
    NONE_ENROLLED,
    UNAVAILABLE,
}

@Keep
enum class BiometricVerificationPurpose {
    APP_UNLOCK,
    HIGH_VALUE_TRADE,
    SECURITY_ENROLLMENT_CHECK,
}

data class BiometricPromptRequest(
    val purpose: BiometricVerificationPurpose,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val tradePayloadToSign: String? = null,
    val isArabic: Boolean = true,
) {
    val activeTitle: String
        get() = if (isArabic) titleAr else titleEn

    val activeSubtitle: String
        get() = if (isArabic) subtitleAr else subtitleEn
}

sealed interface BiometricVerificationResult {
    data class Verified(
        val methodLabelAr: String,
        val methodLabelEn: String,
        val cryptoSignatureHex: String? = null,
    ) : BiometricVerificationResult

    data object Cancelled : BiometricVerificationResult

    data class Error(
        val messageAr: String,
        val messageEn: String,
        val needsEnrollment: Boolean = false,
    ) : BiometricVerificationResult
}

@Keep
data class BiometricSecuritySettings(
    val appUnlockEnabled: Boolean = false,
    val confirmHighValueTrades: Boolean = true,
    val highValueThresholdEgp: Double = DEFAULT_HIGH_VALUE_THRESHOLD_EGP,
    val preferCredentialManagerFallback: Boolean = true,
    val lastVerifiedMethodLabel: String = "",
) {
    fun requiresTradeBiometric(orderNetTotalEgp: Double): Boolean =
        confirmHighValueTrades && orderNetTotalEgp >= highValueThresholdEgp

    companion object {
        const val DEFAULT_HIGH_VALUE_THRESHOLD_EGP = 10_000.0
        val PRESET_THRESHOLDS_EGP = listOf(5_000.0, 10_000.0, 25_000.0, 50_000.0)
    }
}

interface BiometricSecurityStore {
    fun settingsFlow(userId: String): Flow<BiometricSecuritySettings>
    suspend fun readSettings(userId: String): BiometricSecuritySettings
    suspend fun saveSettings(userId: String, settings: BiometricSecuritySettings)
}

class InMemoryBiometricSecurityStore(
    initialSettings: BiometricSecuritySettings = BiometricSecuritySettings(),
) : BiometricSecurityStore {
    private val buckets = mutableMapOf<String, MutableStateFlow<BiometricSecuritySettings>>()
    private val defaultSettings = initialSettings

    private fun bucket(userId: String): MutableStateFlow<BiometricSecuritySettings> {
        val safe = userId.ifBlank { "default_user" }
        return buckets.getOrPut(safe) { MutableStateFlow(defaultSettings) }
    }

    override fun settingsFlow(userId: String): Flow<BiometricSecuritySettings> = bucket(userId)

    override suspend fun readSettings(userId: String): BiometricSecuritySettings = bucket(userId).value

    override suspend fun saveSettings(userId: String, settings: BiometricSecuritySettings) {
        bucket(userId).value = settings
    }
}

class DataStoreBiometricSecurityStore(
    context: Context,
) : BiometricSecurityStore {
    private val dataStore = context.applicationContext.biometricSecurityDataStore

    private fun safeId(userId: String): String =
        userId.ifBlank { "guest" }.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    private fun appLockKey(userId: String) = booleanPreferencesKey("bio_app_lock_${safeId(userId)}")
    private fun tradeConfirmKey(userId: String) = booleanPreferencesKey("bio_trade_confirm_${safeId(userId)}")
    private fun thresholdKey(userId: String) = doublePreferencesKey("bio_trade_threshold_${safeId(userId)}")
    private fun credFallbackKey(userId: String) = booleanPreferencesKey("bio_cred_fallback_${safeId(userId)}")
    private fun lastMethodKey(userId: String) = stringPreferencesKey("bio_last_method_${safeId(userId)}")

    override fun settingsFlow(userId: String): Flow<BiometricSecuritySettings> {
        val lockKey = appLockKey(userId)
        val tradeKey = tradeConfirmKey(userId)
        val limitKey = thresholdKey(userId)
        val fallbackKey = credFallbackKey(userId)
        val methodKey = lastMethodKey(userId)

        return dataStore.data.map { prefs ->
            BiometricSecuritySettings(
                appUnlockEnabled = prefs[lockKey] ?: false,
                confirmHighValueTrades = prefs[tradeKey] ?: true,
                highValueThresholdEgp = prefs[limitKey]
                    ?: BiometricSecuritySettings.DEFAULT_HIGH_VALUE_THRESHOLD_EGP,
                preferCredentialManagerFallback = prefs[fallbackKey] ?: true,
                lastVerifiedMethodLabel = prefs[methodKey] ?: "",
            )
        }
    }

    override suspend fun readSettings(userId: String): BiometricSecuritySettings =
        settingsFlow(userId).first()

    override suspend fun saveSettings(userId: String, settings: BiometricSecuritySettings) {
        val lockKey = appLockKey(userId)
        val tradeKey = tradeConfirmKey(userId)
        val limitKey = thresholdKey(userId)
        val fallbackKey = credFallbackKey(userId)
        val methodKey = lastMethodKey(userId)

        dataStore.edit { prefs ->
            prefs[lockKey] = settings.appUnlockEnabled
            prefs[tradeKey] = settings.confirmHighValueTrades
            prefs[limitKey] = settings.highValueThresholdEgp
            prefs[fallbackKey] = settings.preferCredentialManagerFallback
            prefs[methodKey] = settings.lastVerifiedMethodLabel
        }
    }
}
