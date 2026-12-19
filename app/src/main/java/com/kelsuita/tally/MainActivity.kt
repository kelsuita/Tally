package com.kelsuita.tally

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import com.kelsuita.tally.ui.appearance.TallyAppearance
import com.kelsuita.tally.ui.appearance.TallyAppearanceStore
import com.kelsuita.tally.ui.navigation.TallyRoute
import com.kelsuita.tally.ui.settings.OnboardingPrefs
import com.kelsuita.tally.ui.settings.OnboardingScreen
import com.kelsuita.tally.ui.shell.TallyApp
import com.kelsuita.tally.ui.theme.TallyTheme
import com.kelsuita.tally.util.ThemeConfig
import com.kelsuita.tally.viewmodel.FinanceViewModel
import com.kelsuita.tally.widget.MiuixWidgetEngine
import com.kelsuita.tally.xiaoai.XiaoAiHookConfig

class MainActivity : FragmentActivity() {

    private lateinit var financeViewModel: FinanceViewModel

    private var appearance by mutableStateOf(TallyAppearance())
    private var monetTick by mutableIntStateOf(0)
    private var isLocked by mutableStateOf(false)
    private var requestedTabId by mutableStateOf<String?>(null)
    private var requestedRoute by mutableStateOf<TallyRoute?>(null)
    private var quickRecordRequested by mutableStateOf(false)
    private var showOnboarding by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        financeViewModel = ViewModelProvider(this)[FinanceViewModel::class.java]
        appearance = TallyAppearanceStore.load(this)
        refreshLockState()
        if (savedInstanceState == null) {
            handleIntent(intent)
        }
        showOnboarding = !OnboardingPrefs.isCompleted(this)

        setContent {
            TallyTheme(
                appearance = appearance,
                monetTick = monetTick,
            ) {
                if (showOnboarding) {
                    OnboardingScreen(
                        onFinish = {
                            OnboardingPrefs.markCompleted(this)
                            showOnboarding = false
                        },
                    )
                } else {
                    TallyApp(
                        viewModel = financeViewModel,
                        appearance = appearance,
                        onUpdateAppearance = { updated ->
                            appearance = updated
                            TallyAppearanceStore.save(this, updated)
                        },
                        requestedTabId = requestedTabId,
                        onConsumeRequestedTab = { requestedTabId = null },
                        requestedRoute = requestedRoute,
                        onConsumeRequestedRoute = { requestedRoute = null },
                        quickRecordRequested = quickRecordRequested,
                        onConsumeQuickRecord = { quickRecordRequested = false },
                        isLocked = isLocked,
                        onVerifyPassword = { input ->
                            val matched = com.kelsuita.tally.util.AppPassword.verify(this, input)
                            if (matched) {
                                MyApplication.isUnlocked = true
                                isLocked = false
                            }
                            matched
                        },
                        onRequestBiometric = if (canUseBiometric()) {
                            { showBiometricPrompt() }
                        } else {
                            null
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        monetTick++
        appearance = TallyAppearanceStore.load(this)
        refreshLockState()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun refreshLockState() {
        val hasPassword = com.kelsuita.tally.util.AppPassword.isEnabled(this)
        isLocked = hasPassword && !MyApplication.isUnlocked
        if (hasPassword) {
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun canUseBiometric(): Boolean {
        if (!ThemeConfig.isBiometricEnabled(this)) return false
        val mgr = BiometricManager.from(this)
        val result = mgr.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK,
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun showBiometricPrompt() {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    MyApplication.isUnlocked = true
                    isLocked = false
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("解锁柏芸记账")
            .setSubtitle("验证指纹或面容以继续")
            .setNegativeButtonText("使用密码")
            .build()
        prompt.authenticate(info)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val openTheme = intent.getBooleanExtra(com.kelsuita.tally.ui.appearance.FontDownloads.EXTRA_OPEN_THEME, false)
        intent.removeExtra(com.kelsuita.tally.ui.appearance.FontDownloads.EXTRA_OPEN_THEME)
        if (openTheme) {
            requestedRoute = TallyRoute.FontSettings
            return
        }
        val action = intent.getStringExtra(MiuixWidgetEngine.EXTRA_WIDGET_ACTION)
        val targetTabResId = intent.getIntExtra(MiuixWidgetEngine.EXTRA_WIDGET_TARGET_TAB, 0)
        val screenshotPath = intent.getStringExtra(XiaoAiHookConfig.EXTRA_SCREENSHOT_PATH)
        // 一次性消费小组件/小爱 extras，避免旋转或重建 Activity 时重复触发
        intent.removeExtra(MiuixWidgetEngine.EXTRA_WIDGET_ACTION)
        intent.removeExtra(MiuixWidgetEngine.EXTRA_WIDGET_TARGET_TAB)
        intent.removeExtra(XiaoAiHookConfig.EXTRA_SCREENSHOT_PATH)
        when (action) {
            MiuixWidgetEngine.ACTION_OPEN_TAB -> {
                requestedTabId = when (targetTabResId) {
                    R.id.nav_details -> "details"
                    R.id.nav_budget -> "budget"
                    R.id.nav_assets -> "assets"
                    R.id.nav_stats -> "stats"
                    else -> "record"
                }
            }

            MiuixWidgetEngine.ACTION_QUICK_RECORD -> {
                requestedTabId = "record"
                quickRecordRequested = true
            }

            MiuixWidgetEngine.ACTION_AI_CHAT -> {
                requestedRoute = TallyRoute.AiChat(screenshotPath)
            }

            MiuixWidgetEngine.ACTION_FINANCIAL_REPORT -> {
                requestedRoute = TallyRoute.FinancialReport
            }

            MiuixWidgetEngine.ACTION_REIMBURSE,
            MiuixWidgetEngine.ACTION_AUTO_RENEWAL -> {
                requestedTabId = "budget"
            }
        }
    }
}
