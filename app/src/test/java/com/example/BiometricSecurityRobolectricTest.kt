package com.example

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.rememberNavController
import com.example.data.InMemoryInvestmentStore
import com.example.model.InvestmentHubTab
import com.example.security.BiometricAuthGateway
import com.example.security.BiometricCapability
import com.example.security.BiometricPromptRequest
import com.example.security.BiometricSecuritySettings
import com.example.security.BiometricVerificationResult
import com.example.security.InMemoryBiometricSecurityStore
import com.example.ui.navigation.KingGoldNavHost
import com.example.ui.navigation.Routes
import com.example.ui.screens.invest.InvestmentHubShell
import com.example.ui.state.BiometricSecurityViewModel
import com.example.ui.state.InvestmentViewModel
import com.example.ui.state.KingGoldViewModel
import com.example.ui.theme.KingGoldTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private class FakeBiometricAuthGateway(
    var capability: BiometricCapability = BiometricCapability.STRONG_BIOMETRIC,
    var nextBiometricResult: BiometricVerificationResult = BiometricVerificationResult.Verified(
        methodLabelAr = "بصمة الإصبع",
        methodLabelEn = "Fingerprint",
        cryptoSignatureHex = "deadbeef",
    ),
    var nextCredentialManagerResult: BiometricVerificationResult = BiometricVerificationResult.Verified(
        methodLabelAr = "Credential Manager (حساب Google)",
        methodLabelEn = "Credential Manager (Google Identity)",
    ),
) : BiometricAuthGateway {
    var biometricCallCount = 0
    var credentialManagerCallCount = 0
    var lastRequest: BiometricPromptRequest? = null

    override fun checkCapability(context: Context): BiometricCapability = capability

    override suspend fun authenticateWithBiometrics(
        context: Context,
        request: BiometricPromptRequest,
    ): BiometricVerificationResult {
        biometricCallCount++
        lastRequest = request
        return nextBiometricResult
    }

    override suspend fun authenticateWithCredentialManager(
        context: Context,
        request: BiometricPromptRequest,
    ): BiometricVerificationResult {
        credentialManagerCallCount++
        lastRequest = request
        return nextCredentialManagerResult
    }

    override fun launchBiometricEnrollmentSettings(context: Context): Boolean = true
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BiometricSecurityRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun scrollLazyToTag(tag: String) {
        composeRule.onAllNodes(hasScrollToNodeAction())
            .onFirst()
            .performScrollToNode(hasTestTag(tag))
        composeRule.waitForIdle()
    }

    private fun scrollAndClick(tag: String) {
        scrollLazyToTag(tag)
        composeRule.onNodeWithTag(tag).performScrollTo()
        composeRule.onNodeWithTag(tag).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun biometricSecuritySettings_requiresTradeBiometricRespectsToggleAndThreshold() {
        val enabled = BiometricSecuritySettings(
            confirmHighValueTrades = true,
            highValueThresholdEgp = 10_000.0,
        )
        assertFalse(enabled.requiresTradeBiometric(9_999.99))
        assertTrue(enabled.requiresTradeBiometric(10_000.0))
        assertTrue(enabled.requiresTradeBiometric(50_000.0))

        val disabled = enabled.copy(confirmHighValueTrades = false)
        assertFalse(disabled.requiresTradeBiometric(50_000.0))
    }

    @Test
    fun biometricSecurityViewModel_gatesAppLockEnablingAndBackgroundRelock() = runBlocking {
        val store = InMemoryBiometricSecurityStore()
        val gateway = FakeBiometricAuthGateway(
            nextBiometricResult = BiometricVerificationResult.Cancelled,
        )
        val vm = BiometricSecurityViewModel(
            userId = "sec_user",
            store = store,
            gateway = gateway,
        )

        // Cancelled enrollment verification must NOT enable app lock
        vm.enableOrToggleAppLock(composeRule.activity, enabled = true, isArabic = true)
        composeRule.waitForIdle()
        assertFalse(vm.uiState.value.settings.appUnlockEnabled)
        assertTrue(vm.uiState.value.errorMessage != null)

        // Verified enrollment enables app lock & persists to store
        gateway.nextBiometricResult = BiometricVerificationResult.Verified(
            methodLabelAr = "بصمة الإصبع",
            methodLabelEn = "Fingerprint",
        )
        vm.enableOrToggleAppLock(composeRule.activity, enabled = true, isArabic = true)
        composeRule.waitForIdle()
        assertTrue(vm.uiState.value.settings.appUnlockEnabled)
        assertFalse(vm.uiState.value.isAppLocked)
        assertTrue(store.readSettings("sec_user").appUnlockEnabled)

        // Backgrounding and returning after grace window locks the app
        vm.onAppEnteredBackground(nowMs = 1_000L)
        vm.onAppReturnedForeground(nowMs = 6_000L)
        assertTrue(vm.uiState.value.isAppLocked)

        // Credential Manager unlocks the app cleanly
        vm.unlockAppWithCredentialManager(composeRule.activity, isArabic = true)
        composeRule.waitForIdle()
        assertFalse(vm.uiState.value.isAppLocked)
        assertEquals(1, gateway.credentialManagerCallCount)
    }

    @Test
    fun appUnlockGate_blocksProtectedNavHostUntilBiometricOrCredentialManagerSucceeds() {
        val store = InMemoryBiometricSecurityStore(
            BiometricSecuritySettings(appUnlockEnabled = true, confirmHighValueTrades = true),
        )
        val gateway = FakeBiometricAuthGateway(
            nextBiometricResult = BiometricVerificationResult.Cancelled,
        )
        val bioVm = BiometricSecurityViewModel(
            userId = "locked_user",
            store = store,
            gateway = gateway,
        )
        val kgVm = KingGoldViewModel(autoFetchPrices = false)

        composeRule.setContent {
            KingGoldTheme {
                KingGoldNavHost(
                    viewModel = kgVm,
                    biometricSecurityViewModel = bioVm,
                    autoPromptBiometricLock = false,
                    navController = rememberNavController(),
                    startDestination = Routes.HOME,
                    isAuthenticated = true,
                    onSignOut = {},
                )
            }
        }
        composeRule.waitForIdle()

        // Lock screen covers the app initially
        composeRule.onNodeWithTag("kinggold_biometric_lock_screen").assertIsDisplayed()

        // Biometric cancelled keeps lock screen up and shows error
        composeRule.onNodeWithTag("biometric_unlock_primary_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("biometric_lock_error_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("kinggold_biometric_lock_screen").assertIsDisplayed()

        // Credential Manager verification unlocks cleanly and reveals Discover UI
        composeRule.onNodeWithTag("biometric_unlock_credential_mgr_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("kinggold_biometric_lock_screen").assertDoesNotExist()
        scrollLazyToTag("discover_open_investment_hub_card")
        composeRule.onNodeWithTag("discover_open_investment_hub_card").assertIsDisplayed()
    }

    @Test
    fun highValueTrade_requiresBiometricConfirmation_andBlocksOrderOnCancel_thenExecutesOnVerify() {
        val store = InMemoryBiometricSecurityStore(
            BiometricSecuritySettings(
                appUnlockEnabled = false,
                confirmHighValueTrades = true,
                highValueThresholdEgp = 10_000.0,
            ),
        )
        val gateway = FakeBiometricAuthGateway(
            nextBiometricResult = BiometricVerificationResult.Cancelled,
        )
        val bioVm = BiometricSecurityViewModel(
            userId = "trade_user",
            store = store,
            gateway = gateway,
        )
        val investVm = InvestmentViewModel(
            userId = "trade_user",
            store = InMemoryInvestmentStore(),
            enableMarketTicker = false,
            autoFetchNews = false,
        )

        composeRule.setContent {
            InvestmentHubShell(
                investmentViewModel = investVm,
                biometricSecurityViewModel = bioVm,
                onExitToKingGold = {},
            )
        }
        composeRule.waitForIdle()

        val initialOrderCount = investVm.uiState.value.accountData.orders.size

        // Open COMI trade ticket
        scrollAndClick("invest_asset_card_egx_comi")
        composeRule.onNodeWithTag("invest_detail_buy_btn").performClick()
        composeRule.waitForIdle()

        // 1) Small trade (1,000 EGP < 10,000 EGP) executes without biometric prompt
        composeRule.onNodeWithTag("invest_trade_mode_AMOUNT").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("invest_trade_high_value_badge").assertDoesNotExist()
        scrollAndClick("invest_review_order_btn")
        composeRule.onNodeWithTag("invest_review_biometric_notice").assertDoesNotExist()
        composeRule.onNodeWithTag("invest_confirm_execute_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("invest_order_confirmation_screen").assertIsDisplayed()
        assertEquals(initialOrderCount + 1, investVm.uiState.value.accountData.orders.size)
        assertEquals(0, gateway.biometricCallCount)

        // 2) High-value trade (25,000 EGP >= 10,000 EGP) requires biometric/Credential Manager check
        composeRule.onNodeWithTag("invest_receipt_trade_again_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        scrollLazyToTag("invest_trade_amount_input")
        composeRule.onNodeWithTag("invest_trade_amount_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("invest_trade_amount_input").performTextInput("25000")
        composeRule.waitForIdle()

        scrollLazyToTag("invest_trade_high_value_badge")
        composeRule.onNodeWithTag("invest_trade_high_value_badge").assertIsDisplayed()

        scrollAndClick("invest_review_order_btn")
        composeRule.onNodeWithTag("invest_review_biometric_notice").performScrollTo().assertIsDisplayed()

        // Biometric cancelled -> shows error, keeps dialog open, does NOT submit trade
        composeRule.onNodeWithTag("invest_confirm_execute_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("invest_trade_biometric_error").performScrollTo().assertIsDisplayed()
        assertEquals(1, gateway.biometricCallCount)
        assertEquals(initialOrderCount + 1, investVm.uiState.value.accountData.orders.size)

        // Verify via Credential Manager fallback -> executes trade and opens receipt
        composeRule.onNodeWithTag("invest_trade_cred_mgr_verify_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, gateway.credentialManagerCallCount)
        assertTrue(gateway.lastRequest?.tradePayloadToSign?.contains("COMI") == true)
        composeRule.onNodeWithTag("invest_order_confirmation_screen").assertIsDisplayed()
        assertEquals(initialOrderCount + 2, investVm.uiState.value.accountData.orders.size)
    }

    @Test
    fun investmentSettings_updatesHighValueThresholdAndCapabilityCard() {
        val bioVm = BiometricSecurityViewModel(
            userId = "settings_user",
            store = InMemoryBiometricSecurityStore(),
            gateway = FakeBiometricAuthGateway(),
        )
        val investVm = InvestmentViewModel(
            userId = "settings_user",
            store = InMemoryInvestmentStore(),
            enableMarketTicker = false,
            autoFetchNews = false,
        )

        composeRule.setContent {
            InvestmentHubShell(
                investmentViewModel = investVm,
                biometricSecurityViewModel = bioVm,
                initialTab = InvestmentHubTab.SETTINGS,
                onExitToKingGold = {},
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("invest_biometric_security_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("biometric_threshold_25000").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(25_000.0, bioVm.uiState.value.settings.highValueThresholdEgp, 0.01)

        composeRule.onNodeWithTag("biometric_test_prompt_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("biometric_settings_status").performScrollTo().assertIsDisplayed()
    }
}
