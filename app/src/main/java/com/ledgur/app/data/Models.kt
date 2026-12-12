package com.ledgur.app.data

import java.math.BigDecimal

enum class Direction { OUT, IN;
    companion object {
        fun from(s: String?): Direction = if (s == "IN") IN else OUT
    }
}

enum class TxSource { NOTIFICATION, SMS, MANUAL;
    companion object {
        fun from(s: String?): TxSource = entries.firstOrNull { it.name == s } ?: MANUAL
    }
}

/** BALANCE = the alert only reported a balance, which was applied to the card. */
enum class RawStatus { PARSED, UNPARSED, IGNORED, DUPLICATE, BALANCE;
    companion object {
        fun from(s: String?): RawStatus = entries.firstOrNull { it.name == s } ?: UNPARSED
    }
}

/** What kind of card this is. Cards are the only thing you manage in LedgUR - there are no separate "accounts". */
enum class CardKind {
    DEBIT,     // bank / debit card: balance = money you have
    CREDIT,    // credit card: balance = amount you owe
    PREPAID,   // prepaid, e-money, crypto card, campus card with money on it
    CASH,      // your wallet of physical cash
    LOYALTY,   // loyalty / membership: barcode only
    ID;        // ID card: barcode only

    /** Cards that hold money and take part in automatic capture. */
    val holdsMoney: Boolean get() = this == DEBIT || this == CREDIT || this == PREPAID || this == CASH
    /** Cards that can show a barcode. */
    val hasBarcode: Boolean get() = this == PREPAID || this == LOYALTY || this == ID

    companion object {
        fun from(s: String?): CardKind = when (s) {
            "PAYMENT" -> DEBIT // v0.1 name
            else -> entries.firstOrNull { it.name == s } ?: DEBIT
        }
    }
}

data class WalletCard(
    val id: Long = 0,
    val kind: CardKind = CardKind.DEBIT,
    val nickname: String,
    val issuer: String = "",
    val network: String = "",
    /** Only ever the last 4 digits. LedgUR never stores full card numbers or CVVs. */
    val last4: String = "",
    val expiry: String = "",
    val color: Long = 0xFF0F3D3E,
    /** Main currency of the card; used when an alert only says "$". */
    val currency: String = "USD",
    /** Android package of the bank app whose notifications belong to this card. */
    val packageName: String = "",
    /** Keywords used to auto-link the app and to recognise bank SMS. Alternatives separated by | */
    val keywords: String = "",
    val creditLimit: String = "",
    val dueDay: Int? = null,
    val rewards: String = "",
    /** For loyalty / ID / campus cards: the value encoded in the barcode. */
    val barcode: String = "",
    /** CODE_128, QR_CODE, EAN_13, PDF_417 ... (ZXing BarcodeFormat names) */
    val barcodeFormat: String = "CODE_128",
    val notes: String = "",
    val sort: Int = 0,
)

enum class BalanceSource { MANUAL, ALERT, CALCULATED;
    companion object {
        fun from(s: String?): BalanceSource = entries.firstOrNull { it.name == s } ?: MANUAL
    }
}

/**
 * One balance of one card in one currency. A Wise card can have several (USD, GBP, HKD ...).
 * Balances are never converted or added across currencies.
 * For credit cards the amount is what you owe.
 */
data class Balance(
    val cardId: Long,
    val currency: String,
    val amount: BigDecimal,
    val updatedAt: Long,
    val source: BalanceSource,
)

data class Txn(
    val id: Long = 0,
    val timestamp: Long,
    /** Always positive. Direction says whether money left or arrived. */
    val amount: BigDecimal,
    val currency: String,
    val direction: Direction = Direction.OUT,
    val merchant: String = "",
    val category: String = Categories.UNCATEGORIZED,
    val cardId: Long? = null,
    val source: TxSource = TxSource.MANUAL,
    val rawId: Long? = null,
    /** Shared by both legs of a transfer between your own cards. */
    val transferGroup: String? = null,
    val note: String = "",
    /** True if this transaction has been added to / subtracted from its card's balance. */
    val balanceApplied: Boolean = false,
) {
    val isTransfer: Boolean get() = category == Categories.TRANSFER
}

data class RawMessage(
    val id: Long = 0,
    val timestamp: Long,
    /** Package name for notifications, "sms" for text messages. */
    val source: String,
    /** App label or SMS sender. */
    val sender: String,
    val title: String,
    val body: String,
    val status: RawStatus,
    val txnId: Long? = null,
)

object Categories {
    const val UNCATEGORIZED = "Uncategorized"
    const val TRANSFER = "Transfer"
    const val INCOME = "Income"

    /** Stored keys (English). The UI shows them translated. */
    val all = listOf(
        "Groceries", "Dining", "Coffee", "Transport", "Fuel", "Shopping", "Subscriptions",
        "Bills & Utilities", "Rent & Housing", "Travel", "Entertainment", "Health", "Education",
        "Fees & Interest", "Gifts", "Cash", INCOME, TRANSFER, UNCATEGORIZED,
    )
}

object Currencies {
    val common = listOf("USD", "GBP", "HKD", "CNY", "EUR", "USDT", "USDC", "XPL", "BTC", "ETH")
    val crypto = setOf("USDT", "USDC", "XPL", "BTC", "ETH")

    fun symbol(code: String): String = when (code) {
        "USD" -> "$"
        "GBP" -> "£"
        "HKD" -> "HK$"
        "CNY" -> "¥"
        "EUR" -> "€"
        else -> ""
    }

    fun decimals(code: String): Int = when (code) {
        "BTC", "ETH" -> 6
        "XPL" -> 4
        else -> 2
    }
}

/** Pure balance arithmetic, kept separate so it can be unit-tested. */
object BalanceMath {
    /**
     * How much a transaction changes its card's balance.
     * Debit / prepaid / cash: money out lowers the balance. Credit: spending raises what you owe.
     */
    fun delta(kind: CardKind, direction: Direction, amount: BigDecimal): BigDecimal {
        val out = direction == Direction.OUT
        return if (kind == CardKind.CREDIT) {
            if (out) amount else amount.negate()
        } else {
            if (out) amount.negate() else amount
        }
    }

    /** Totals per currency, never converted. Credit cards are reported separately as debt. */
    fun totalsByCurrency(cards: List<WalletCard>, balances: List<Balance>): Pair<Map<String, BigDecimal>, Map<String, BigDecimal>> {
        val kindById = cards.associate { it.id to it.kind }
        val assets = LinkedHashMap<String, BigDecimal>()
        val owed = LinkedHashMap<String, BigDecimal>()
        for (b in balances.sortedBy { Currencies.common.indexOf(it.currency).let { i -> if (i < 0) 99 else i } }) {
            val kind = kindById[b.cardId] ?: continue
            if (!kind.holdsMoney) continue
            val target = if (kind == CardKind.CREDIT) owed else assets
            target[b.currency] = (target[b.currency] ?: BigDecimal.ZERO).add(b.amount)
        }
        return assets to owed
    }
}
