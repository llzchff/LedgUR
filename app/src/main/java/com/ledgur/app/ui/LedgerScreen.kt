package com.ledgur.app.ui

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ledgur.app.LedgurApp
import com.ledgur.app.capture.Categorizer
import com.ledgur.app.data.Categories
import com.ledgur.app.data.Currencies
import com.ledgur.app.data.Direction
import com.ledgur.app.data.Txn
import com.ledgur.app.data.WalletCard
import com.ledgur.app.fx.FxRates
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

private data class MonthSummary(
    val spent: BigDecimal,
    val income: BigDecimal,
    val byCategory: List<Pair<String, BigDecimal>>,
    val unconverted: Int,
)

private fun summarize(txns: List<Txn>, home: String, fx: FxRates): MonthSummary {
    var spent = BigDecimal.ZERO
    var income = BigDecimal.ZERO
    var unconverted = 0
    val cats = HashMap<String, BigDecimal>()
    for (t in txns) {
        if (t.isTransfer) continue
        val v = fx.convert(t.amount, t.currency, home)
        if (v == null) { unconverted++; continue }
        if (t.direction == Direction.IN && t.category == Categories.INCOME) {
            income = income.add(v)
        } else {
            // Refunds (money in that isn't income) reduce spending in their category.
            val signed = if (t.direction == Direction.OUT) v else v.negate()
            spent = spent.add(signed)
            cats[t.category] = (cats[t.category] ?: BigDecimal.ZERO).add(signed)
        }
    }
    val byCat = cats.entries.filter { it.value.signum() > 0 }.sortedByDescending { it.value }.map { it.key to it.value }
    return MonthSummary(spent.max(BigDecimal.ZERO), income, byCat, unconverted)
}

@Composable
fun LedgerScreen(app: LedgurApp) {
    val s = LocalStrings.current
    val allTxns by app.repo.txns.collectAsState()
    val cards by app.repo.cards.collectAsState()
    val home by app.prefs.homeCurrency.collectAsState()
    val fxState by app.fx.state.collectAsState()

    var month by remember { mutableStateOf(YearMonth.now()) }
    var cardFilter by remember { mutableStateOf<Long?>(null) }
    var editing by remember { mutableStateOf<Txn?>(null) }
    var creating by remember { mutableStateOf(false) }

    val moneyCards = cards.filter { it.kind.holdsMoney }
    val (from, to) = Fmt.monthRange(month)
    val monthTxns = allTxns.filter { it.timestamp in from..to && (cardFilter == null || it.cardId == cardFilter) }
    val summary = remember(monthTxns, home, fxState) { summarize(monthTxns, home, app.fx) }
    val cardById = cards.associateBy { it.id }
    val grouped = monthTxns.groupBy { Fmt.localDate(it.timestamp) }.toSortedMap(Comparator.reverseOrder<LocalDate>())

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                MonthHeader(month, onPrev = { month = month.minusMonths(1) }, onNext = { month = month.plusMonths(1) })
            }
            item(key = "summary") {
                SummaryCard(summary, home)
            }
            item(key = "filter") {
                DropdownField(
                    label = s.card,
                    options = listOf<WalletCard?>(null) + moneyCards,
                    selected = moneyCards.firstOrNull { it.id == cardFilter },
                    optionLabel = { it?.nickname ?: s.allCards },
                    onSelect = { cardFilter = it?.id },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
            if (monthTxns.isEmpty()) {
                item(key = "empty") {
                    EmptyState(s.ledgerEmptyTitle, s.ledgerEmptyBody, Modifier.animateItem())
                }
            }
            grouped.forEach { (day, list) ->
                item(key = "day-$day") {
                    Text(
                        Fmt.dayHeader(day),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp, start = 4.dp).animateItem(),
                    )
                }
                items(list, key = { "t-${it.id}" }) { t ->
                    TxnRow(
                        t = t,
                        card = t.cardId?.let { cardById[it] },
                        home = home,
                        fx = app.fx,
                        modifier = Modifier.animateItem(),
                        onClick = { editing = t },
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { creating = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(s.add) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        )
    }

    if (creating || editing != null) {
        TxnEditorSheet(
            app = app,
            original = editing,
            cards = moneyCards,
            defaultCardId = cardFilter,
            onDismiss = { creating = false; editing = null },
        )
    }
}

@Composable
private fun MonthHeader(month: YearMonth, onPrev: () -> Unit, onNext: () -> Unit) {
    val s = LocalStrings.current
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) { Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = s.previousMonth) }
        AnimatedContent(
            targetState = month,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(Motion.screenSpring) { it * dir / 2 } + fadeIn(Motion.fadeIn)) togetherWith
                    (slideOutHorizontally(Motion.screenSpring) { -it * dir / 2 } + fadeOut(Motion.fadeOut))
            },
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.Center,
            label = "month",
        ) { m ->
            Text(
                Fmt.month(m),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
        IconButton(onClick = onNext, enabled = month < YearMonth.now()) {
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = s.nextMonth)
        }
    }
}

@Composable
private fun SummaryCard(sum: MonthSummary, home: String) {
    val s = LocalStrings.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth().animateContentSize(Motion.screenSizeSpring),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(s.spent, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            // Telegram-style rolling digits whenever the total changes.
            RollingText(
                Fmt.money(sum.spent, home),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            if (sum.income.signum() > 0) {
                Text(
                    s.income(Fmt.money(sum.income, home)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            if (sum.unconverted > 0) {
                Text(
                    s.notConverted(sum.unconverted),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            if (sum.byCategory.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                val top = sum.byCategory.first().second
                sum.byCategory.take(5).forEach { (cat, v) ->
                    CategoryBar(s.categoryName(cat), cat, v, top, home)
                }
            }
        }
    }
}

@Composable
private fun CategoryBar(label: String, key: String, value: BigDecimal, max: BigDecimal, home: String) {
    val target = if (max.signum() == 0) 0f else value.toFloat() / max.toFloat()
    val fraction by animateFloatAsState(target, Motion.floatSpring, label = "bar-$key")
    Column(Modifier.padding(vertical = 4.dp)) {
        Row {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
            Text(Fmt.money(value, home), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp).height(6.dp),
        )
    }
}

private val categoryColors = listOf(
    Color(0xFF26A69A), Color(0xFFEF6C00), Color(0xFF5C6BC0), Color(0xFFAB47BC), Color(0xFF8D6E63),
    Color(0xFF43A047), Color(0xFFEC407A), Color(0xFF29B6F6), Color(0xFFFFB300), Color(0xFF78909C),
)

fun categoryColor(category: String): Color = categoryColors[Math.floorMod(category.hashCode(), categoryColors.size)]

@Composable
fun TxnRow(t: Txn, card: WalletCard?, home: String, fx: FxRates, modifier: Modifier, onClick: () -> Unit) {
    val s = LocalStrings.current
    val isIn = t.direction == Direction.IN
    val categoryLabel = s.categoryName(t.category)
    val title = t.merchant.ifBlank { if (t.isTransfer) s.transfer else categoryLabel }
    val converted = if (t.currency != home) fx.convert(t.amount, t.currency, home) else null
    val green = if (androidx.compose.foundation.isSystemInDarkTheme()) IncomeGreenDark else IncomeGreen

    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp)
            .alpha(if (t.isTransfer) 0.65f else 1f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).background(categoryColor(t.category).copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (t.isTransfer) "⇄" else categoryLabel.take(1),
                color = categoryColor(t.category),
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(card?.nickname, if (t.merchant.isNotBlank() && !t.isTransfer) categoryLabel else null, Fmt.time(t.timestamp))
            Text(sub.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                Fmt.signedMoney(t.amount, t.currency, isIn),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (isIn) green else MaterialTheme.colorScheme.onSurface,
            )
            if (converted != null) {
                Text("≈ ${Fmt.money(converted, home)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ---------------- Editor sheet ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TxnEditorSheet(
    app: LedgurApp,
    original: Txn?,
    cards: List<WalletCard>,
    defaultCardId: Long?,
    onDismiss: () -> Unit,
    prefillTimestamp: Long? = null,
    /** Called on a background thread after the transaction is stored. */
    onSaved: (Long) -> Unit = {},
) {
    val s = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val home by app.prefs.homeCurrency.collectAsState()

    val initialCard = cards.firstOrNull { it.id == (original?.cardId ?: defaultCardId) }
    var amount by remember { mutableStateOf(original?.amount?.toPlainString() ?: "") }
    var currency by remember { mutableStateOf(original?.currency ?: initialCard?.currency ?: home) }
    var direction by remember { mutableStateOf(original?.direction ?: Direction.OUT) }
    var merchant by remember { mutableStateOf(original?.merchant ?: "") }
    var category by remember { mutableStateOf(original?.category ?: Categories.UNCATEGORIZED) }
    var cardId by remember { mutableStateOf(original?.cardId ?: defaultCardId) }
    var note by remember { mutableStateOf(original?.note ?: "") }
    var timestamp by remember { mutableStateOf(original?.timestamp ?: prefillTimestamp ?: System.currentTimeMillis()) }
    var rememberRule by remember { mutableStateOf(true) }

    // Hide the sheet with its slide-down animation first, then remove it.
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    val parsedAmount = amount.replace(",", "").toBigDecimalOrNull()
    val valid = parsedAmount != null && parsedAmount.signum() > 0

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .imePadding()
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (original == null) s.newTransaction else s.editTransaction, style = MaterialTheme.typography.titleLarge)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(Direction.OUT to s.moneyOut, Direction.IN to s.moneyIn).forEach { (d, label) ->
                    if (direction == d) {
                        Button(onClick = { direction = d }, modifier = Modifier.weight(1f)) { Text(label) }
                    } else {
                        OutlinedButton(onClick = { direction = d }, modifier = Modifier.weight(1f)) { Text(label) }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = amount,
                    onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' || it == ',' } },
                    label = { Text(s.amount) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                )
                val currencies = (Currencies.common + currency).distinct()
                DropdownField(s.currency, currencies, currency, { it }, { currency = it }, Modifier.width(120.dp))
            }

            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text(if (direction == Direction.IN) s.from else s.merchant) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            DropdownField(s.category, Categories.all, category, { s.categoryName(it) }, { category = it }, Modifier.fillMaxWidth())

            DropdownField(
                label = s.card,
                options = listOf<WalletCard?>(null) + cards,
                selected = cards.firstOrNull { it.id == cardId },
                optionLabel = { it?.nickname ?: s.noCard },
                onSelect = { c ->
                    cardId = c?.id
                    if (original == null && c != null) currency = c.currency
                },
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedButton(
                onClick = {
                    val d = Fmt.localDate(timestamp)
                    DatePickerDialog(context, { _, y, m, day ->
                        val time = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalTime()
                        timestamp = LocalDate.of(y, m + 1, day).atTime(time)
                            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(s.date(Fmt.dateTime(timestamp))) }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(s.note) },
                modifier = Modifier.fillMaxWidth(),
            )

            if (merchant.isNotBlank() && category != (original?.category ?: Categories.UNCATEGORIZED)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = rememberRule, onCheckedChange = { rememberRule = it })
                    Text(s.alwaysUse(s.categoryName(category), merchant), style = MaterialTheme.typography.bodyMedium)
                }
            }

            if (original?.transferGroup != null) {
                HorizontalDivider()
                Text(s.linkedTransfer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = {
                    val g = original.transferGroup ?: return@TextButton
                    app.appScope.launch { app.repo.unlinkTransfer(g) }
                    close()
                }) { Text(s.unlinkTransfer) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (original != null) {
                    TextButton(onClick = {
                        val id = original.id
                        app.appScope.launch { app.repo.deleteTxn(id) }
                        close()
                    }) { Text(s.delete, color = MaterialTheme.colorScheme.error) }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { close() }) { Text(s.cancel) }
                Button(enabled = valid, onClick = {
                    val amt = parsedAmount ?: return@Button
                    val txn = (original ?: Txn(timestamp = timestamp, amount = amt, currency = currency)).copy(
                        timestamp = timestamp,
                        amount = amt,
                        currency = currency,
                        direction = direction,
                        merchant = merchant.trim(),
                        category = category,
                        cardId = cardId,
                        note = note,
                    )
                    val saveRule = rememberRule && merchant.isNotBlank() && category != (original?.category ?: Categories.UNCATEGORIZED)
                    val ruleKey = Categorizer.merchantKey(merchant)
                    // App-wide scope: the write must survive this sheet closing.
                    app.appScope.launch {
                        if (saveRule) app.repo.setRule(ruleKey, category)
                        val id = if (original == null) {
                            app.ingest.addManual(txn)
                        } else {
                            app.repo.updateTxn(txn); txn.id
                        }
                        if (original != null && original.transferGroup == null) app.repo.getTxn(id)?.let { app.ingest.matchTransfer(it) }
                        onSaved(id)
                    }
                    close()
                }) { Text(s.save) }
            }
        }
    }
}
