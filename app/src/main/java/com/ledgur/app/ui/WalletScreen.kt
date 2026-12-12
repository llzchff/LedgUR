package com.ledgur.app.ui

import android.graphics.Bitmap
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.ledgur.app.LedgurApp
import com.ledgur.app.capture.InstalledApp
import com.ledgur.app.data.Balance
import com.ledgur.app.data.BalanceMath
import com.ledgur.app.data.BalanceSource
import com.ledgur.app.data.CardKind
import com.ledgur.app.data.Currencies
import com.ledgur.app.data.Direction
import com.ledgur.app.data.Txn
import com.ledgur.app.data.WalletCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.YearMonth

private val cardPalette = listOf(
    0xFF0F3D3E, 0xFFDB0011, 0xFF012169, 0xFF9FE870, 0xFF5741D9,
    0xFF1A1A1A, 0xFFE8A33D, 0xFF2E7D32, 0xFF6D4C41, 0xFF37474F,
)

private val barcodeFormats = listOf("CODE_128", "QR_CODE", "EAN_13", "UPC_A", "CODE_39", "PDF_417", "AZTEC", "DATA_MATRIX")

/** White text on dark cards, dark text on light ones (e.g. Wise green). */
private fun contentColorFor(argb: Long): Color {
    val c = Color(argb)
    val lum = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    return if (lum > 0.6f) Color(0xFF101418) else Color.White
}

/** The card's balances with its main currency first. */
private fun orderedBalances(card: WalletCard, all: List<Balance>): List<Balance> =
    all.filter { it.cardId == card.id }.sortedWith(compareBy({ it.currency != card.currency }, { it.currency }))

@Composable
fun WalletScreen(app: LedgurApp) {
    var openCardId by rememberSaveable { mutableStateOf<Long?>(null) }
    PushStack(
        target = openCardId,
        onPop = { openCardId = null },
        base = { WalletHome(app, onOpen = { openCardId = it }) },
        page = { id -> CardDetailPage(app, id, onBack = { openCardId = null }) },
    )
}

// ---------------- Wallet home ----------------

@Composable
private fun WalletHome(app: LedgurApp, onOpen: (Long) -> Unit) {
    val s = LocalStrings.current
    val cards by app.repo.cards.collectAsState()
    val balances by app.repo.balances.collectAsState()
    var creating by remember { mutableStateOf(false) }

    val payment = cards.filter { it.kind.holdsMoney }
    val other = cards.filter { !it.kind.holdsMoney }
    val (assets, owed) = remember(cards, balances) { BalanceMath.totalsByCurrency(cards, balances) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "title") {
                Column {
                    Text(s.tabWallet, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                    Text(s.walletPrivacy, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (assets.isNotEmpty() || owed.isNotEmpty()) {
                item(key = "totals") { TotalsCard(assets, owed, Modifier.animateItem()) }
            }
            if (cards.isEmpty()) {
                item(key = "empty") { EmptyState(s.walletEmptyTitle, s.walletEmptyBody, Modifier.animateItem()) }
            }
            if (payment.isNotEmpty()) item(key = "h-pay") { SectionHeader(s.paymentCards, Modifier.animateItem()) }
            items(payment, key = { "c-${it.id}" }) { card ->
                CardFace(card, orderedBalances(card, balances), Modifier.animateItem()) { onOpen(card.id) }
            }
            if (other.isNotEmpty()) item(key = "h-other") { SectionHeader(s.otherCards, Modifier.animateItem()) }
            items(other, key = { "c-${it.id}" }) { card ->
                CardFace(card, emptyList(), Modifier.animateItem()) { onOpen(card.id) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { creating = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(s.addCard) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }

    if (creating) CardEditorSheet(app, null, onDismiss = { creating = false })
}

/** Per-currency totals, like UnionPay's "all my cards" view - each currency kept separate, never converted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TotalsCard(assets: Map<String, BigDecimal>, owed: Map<String, BigDecimal>, modifier: Modifier) {
    val s = LocalStrings.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = modifier.fillMaxWidth().animateContentSize(Motion.screenSizeSpring),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(s.balances, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                assets.forEach { (cur, amt) ->
                    RollingText(
                        Fmt.money(amt, cur),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            if (owed.isNotEmpty()) {
                Text(s.owedOnCredit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(top = 6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    owed.forEach { (cur, amt) ->
                        RollingText(Fmt.money(amt, cur), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            Text(s.balancesNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
        }
    }
}

@Composable
private fun CardFace(card: WalletCard, balances: List<Balance>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val s = LocalStrings.current
    val interaction = remember { MutableInteractionSource() }
    val base = Color(card.color)
    val fg = contentColorFor(card.color)
    Box(
        modifier
            .fillMaxWidth()
            .then(rememberPressScale(interaction))
            .aspectRatio(1.586f)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(base, base.copy(alpha = 0.78f))))
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick)
            .padding(20.dp),
    ) {
        Column(Modifier.align(Alignment.TopStart)) {
            Text(card.issuer.ifBlank { s.kind(card.kind) }, color = fg, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            if (card.kind == CardKind.CREDIT && card.dueDay != null) {
                Text(s.dueOnDay(card.dueDay), color = fg.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
            }
        }
        if (card.network.isNotBlank()) {
            Text(
                card.network.uppercase(),
                color = fg,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.align(Alignment.TopEnd),
            )
        }
        if (card.last4.isNotBlank()) {
            Text(
                "••••  ${card.last4}",
                color = fg.copy(alpha = 0.9f),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }
        Row(Modifier.align(Alignment.BottomStart).fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(card.nickname, color = fg, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (card.expiry.isNotBlank()) {
                    Text(card.expiry, color = fg.copy(alpha = 0.8f), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (card.kind.holdsMoney) {
                Column(horizontalAlignment = Alignment.End) {
                    val main = balances.firstOrNull()
                    if (main == null) {
                        Text(s.balanceNotSet, color = fg.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                    } else {
                        if (card.kind == CardKind.CREDIT) {
                            Text(s.owed, color = fg.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
                        }
                        RollingText(Fmt.money(main.amount, main.currency), style = MaterialTheme.typography.headlineSmall, color = fg, fontWeight = FontWeight.Bold)
                        balances.drop(1).take(3).forEach { b ->
                            Text(Fmt.money(b.amount, b.currency), color = fg.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Card detail (pushed page) ----------------

@Composable
private fun CardDetailPage(app: LedgurApp, cardId: Long, onBack: () -> Unit) {
    val s = LocalStrings.current
    val cards by app.repo.cards.collectAsState()
    val balances by app.repo.balances.collectAsState()
    val txns by app.repo.txns.collectAsState()
    val home by app.prefs.homeCurrency.collectAsState()

    val card = cards.firstOrNull { it.id == cardId }
    var editingCard by remember { mutableStateOf(false) }
    var balanceSheet by remember { mutableStateOf<String?>(null) } // currency being edited, "" = new
    var editingTxn by remember { mutableStateOf<Txn?>(null) }

    if (card == null) {
        // Card was deleted - go back.
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val cardBalances = orderedBalances(card, balances)
    val cardTxns = txns.filter { it.cardId == card.id }
    val (from, to) = Fmt.monthRange(YearMonth.now())
    val spentThisMonth = cardTxns.filter { it.timestamp in from..to && !it.isTransfer }.fold(BigDecimal.ZERO) { acc, t ->
        val v = app.fx.convert(t.amount, t.currency, home) ?: BigDecimal.ZERO
        if (t.direction == Direction.OUT) acc.add(v) else acc.subtract(v)
    }
    val appLabel = remember(card.packageName) { if (card.packageName.isBlank()) null else app.ingest.appLabel(card.packageName) }

    Column(Modifier.fillMaxSize()) {
        // Top bar
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back) }
            Text(card.nickname, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            IconButton(onClick = { editingCard = true }) { Icon(Icons.Filled.Edit, contentDescription = s.edit) }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "face") { CardFace(card, cardBalances) { editingCard = true } }

            if (card.kind.holdsMoney) {
                item(key = "bal-h") { SectionHeader(s.balances) }
                items(cardBalances, key = { "b-${it.currency}" }) { b ->
                    BalanceRow(card, b, Modifier.animateItem()) { balanceSheet = b.currency }
                }
                item(key = "bal-add") {
                    Column {
                        OutlinedButton(onClick = { balanceSheet = "" }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (cardBalances.isEmpty()) s.setBalance else s.addCurrencyBalance)
                        }
                        Text(
                            s.balanceHelp,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                        )
                    }
                }
            }

            if (card.kind.hasBarcode && card.barcode.isNotBlank()) {
                item(key = "barcode") { BarcodeView(card.barcode, card.barcodeFormat) }
            }

            item(key = "details-h") { SectionHeader(s.cardDetails) }
            item(key = "details") {
                Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (card.kind.holdsMoney) {
                            Detail(s.linkedApp, appLabel ?: s.noAppLinked, warn = appLabel == null)
                            Detail(s.spentThisMonth, Fmt.money(spentThisMonth.max(BigDecimal.ZERO), home))
                        }
                        if (card.creditLimit.isNotBlank()) Detail(s.creditLimit, card.creditLimit)
                        card.dueDay?.let { Detail(s.paymentDue, s.dayOfMonth(it)) }
                        if (card.rewards.isNotBlank()) Detail(s.rewards, card.rewards)
                        if (card.notes.isNotBlank()) Detail(s.notes, card.notes)
                    }
                }
            }

            if (card.kind.holdsMoney) {
                item(key = "tx-h") { SectionHeader(s.recentTransactions) }
                if (cardTxns.isEmpty()) {
                    item(key = "tx-empty") {
                        Text(s.noTransactions, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
                    }
                }
                items(cardTxns.take(30), key = { "t-${it.id}" }) { t ->
                    TxnRow(t, card, home, app.fx, Modifier.animateItem()) { editingTxn = t }
                }
            }
        }
    }

    if (editingCard) CardEditorSheet(app, card, onDismiss = { editingCard = false })
    balanceSheet?.let { cur ->
        BalanceEditorSheet(app, card, cur.ifBlank { null }, cardBalances, onDismiss = { balanceSheet = null })
    }
    editingTxn?.let { t ->
        TxnEditorSheet(
            app = app,
            original = t,
            cards = cards.filter { it.kind.holdsMoney },
            defaultCardId = card.id,
            onDismiss = { editingTxn = null },
        )
    }
}

@Composable
private fun BalanceRow(card: WalletCard, b: Balance, modifier: Modifier, onClick: () -> Unit) {
    val s = LocalStrings.current
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (card.kind == CardKind.CREDIT) "${b.currency} · ${s.owed}" else b.currency,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(
                    s.balanceUpdated(Fmt.ago(b.updatedAt), Fmt.balanceSource(b.source)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RollingText(Fmt.money(b.amount, b.currency), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun Detail(label: String, value: String, warn: Boolean = false) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun BarcodeView(value: String, format: String) {
    val s = LocalStrings.current
    val isSquare = format == "QR_CODE" || format == "AZTEC" || format == "DATA_MATRIX"
    val bitmap = remember(value, format) {
        if (isSquare) barcodeBitmap(value, format, 600, 600) else barcodeBitmap(value, format, 900, 300)
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        if (bitmap != null) {
            Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(12.dp)) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    filterQuality = FilterQuality.None,
                    modifier = if (isSquare) Modifier.size(200.dp) else Modifier.fillMaxWidth().height(90.dp),
                )
            }
        } else {
            Text(s.cantDraw(format), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        Text(value, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp))
    }
}

private fun barcodeBitmap(value: String, format: String, w: Int, h: Int): ImageBitmap? = try {
    val matrix = MultiFormatWriter().encode(value, BarcodeFormat.valueOf(format), w, h)
    val width = matrix.width
    val height = matrix.height
    val pixels = IntArray(width * height)
    for (y in 0 until height) {
        val offset = y * width
        for (x in 0 until width) {
            pixels[offset + x] = if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE
        }
    }
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bmp.setPixels(pixels, 0, width, 0, 0, width, height)
    bmp.asImageBitmap()
} catch (e: Exception) {
    null
}

// ---------------- Sheets ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BalanceEditorSheet(
    app: LedgurApp,
    card: WalletCard,
    currency: String?,
    existing: List<Balance>,
    onDismiss: () -> Unit,
) {
    val s = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }

    val current = existing.firstOrNull { it.currency == currency }
    val taken = existing.map { it.currency }.toSet()
    val choices = (listOf(card.currency) + Currencies.common).distinct().filter { it == currency || it !in taken }
    var cur by remember { mutableStateOf(currency ?: choices.firstOrNull() ?: card.currency) }
    var amount by remember { mutableStateOf(current?.amount?.toPlainString() ?: "") }
    val parsed = amount.replace(",", "").let { if (it == "-" || it.isBlank()) null else it.toBigDecimalOrNull() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("${s.setBalance} · ${card.nickname}", style = MaterialTheme.typography.titleLarge)
            if (currency == null) {
                DropdownField(s.currency, choices, cur, { it }, { cur = it }, Modifier.fillMaxWidth())
            }
            OutlinedTextField(
                value = amount,
                onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' || it == ',' || it == '-' } },
                label = { Text(if (card.kind == CardKind.CREDIT) "${s.amountOwed} ($cur)" else "${s.balances} ($cur)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (current != null) {
                    TextButton(onClick = {
                        app.appScope.launch { app.repo.deleteBalance(card.id, current.currency) }
                        close()
                    }) { Text(s.removeBalance, color = MaterialTheme.colorScheme.error) }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { close() }) { Text(s.cancel) }
                Button(enabled = parsed != null, onClick = {
                    val value = parsed ?: return@Button
                    val c = cur
                    app.appScope.launch { app.repo.setBalance(card.id, c, value, BalanceSource.MANUAL) }
                    close()
                }) { Text(s.save) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CardEditorSheet(app: LedgurApp, original: WalletCard?, onDismiss: () -> Unit) {
    val s = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() { scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() } }

    var kind by remember { mutableStateOf(original?.kind ?: CardKind.DEBIT) }
    var nickname by remember { mutableStateOf(original?.nickname ?: "") }
    var issuer by remember { mutableStateOf(original?.issuer ?: "") }
    var network by remember { mutableStateOf(original?.network ?: "") }
    var last4 by remember { mutableStateOf(original?.last4 ?: "") }
    var expiry by remember { mutableStateOf(original?.expiry ?: "") }
    var color by remember { mutableStateOf(original?.color ?: cardPalette.first()) }
    var currency by remember { mutableStateOf(original?.currency ?: "USD") }
    var packageName by remember { mutableStateOf(original?.packageName ?: "") }
    var keywords by remember { mutableStateOf(original?.keywords ?: "") }
    var creditLimit by remember { mutableStateOf(original?.creditLimit ?: "") }
    var dueDay by remember { mutableStateOf(original?.dueDay?.toString() ?: "") }
    var rewards by remember { mutableStateOf(original?.rewards ?: "") }
    var barcode by remember { mutableStateOf(original?.barcode ?: "") }
    var barcodeFormat by remember { mutableStateOf(original?.barcodeFormat ?: "CODE_128") }
    var notes by remember { mutableStateOf(original?.notes ?: "") }
    var startBalance by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) { app.ingest.installedApps() }
    }

    val preview = WalletCard(
        kind = kind, nickname = nickname.ifBlank { s.cardNamePlaceholder }, issuer = issuer, network = network,
        last4 = last4, expiry = expiry, color = color, currency = currency, dueDay = dueDay.toIntOrNull(),
    )

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .imePadding()
                .animateContentSize(Motion.screenSizeSpring),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (original == null) s.newCard else s.editCard, style = MaterialTheme.typography.titleLarge)
            CardFace(preview, emptyList()) {}

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(cardPalette) { c ->
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(c))
                            .then(if (c == color) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                            .clickable { color = c },
                    )
                }
            }

            DropdownField(s.type, CardKind.entries.toList(), kind, { s.kind(it) }, { kind = it }, Modifier.fillMaxWidth())
            OutlinedTextField(nickname, { nickname = it }, label = { Text(s.cardName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(issuer, { issuer = it }, label = { Text(s.issuer) }, singleLine = true, modifier = Modifier.fillMaxWidth())

            if (kind == CardKind.DEBIT || kind == CardKind.CREDIT || kind == CardKind.PREPAID) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(network, { network = it }, label = { Text(s.network) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(
                        last4, { v -> last4 = v.filter { it.isDigit() }.take(4) },
                        label = { Text(s.last4) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(expiry, { v -> expiry = v.filter { it.isDigit() || it == '/' }.take(5) }, label = { Text(s.expiry) }, singleLine = true, modifier = Modifier.weight(1f))
                    if (kind == CardKind.CREDIT) {
                        OutlinedTextField(
                            dueDay, { v -> dueDay = v.filter { it.isDigit() }.take(2) },
                            label = { Text(s.dueDay) }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (kind == CardKind.CREDIT) {
                    OutlinedTextField(creditLimit, { creditLimit = it }, label = { Text(s.creditLimitOptional) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(rewards, { rewards = it }, label = { Text(s.rewardsHint) }, modifier = Modifier.fillMaxWidth())
            }

            if (kind.holdsMoney) {
                DropdownField(s.mainCurrency, (Currencies.common + currency).distinct(), currency, { it }, { currency = it }, Modifier.fillMaxWidth())
                if (original == null) {
                    OutlinedTextField(
                        startBalance, { v -> startBalance = v.filter { it.isDigit() || it == '.' || it == ',' || it == '-' } },
                        label = { Text(if (kind == CardKind.CREDIT) s.amountOwed else s.startingBalance) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                HorizontalDivider()
                Text(s.captureSection, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                DropdownField(
                    s.bankAppToWatch,
                    listOf<InstalledApp?>(null) + apps,
                    apps.firstOrNull { it.packageName == packageName } ?: if (packageName.isBlank()) null else InstalledApp(packageName, packageName),
                    { it?.label ?: s.none },
                    { packageName = it?.packageName ?: "" },
                    Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    keywords, { keywords = it },
                    label = { Text(s.smsKeywords) },
                    supportingText = { Text(s.smsKeywordsHelp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (kind.hasBarcode) {
                OutlinedTextField(barcode, { barcode = it.trim() }, label = { Text(s.memberNumber) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                DropdownField(s.barcodeType, barcodeFormats, barcodeFormat, { it.replace('_', ' ') }, { barcodeFormat = it }, Modifier.fillMaxWidth())
                if (barcode.isNotBlank()) BarcodeView(barcode, barcodeFormat)
            }

            OutlinedTextField(notes, { notes = it }, label = { Text(s.notes) }, modifier = Modifier.fillMaxWidth())

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (original != null) {
                    TextButton(onClick = {
                        val id = original.id
                        app.appScope.launch { app.repo.deleteCard(id) }
                        close()
                    }) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { close() }) { Text(s.cancel) }
                Button(enabled = nickname.isNotBlank(), onClick = {
                    val card = WalletCard(
                        id = original?.id ?: 0,
                        kind = kind,
                        nickname = nickname.trim(),
                        issuer = issuer.trim(),
                        network = network.trim(),
                        last4 = last4,
                        expiry = expiry,
                        color = color,
                        currency = currency,
                        packageName = if (kind.holdsMoney) packageName else "",
                        keywords = if (kind.holdsMoney) keywords.trim() else "",
                        creditLimit = creditLimit.trim(),
                        dueDay = dueDay.toIntOrNull()?.coerceIn(1, 31),
                        rewards = rewards.trim(),
                        barcode = barcode,
                        barcodeFormat = barcodeFormat,
                        notes = notes.trim(),
                        sort = original?.sort ?: 0,
                    )
                    val start = startBalance.replace(",", "").toBigDecimalOrNull()
                    app.appScope.launch {
                        val id = app.repo.saveCard(card)
                        if (original == null && start != null && card.kind.holdsMoney) {
                            app.repo.setBalance(id, card.currency, start, BalanceSource.MANUAL)
                        }
                    }
                    close()
                }) { Text(s.save) }
            }
        }
    }
}
