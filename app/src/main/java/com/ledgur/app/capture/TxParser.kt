package com.ledgur.app.capture

import com.ledgur.app.data.Direction
import java.math.BigDecimal

data class ParseResult(
    val amount: BigDecimal,
    val currency: String,
    /** True when the message only said "$" and we had to guess which dollar. */
    val currencyGuessed: Boolean,
    val direction: Direction,
    val merchant: String,
    val last4: String?,
    /** Moving money between your own balances (e.g. a Wise currency conversion). */
    val isConversion: Boolean,
    /** Words that suggest a transfer / top-up, used to help transfer matching. */
    val transferHint: Boolean,
    /** Balance stated in the same alert ("Your GBP balance is 412.30 GBP", "余额1,234.56元"), if any. */
    val balance: BigDecimal? = null,
    val balanceCurrency: String? = null,
)

/** A balance figure found in an alert. */
data class BalanceInfo(val amount: BigDecimal, val currency: String)

/**
 * Heuristic parser for bank notifications and SMS, in English and Chinese.
 * It does not know any one bank's exact wording - it looks for an amount with a currency,
 * words that say which way the money moved, and "at X" / "to X" / "在X消费" style merchant phrases.
 * Messages it can't read land in the Inbox tab so the rules can be improved from real examples.
 */
object TxParser {

    private const val NUM = """(\d{1,3}(?:[,，]\d{3})+(?:\.\d+)?|\d+(?:\.\d+)?)"""

    // Longer tokens first so "US$" wins over "$" and "USDT" over "USD".
    private const val PREFIX =
        """(?<![A-Za-z])(US\$|HK\$|NT\$|C\$|A\$|S\$|USDT|USDC|USD|GBP|HKD|EUR|CNY|RMB|XPL|BTC|ETH|人民币|港币|港元|美元|英镑|欧元|\$|£|€|¥|￥)"""
    private const val SUFFIX =
        """(USDT|USDC|USD|GBP|HKD|EUR|CNY|RMB|XPL|BTC|ETH|港元|港币|美元|英镑|欧元|人民币|元)(?![A-Za-z])"""

    private val prefixRe = Regex("""$PREFIX\s?$NUM""")
    private val suffixRe = Regex("""$NUM\s?$SUFFIX""")

    /** Amount right after these words is your balance, not the transaction. */
    private val balanceBefore = Regex(
        """((?<![a-z])balance|(?<![a-z])bal\.?|余额|餘額|结余|結餘)[^0-9]{0,14}$""",
        RegexOption.IGNORE_CASE
    )
    /** Amount right after these words is a limit / available credit - ignore it. */
    private val skipBefore = Regex(
        """(available|avail|limit|credit line|额度|額度|可用)[^0-9]{0,14}$""",
        RegexOption.IGNORE_CASE
    )

    /** One-time codes often mention an amount too ("your code for a $50 purchase") - never book those. */
    private val noiseRe = Regex(
        """\b(otp|one[- ]time (pass)?code|one[- ]time password|verification code|passcode|security code)\b|验证码|驗證碼|动态码|動態碼|校验码""",
        RegexOption.IGNORE_CASE
    )

    private val inRe = Regex(
        """\b(received|refund(ed)?|credited|deposit(ed)?|incoming|cash ?back|interest paid|money in|has arrived|arrived|added to your|paid in|reversal|reversed)\b|收到|存入|转入|轉入|入账|入賬|退款|收入|汇入|匯入|到账|到賬""",
        RegexOption.IGNORE_CASE
    )
    private val outRe = Regex(
        """\b(spent|spend|purchases?|purchased|paid|payment (to|of|at)|charged?|debited|debit|withdrawn|withdrawal|withdrew|sent|transaction at|card payment|authori[sz]ed|approved|declined)\b|消费|消費|支出|支付|扣款|转出|轉出|取现|提款|付款|交易|簽賬|簽帳""",
        RegexOption.IGNORE_CASE
    )
    private val declinedRe = Regex("""\b(declined|was not approved|unsuccessful)\b|失败|失敗|拒绝|拒絕""", RegexOption.IGNORE_CASE)

    private val conversionRe = Regex("""\b(convert(ed)?|exchanged?)\b|兑换|兌換|换汇""", RegexOption.IGNORE_CASE)
    private val transferHintRe = Regex(
        """\b(transfer(red)?|top[- ]?up|topped up|moved|between your|to your own|from your .{1,25} account|added money|add money)\b|转账|轉賬|轉帳|本人|自己""",
        RegexOption.IGNORE_CASE
    )

    private const val STOP = """(?=\s+(?:on|for|using|with|via|from|ending|card|was|is|has|in)\b|[.,;!\n(]|$)"""
    private val atRe = Regex("""\bat\s+([^\n,.;!]{2,40}?)$STOP""", RegexOption.IGNORE_CASE)
    private val toRe = Regex("""\bto\s+([^\n,.;!]{2,40}?)$STOP""", RegexOption.IGNORE_CASE)
    private val fromRe = Regex("""\bfrom\s+([^\n,.;!]{2,40}?)$STOP""", RegexOption.IGNORE_CASE)
    private val zhMerchantRes = listOf(
        Regex("""(?:商户|商戶)[:：]?\s*([^，,。\s]{1,30})"""),
        Regex("""在\s*([^，,。\s]{1,30}?)\s*(?:消费|消費|支付|交易|刷卡|簽賬|簽帳)"""),
        Regex("""向\s*([^，,。\s]{1,30}?)\s*(?:付款|支付|转账)"""),
        Regex("""(?:于|於)\s*([^，,。\s\d]{2,30}?)\s*(?:消费|消費|支付|簽賬)"""),
    )

    private val last4Re = Regex(
        """(?:ending(?:\s+in)?|ends?\s+in|card\s*[*xX•]+|尾号|尾號|末四位|[*xX•]{2,})\s*(\d{4})\b""",
        RegexOption.IGNORE_CASE
    )

    fun isNoise(text: String): Boolean = noiseRe.containsMatchIn(text)

    fun parse(text: String, defaultCurrency: String): ParseResult? {
        if (text.isBlank()) return null
        if (isNoise(text)) return null
        if (declinedRe.containsMatchIn(text)) return null

        val scan = scanMoney(text, defaultCurrency)
        val money = scan.first ?: return null
        val bal = scan.second

        val inIdx = inRe.find(text)?.range?.first ?: Int.MAX_VALUE
        val outIdx = outRe.find(text)?.range?.first ?: Int.MAX_VALUE
        val direction = if (inIdx < outIdx) Direction.IN else Direction.OUT

        val merchant = findMerchant(text, direction)
        val last4 = last4Re.find(text)?.groupValues?.get(1)

        return ParseResult(
            amount = money.first,
            currency = money.second,
            currencyGuessed = money.third,
            direction = direction,
            merchant = merchant,
            last4 = last4,
            isConversion = conversionRe.containsMatchIn(text),
            transferHint = transferHintRe.containsMatchIn(text),
            balance = bal?.amount,
            balanceCurrency = bal?.currency,
        )
    }

    /** For alerts that only report a balance ("Your available balance is $2,340.11"). */
    fun parseBalanceOnly(text: String, defaultCurrency: String): BalanceInfo? {
        if (text.isBlank() || isNoise(text)) return null
        val scan = scanMoney(text, defaultCurrency)
        return if (scan.first == null) scan.second else null
    }

    /**
     * Returns the transaction amount (amount, currency, guessed) - the first figure that isn't a balance or a limit -
     * and the first balance figure, if the alert states one.
     */
    private fun scanMoney(text: String, defaultCurrency: String): Pair<Triple<BigDecimal, String, Boolean>?, BalanceInfo?> {
        val hits = ArrayList<Hit>()
        prefixRe.findAll(text).forEach { m -> hits.add(Hit(m.range.first, m.groupValues[1], m.groupValues[2])) }
        suffixRe.findAll(text).forEach { m -> hits.add(Hit(m.range.first, m.groupValues[2], m.groupValues[1])) }
        hits.sortBy { it.start }

        var tx: Triple<BigDecimal, String, Boolean>? = null
        var balance: BalanceInfo? = null
        for (h in hits) {
            val amount = h.num.replace(",", "").replace("，", "").toBigDecimalOrNull() ?: continue
            val (cur, guessed) = currencyFor(h.token, defaultCurrency)
            val before = text.substring(maxOf(0, h.start - 24), h.start)
            when {
                balanceBefore.containsMatchIn(before) -> if (balance == null) balance = BalanceInfo(amount, cur)
                skipBefore.containsMatchIn(before) -> Unit
                tx == null && amount.signum() > 0 -> tx = Triple(amount, cur, guessed)
            }
        }
        return tx to balance
    }

    private val dollarFamily = setOf("USD", "HKD", "CAD", "AUD", "SGD", "TWD", "USDT", "USDC")

    private fun currencyFor(token: String, default: String): Pair<String, Boolean> = when (token) {
        "US$", "USD", "美元" -> "USD" to false
        "HK$", "HKD", "港币", "港元" -> "HKD" to false
        "NT$" -> "TWD" to false
        "C$" -> "CAD" to false
        "A$" -> "AUD" to false
        "S$" -> "SGD" to false
        "£", "GBP", "英镑" -> "GBP" to false
        "€", "EUR", "欧元" -> "EUR" to false
        "¥", "￥", "RMB", "CNY", "人民币" -> "CNY" to false
        "元" -> (if (default == "HKD") "HKD" else "CNY") to false
        "USDT", "USDC", "XPL", "BTC", "ETH" -> token to false
        "$" -> (if (default in dollarFamily) default else "USD") to true
        else -> default to true
    }

    private fun findMerchant(text: String, direction: Direction): String {
        for (re in zhMerchantRes) {
            re.find(text)?.let { m -> clean(m.groupValues[1])?.let { return it } }
        }
        val primary = if (direction == Direction.IN) listOf(fromRe, atRe) else listOf(atRe, toRe)
        for (re in primary) {
            for (m in re.findAll(text)) {
                clean(m.groupValues[1])?.let { return it }
            }
        }
        return ""
    }

    private val rejectWords = setOf("you", "your", "the", "a", "card", "account", "balance", "wallet", "us", "me")

    private fun clean(raw: String): String? {
        var s = raw.trim().trim('*', '#', '-', ':', '：', '"', '\'')
        s = s.replace(Regex("""\s{2,}"""), " ")
        if (s.length < 2) return null
        if (s.first().isDigit()) return null // "at 3:45pm", "to 1234"
        val lower = s.lowercase()
        if (lower in rejectWords) return null
        if (lower.startsWith("your ") || lower.startsWith("you ")) return null
        return s.take(40)
    }
}

private class Hit(val start: Int, val token: String, val num: String)
