package com.ledgur.app.capture

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.ledgur.app.data.BalanceSource
import com.ledgur.app.data.CardKind
import com.ledgur.app.data.Categories
import com.ledgur.app.data.Prefs
import com.ledgur.app.data.RawMessage
import com.ledgur.app.data.RawStatus
import com.ledgur.app.data.Repository
import com.ledgur.app.data.TxSource
import com.ledgur.app.data.Txn
import com.ledgur.app.data.WalletCard
import com.ledgur.app.fx.FxRates
import java.math.BigDecimal
import java.math.MathContext
import java.util.UUID

data class InstalledApp(val label: String, val packageName: String)

/**
 * The capture pipeline: raw message -> inbox -> parse -> pick card -> dedupe -> categorise -> save
 * (updating the card's balance) -> transfer matching.
 * All methods block; call them from Dispatchers.IO.
 */
class Ingest(
    private val context: Context,
    private val repo: Repository,
    private val fx: FxRates,
    private val prefs: Prefs,
) {
    private val dedupeWindowMs = 10 * 60 * 1000L
    private val transferWindowMs = 3 * 24 * 60 * 60 * 1000L

    /** Cards that hold money - the only ones that can receive captured transactions. */
    private fun moneyCards(): List<WalletCard> {
        if (repo.cards.value.isEmpty()) {
            repo.seedIfEmpty(); repo.refreshAll()
        }
        return repo.cards.value.filter { it.kind.holdsMoney }
    }

    // ---------- Entry points ----------

    fun onNotification(pkg: String, title: String, body: String, ts: Long) {
        val candidates = moneyCards().filter { it.packageName == pkg }
        if (candidates.isEmpty()) return // not one of your bank apps
        if (repo.rawSeenRecently(pkg, title, body, ts - dedupeWindowMs)) return
        process(source = pkg, sender = appLabel(pkg), title = title, body = body, ts = ts, candidates = candidates, txSource = TxSource.NOTIFICATION)
    }

    fun onSms(sender: String, body: String, ts: Long) {
        if (!prefs.smsCaptureEnabled) return
        val candidates = moneyCards().filter { c -> keywordMatches(c.keywords, sender) || keywordMatches(c.keywords, body) }
        if (candidates.isEmpty()) return // personal texts are never stored
        if (repo.rawSeenRecently("sms", "", body, ts - dedupeWindowMs)) return
        process(source = "sms", sender = sender, title = "", body = body, ts = ts, candidates = candidates, txSource = TxSource.SMS)
    }

    /** Re-run the parser on an inbox message (e.g. after you linked the right app). */
    fun reprocess(raw: RawMessage): Boolean {
        val candidates = if (raw.source == "sms") {
            moneyCards().filter { keywordMatches(it.keywords, raw.sender) || keywordMatches(it.keywords, raw.body) }
        } else {
            moneyCards().filter { it.packageName == raw.source }
        }
        val text = joinText(raw.title, raw.body)
        val card = pickCard(candidates, text)
        val parsed = TxParser.parse(text, card?.currency ?: "USD")
        if (parsed == null) {
            val bal = TxParser.parseBalanceOnly(text, card?.currency ?: "USD") ?: return false
            if (card == null || card.kind == CardKind.CREDIT) return false
            repo.setBalance(card.id, bal.currency, bal.amount, BalanceSource.ALERT)
            repo.setRawStatus(raw.id, RawStatus.BALANCE, null)
            return true
        }
        val txSource = if (raw.source == "sms") TxSource.SMS else TxSource.NOTIFICATION
        val id = saveParsed(parsed, card, raw.timestamp, raw.id, txSource, text)
        repo.setRawStatus(raw.id, RawStatus.PARSED, id)
        return true
    }

    /** Manual entries go through the same categorisation, balance update and transfer matching. */
    fun addManual(t: Txn): Long {
        val category = if (t.category == Categories.UNCATEGORIZED) {
            Categorizer.categorize(t.merchant, t.merchant, t.direction, repo.rules.value)
        } else t.category
        val id = repo.addTxn(t.copy(category = category, source = TxSource.MANUAL))
        repo.getTxn(id)?.let { matchTransfer(it) }
        return id
    }

    // ---------- Pipeline ----------

    private fun joinText(title: String, body: String): String =
        listOf(title, body).filter { it.isNotBlank() }.joinToString("\n")

    private fun process(
        source: String, sender: String, title: String, body: String, ts: Long,
        candidates: List<WalletCard>, txSource: TxSource,
    ) {
        val text = joinText(title, body)
        val rawId = repo.insertRaw(
            RawMessage(timestamp = ts, source = source, sender = sender, title = title, body = body, status = RawStatus.UNPARSED)
        )
        if (TxParser.isNoise(text)) {
            repo.setRawStatus(rawId, RawStatus.IGNORED, null); return
        }
        val card = pickCard(candidates, text)
        val parsed = TxParser.parse(text, card?.currency ?: "USD")
        if (parsed == null) {
            // Maybe it's a balance-only alert ("Your available balance is $2,340.11").
            val bal = TxParser.parseBalanceOnly(text, card?.currency ?: "USD")
            if (bal != null && card != null && card.kind != CardKind.CREDIT) {
                repo.setBalance(card.id, bal.currency, bal.amount, BalanceSource.ALERT)
                repo.setRawStatus(rawId, RawStatus.BALANCE, null)
            }
            return // otherwise stays UNPARSED in the inbox
        }

        val dup = repo.findDuplicate(parsed.amount, parsed.currency, parsed.direction, ts, dedupeWindowMs)
        if (dup != null && dup.cardId == card?.id) {
            repo.setRawStatus(rawId, RawStatus.DUPLICATE, dup.id); return
        }
        val id = saveParsed(parsed, card, ts, rawId, txSource, text)
        repo.setRawStatus(rawId, RawStatus.PARSED, id)
    }

    private fun saveParsed(p: ParseResult, card: WalletCard?, ts: Long, rawId: Long, src: TxSource, text: String): Long {
        val category = when {
            p.isConversion -> Categories.TRANSFER
            p.transferHint && p.merchant.isBlank() -> Categories.TRANSFER
            else -> Categorizer.categorize(p.merchant, text, p.direction, repo.rules.value)
        }
        val txn = Txn(
            timestamp = ts,
            amount = p.amount,
            currency = p.currency,
            direction = p.direction,
            merchant = p.merchant,
            category = category,
            cardId = card?.id,
            source = src,
            rawId = rawId,
            note = if (p.currencyGuessed) "Currency guessed from \"\$\"" else "",
        )
        val id = repo.addTxn(txn, p.balance, p.balanceCurrency)
        repo.getTxn(id)?.let { matchTransfer(it) }
        return id
    }

    private fun pickCard(candidates: List<WalletCard>, text: String): WalletCard? {
        if (candidates.size <= 1) return candidates.firstOrNull()
        val last4 = TxParser.parse(text, "USD")?.last4
        if (last4 != null) candidates.firstOrNull { it.last4 == last4 }?.let { return it }
        candidates.firstOrNull { it.keywords.isNotBlank() && keywordMatches(it.keywords, text) }?.let { return it }
        return candidates.first()
    }

    // ---------- Transfers between your own cards ----------

    private val matchableCategories = setOf(Categories.UNCATEGORIZED, Categories.INCOME, Categories.TRANSFER)

    /**
     * Money leaving one of your cards and roughly the same value arriving on another within 3 days
     * is a transfer, not spending. Different currencies are compared using the latest rates (3% tolerance
     * for FX spread and fees); same currency allows 1% for fees.
     */
    fun matchTransfer(t: Txn) {
        if (t.transferGroup != null || t.cardId == null) return
        if (t.category !in matchableCategories) return
        if (t.amount < BigDecimal.ONE) return

        val best = repo.txnsBetween(t.timestamp - transferWindowMs, t.timestamp + transferWindowMs)
            .asSequence()
            .filter { it.id != t.id && it.transferGroup == null && it.cardId != null && it.cardId != t.cardId }
            .filter { it.direction != t.direction && it.category in matchableCategories }
            .mapNotNull { other ->
                val diff = relativeDiff(t, other) ?: return@mapNotNull null
                val tolerance = if (other.currency == t.currency) 0.01 else 0.03
                if (diff <= tolerance) other to (diff + Math.abs(other.timestamp - t.timestamp) / 1e10) else null
            }
            .minByOrNull { it.second }
            ?.first ?: return

        repo.linkTransfer(t, best, UUID.randomUUID().toString())
    }

    private fun relativeDiff(a: Txn, b: Txn): Double? {
        val bInA = fx.convert(b.amount, b.currency, a.currency) ?: return null
        val max = a.amount.max(bInA)
        if (max.signum() == 0) return null
        return a.amount.subtract(bInA).abs().divide(max, MathContext.DECIMAL64).toDouble()
    }

    // ---------- Installed apps ----------

    fun appLabel(pkg: String): String = try {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        pkg
    }

    @Suppress("DEPRECATION")
    fun installedApps(): List<InstalledApp> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(intent, 0)
            .map { InstalledApp(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
            .filter { it.packageName != context.packageName }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    /** Links each card that has no app yet to the installed app whose name best matches its keywords. */
    fun autoLinkApps(): Int {
        val apps = installedApps()
        var linked = 0
        for (c in moneyCards()) {
            if (c.packageName.isNotBlank() || c.keywords.isBlank()) continue
            val alts = c.keywords.split("|").map { it.trim() }.filter { it.isNotEmpty() }
            val match = alts.firstNotNullOfOrNull { alt -> apps.firstOrNull { it.label.equals(alt, ignoreCase = true) } }
                ?: alts.firstNotNullOfOrNull { alt -> apps.firstOrNull { it.label.startsWith(alt, ignoreCase = true) } }
                ?: alts.firstNotNullOfOrNull { alt -> apps.firstOrNull { it.label.contains(alt, ignoreCase = true) } }
            if (match != null) {
                repo.saveCard(c.copy(packageName = match.packageName)); linked++
            }
        }
        return linked
    }

    companion object {
        /** "Bank of America|BofA" style keyword lists. ASCII words match on word boundaries, CJK by substring. */
        fun keywordMatches(keywords: String, text: String): Boolean {
            if (keywords.isBlank() || text.isBlank()) return false
            return keywords.split("|").map { it.trim() }.filter { it.isNotEmpty() }.any { alt ->
                if (alt.all { it.code < 128 }) {
                    Regex("""(?<![A-Za-z0-9])${Regex.escape(alt)}(?![A-Za-z0-9])""", RegexOption.IGNORE_CASE).containsMatchIn(text)
                } else {
                    text.contains(alt)
                }
            }
        }
    }
}
