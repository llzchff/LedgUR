package com.ledgur.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ledgur.app.LedgurApp
import com.ledgur.app.capture.Categorizer
import com.ledgur.app.capture.TxParser
import com.ledgur.app.data.Currencies
import com.ledgur.app.data.Direction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun toast(context: Context, msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

@Composable
fun SettingsScreen(app: LedgurApp) {
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    PushStack(
        target = page,
        onPop = { page = null },
        base = { SettingsHome(app, onOpenLanguage = { page = "language" }) },
        page = { LanguagePage(app, onBack = { page = null }) },
    )
}

@Composable
private fun SettingsHome(app: LedgurApp, onOpenLanguage: () -> Unit) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val home by app.prefs.homeCurrency.collectAsState()
    val langCode by app.prefs.language.collectAsState()
    val fxState by app.fx.state.collectAsState()

    // Re-check permissions every time you come back from the system settings screen.
    var resumeTick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumeTick++
        onPauseOrDispose { }
    }
    val notifAccess = remember(resumeTick) {
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }
    var smsGranted by remember(resumeTick) {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED)
    }
    var smsEnabled by remember { mutableStateOf(app.prefs.smsCaptureEnabled) }
    var lockEnabled by remember { mutableStateOf(app.prefs.lockEnabled) }
    var refreshing by remember { mutableStateOf(false) }

    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> smsGranted = granted }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) app.appScope.launch {
            val ok = exportCsv(context, app, uri)
            withContext(Dispatchers.Main) { toast(context, if (ok) s.exported else s.exportFailed) }
        }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Text(s.tabSettings, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        }

        // ---------- Language ----------
        item { SectionHeader(s.language) }
        item {
            val current = AppLanguage.from(langCode)
            Card(onClick = onOpenLanguage, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.language, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(current.nativeName ?: s.followSystem, color = MaterialTheme.colorScheme.primary)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        }

        // ---------- Capture ----------
        item { SectionHeader(s.autoCapture) }
        item {
            SettingsCard {
                StatusLine(ok = notifAccess, okText = s.notifOn, badText = s.notifOff)
                if (!notifAccess) {
                    Button(
                        onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(s.turnOnNotif) }
                    Text(s.restrictedHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
                    }, modifier = Modifier.fillMaxWidth()) { Text(s.openAppInfo) }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                StatusLine(ok = smsGranted, okText = s.smsOk, badText = s.smsNo)
                if (!smsGranted) {
                    OutlinedButton(onClick = { smsLauncher.launch(Manifest.permission.RECEIVE_SMS) }, modifier = Modifier.fillMaxWidth()) {
                        Text(s.allowSms)
                    }
                }
                SwitchRow(s.captureSms, s.captureSmsSub, smsEnabled) { smsEnabled = it; app.prefs.smsCaptureEnabled = it }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                FilledTonalButton(
                    onClick = {
                        app.appScope.launch {
                            val n = app.ingest.autoLinkApps()
                            withContext(Dispatchers.Main) { toast(context, if (n == 0) s.noNewMatches else s.linkedN(n)) }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(s.findApps) }
                Text(s.appsPerCard, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // ---------- Currency ----------
        item { SectionHeader(s.currencyRates) }
        item {
            SettingsCard {
                DropdownField(
                    s.showTotalsIn,
                    Currencies.common.filter { it !in Currencies.crypto || it == "USDT" },
                    home,
                    { it },
                    { app.prefs.setHomeCurrency(it) },
                    Modifier.fillMaxWidth(),
                )
                Text(
                    s.ratesUpdated(Fmt.ago(fxState.updatedAt)) + (fxState.lastError?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                OutlinedButton(
                    enabled = !refreshing,
                    onClick = {
                        refreshing = true
                        app.appScope.launch {
                            val err = app.fx.refresh()
                            withContext(Dispatchers.Main) {
                                refreshing = false
                                toast(context, err ?: s.ratesUpdatedToast)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) { Text(if (refreshing) s.updating else s.updateRates) }
                CoinGeckoKeyField(app)
            }
        }

        // ---------- Security & backup ----------
        item { SectionHeader(s.securityBackup) }
        item {
            SettingsCard {
                SwitchRow(s.appLock, s.appLockSub, lockEnabled) { lockEnabled = it; app.prefs.lockEnabled = it }
                OutlinedButton(
                    onClick = { exportLauncher.launch("ledgur-transactions.csv") },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(s.exportCsv) }
                Text(s.exportHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // ---------- Parser playground ----------
        item { SectionHeader(s.testParser) }
        item { ParserTester(home) }

        item {
            Text(
                s.footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )
        }
    }
}

// ---------------- Language page (pushed) ----------------

@Composable
private fun LanguagePage(app: LedgurApp, onBack: () -> Unit) {
    val s = LocalStrings.current
    val langCode by app.prefs.language.collectAsState()
    val selected = AppLanguage.from(langCode)

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back) }
            Text(s.language, style = MaterialTheme.typography.titleLarge)
        }
        Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Column {
                AppLanguage.entries.forEachIndexed { i, lang ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = 16.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { app.prefs.setLanguage(lang.code) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(lang.nativeName ?: s.followSystem, style = MaterialTheme.typography.bodyLarge)
                            if (lang == AppLanguage.SYSTEM) {
                                Text(
                                    I18n.systemLanguageName(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                            AnimatedVisibility(
                                visible = lang == selected,
                                enter = scaleIn(Motion.bouncySpring) + fadeIn(Motion.fadeIn),
                                exit = scaleOut(Motion.floatSpring) + fadeOut(Motion.fadeOut),
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Pieces ----------------

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp).animateContentSize(Motion.screenSizeSpring), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content()
        }
    }
}

@Composable
private fun StatusLine(ok: Boolean, okText: String, badText: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("●", color = if (ok) IncomeGreen else MaterialTheme.colorScheme.error)
        Spacer(Modifier.width(8.dp))
        Text(if (ok) okText else badText, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun CoinGeckoKeyField(app: LedgurApp) {
    val s = LocalStrings.current
    var show by remember { mutableStateOf(false) }
    var key by remember { mutableStateOf(app.prefs.coingeckoKey) }
    TextButton(onClick = { show = !show }) { Text(if (show) s.hideCryptoOptions else s.cryptoOptions) }
    AnimatedVisibility(visible = show) {
        Column {
            Text(s.cryptoHelp, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = key,
                onValueChange = { key = it; app.prefs.coingeckoKey = it },
                label = { Text(s.coingeckoKey) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ParserTester(home: String) {
    val s = LocalStrings.current
    var text by remember { mutableStateOf("") }
    val result = remember(text, home) { if (text.isBlank()) null else TxParser.parse(text, home) }
    val balanceOnly = remember(text, home) { if (text.isBlank() || result != null) null else TxParser.parseBalanceOnly(text, home) }
    SettingsCard {
        Text(s.testParserHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(s.message) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
        )
        if (text.isNotBlank()) {
            val out = when {
                TxParser.isNoise(text) -> s.parserIgnored
                result == null && balanceOnly != null -> "${s.pBalance}: ${Fmt.money(balanceOnly.amount, balanceOnly.currency)}"
                result == null -> s.parserNothing
                else -> buildString {
                    appendLine("${s.pAmount}: ${Fmt.money(result.amount, result.currency)} ${if (result.currencyGuessed) s.currencyGuessed else ""}")
                    appendLine("${s.pDirection}: ${if (result.direction == Direction.IN) s.moneyIn else s.moneyOut}")
                    appendLine("${s.pMerchant}: ${result.merchant.ifBlank { "-" }}")
                    appendLine("${s.pCard}: ${result.last4 ?: "-"}")
                    val bal = result.balance
                    if (bal != null) appendLine("${s.pBalance}: ${Fmt.money(bal, result.balanceCurrency ?: result.currency)}")
                    appendLine("${s.pCategory}: ${s.categoryName(Categorizer.categorize(result.merchant, text, result.direction, emptyMap(), result.isConversion))}")
                    if (result.transferHint || result.isConversion) append(s.looksLikeTransfer)
                }
            }
            Text(out, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun csv(s: String): String = "\"" + s.replace("\"", "\"\"") + "\""

/** Blocking - runs on the IO dispatcher. */
private fun exportCsv(context: Context, app: LedgurApp, uri: Uri): Boolean = try {
    val cards = app.repo.cards.value.associateBy { it.id }
    val home = app.prefs.homeCurrency.value
    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { w ->
        w.write("date,time,card,direction,amount,currency,amount_$home,merchant,category,transfer_group,source,note\n")
        app.repo.txns.value.sortedBy { it.timestamp }.forEach { t ->
            val d = Fmt.localDate(t.timestamp)
            val converted = app.fx.convert(t.amount, t.currency, home)?.setScale(2, java.math.RoundingMode.HALF_UP)?.toPlainString() ?: ""
            w.write(
                listOf(
                    d.toString(), Fmt.time(t.timestamp), csv(t.cardId?.let { cards[it]?.nickname } ?: ""),
                    t.direction.name, t.amount.toPlainString(), t.currency, converted, csv(t.merchant), csv(t.category),
                    t.transferGroup ?: "", t.source.name, csv(t.note),
                ).joinToString(",") + "\n"
            )
        }
    } ?: return false
    true
} catch (e: Exception) {
    false
}
