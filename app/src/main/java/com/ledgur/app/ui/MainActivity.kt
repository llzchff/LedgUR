package com.ledgur.app.ui

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBox
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.ledgur.app.LedgurApp
import com.ledgur.app.data.RawStatus

private enum class Tab(val icon: ImageVector) {
    LEDGER(Icons.Filled.Home),
    WALLET(Icons.Filled.AccountBox),
    INBOX(Icons.Filled.Email),
    SETTINGS(Icons.Filled.Settings);

    fun label(s: Strings) = when (this) {
        LEDGER -> s.tabLedger
        WALLET -> s.tabWallet
        INBOX -> s.tabInbox
        SETTINGS -> s.tabSettings
    }
}

class MainActivity : FragmentActivity() {

    private var unlocked by mutableStateOf(false)
    private var backgroundedAt = 0L
    private lateinit var prompt: BiometricPrompt

    private val app get() = application as LedgurApp

    private fun canAuthenticate(): Boolean =
        BiometricManager.from(this).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL) ==
            BiometricManager.BIOMETRIC_SUCCESS

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                unlocked = true
            }
        })

        unlocked = !app.prefs.lockEnabled || !canAuthenticate()

        setContent {
            val langCode by app.prefs.language.collectAsState()
            val strings = remember(langCode) { I18n.apply(langCode) }

            // Language switch: content re-renders in the new language and fades in, Telegram-style - no restart.
            val fade = remember { Animatable(1f) }
            var firstLang by remember { mutableStateOf(true) }
            LaunchedEffect(langCode) {
                if (firstLang) {
                    firstLang = false
                } else {
                    fade.snapTo(0.15f)
                    fade.animateTo(1f, tween(360, easing = Motion.EaseOutQuint))
                }
            }

            CompositionLocalProvider(LocalStrings provides strings) {
                LedgurTheme {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }) {
                        AnimatedContent(
                            targetState = unlocked,
                            transitionSpec = {
                                (fadeIn(Motion.fadeIn) + scaleIn(initialScale = 0.96f, animationSpec = Motion.floatSpring)) togetherWith
                                    fadeOut(Motion.fadeOut)
                            },
                            label = "lock",
                        ) { isUnlocked ->
                            if (isUnlocked) AppRoot(app) else LockScreen(onUnlock = ::authenticate)
                        }
                    }
                }
            }
        }
        if (!unlocked) window.decorView.post { authenticate() }
    }

    override fun onStop() {
        super.onStop()
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        // Re-lock after a minute in the background.
        val away = SystemClock.elapsedRealtime() - backgroundedAt
        if (backgroundedAt > 0 && unlocked && app.prefs.lockEnabled && canAuthenticate() && away > 60_000) {
            unlocked = false
            window.decorView.post { authenticate() }
        }
    }

    private fun authenticate() {
        if (!canAuthenticate()) { unlocked = true; return }
        val s = I18n.current
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(s.unlockPromptTitle)
            .setSubtitle(s.unlockPromptSubtitle)
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(info)
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    val s = LocalStrings.current
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            Text(s.lockedTitle, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(24.dp))
            Button(onClick = onUnlock) { Text(s.unlock) }
        }
    }
}

@Composable
private fun AppRoot(app: LedgurApp) {
    val s = LocalStrings.current
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val raw by app.repo.raw.collectAsState()
    val unparsed = raw.count { it.status == RawStatus.UNPARSED }

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEachIndexed { i, tab ->
                    NavigationBarItem(
                        selected = tabIndex == i,
                        onClick = { tabIndex = i },
                        icon = {
                            if (tab == Tab.INBOX && unparsed > 0) {
                                BadgedBox(badge = { Badge { Text(if (unparsed > 99) "99+" else unparsed.toString()) } }) {
                                    Icon(tab.icon, contentDescription = tab.label(s))
                                }
                            } else {
                                Icon(tab.icon, contentDescription = tab.label(s))
                            }
                        },
                        label = { Text(tab.label(s)) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            // Direction-aware, springy slide + cross-fade between tabs.
            AnimatedContent(
                targetState = tabIndex,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(Motion.screenSpring) { full -> dir * full / 5 } + fadeIn(Motion.fadeIn)) togetherWith
                        (slideOutHorizontally(Motion.screenSpring) { full -> -dir * full / 5 } + fadeOut(Motion.fadeOut)) using
                        SizeTransform(clip = false)
                },
                label = "tabs",
            ) { index ->
                when (Tab.entries[index]) {
                    Tab.LEDGER -> LedgerScreen(app)
                    Tab.WALLET -> WalletScreen(app)
                    Tab.INBOX -> InboxScreen(app)
                    Tab.SETTINGS -> SettingsScreen(app)
                }
            }
        }
    }
}
