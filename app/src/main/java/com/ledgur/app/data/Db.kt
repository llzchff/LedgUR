package com.ledgur.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.math.BigDecimal

/**
 * Plain SQLite storage. No ORM, no annotation processing - fewer moving parts for a personal app.
 * Version history:
 *  1 - v0.1: accounts + cards
 *  2 - v0.2: accounts merged into cards, per-currency balances
 */
class LedgurDb(context: Context) : SQLiteOpenHelper(context, "ledgur.db", null, DB_VERSION) {

    companion object {
        const val DB_VERSION = 2
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE cards(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                kind TEXT NOT NULL,
                nickname TEXT NOT NULL,
                issuer TEXT NOT NULL DEFAULT '',
                network TEXT NOT NULL DEFAULT '',
                last4 TEXT NOT NULL DEFAULT '',
                expiry TEXT NOT NULL DEFAULT '',
                color INTEGER NOT NULL,
                currency TEXT NOT NULL DEFAULT 'USD',
                package_name TEXT NOT NULL DEFAULT '',
                keywords TEXT NOT NULL DEFAULT '',
                credit_limit TEXT NOT NULL DEFAULT '',
                due_day INTEGER,
                rewards TEXT NOT NULL DEFAULT '',
                barcode TEXT NOT NULL DEFAULT '',
                barcode_format TEXT NOT NULL DEFAULT 'CODE_128',
                notes TEXT NOT NULL DEFAULT '',
                sort INTEGER NOT NULL DEFAULT 0
            )"""
        )
        createTxns(db)
        createRaw(db)
        createBalances(db)
        createRules(db)
    }

    private fun createTxns(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE txns(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                ts INTEGER NOT NULL,
                amount TEXT NOT NULL,
                currency TEXT NOT NULL,
                direction TEXT NOT NULL,
                merchant TEXT NOT NULL DEFAULT '',
                category TEXT NOT NULL,
                card_id INTEGER,
                source TEXT NOT NULL,
                raw_id INTEGER,
                transfer_group TEXT,
                note TEXT NOT NULL DEFAULT '',
                balance_applied INTEGER NOT NULL DEFAULT 0
            )"""
        )
        db.execSQL("CREATE INDEX idx_txns_ts ON txns(ts)")
    }

    private fun createRaw(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE raw_msgs(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                ts INTEGER NOT NULL,
                source TEXT NOT NULL,
                sender TEXT NOT NULL,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                status TEXT NOT NULL,
                txn_id INTEGER
            )"""
        )
        db.execSQL("CREATE INDEX idx_raw_ts ON raw_msgs(ts)")
    }

    private fun createBalances(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE balances(
                card_id INTEGER NOT NULL,
                currency TEXT NOT NULL,
                amount TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                source TEXT NOT NULL,
                PRIMARY KEY(card_id, currency)
            )"""
        )
    }

    private fun createRules(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE rules(merchant_key TEXT PRIMARY KEY, category TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) migrate1to2(db)
    }

    /**
     * v0.1 had "accounts" plus "cards". Every account becomes (or is merged into) a card.
     * SQLiteOpenHelper already runs onUpgrade inside a transaction, so a failure rolls everything back.
     */
    private fun migrate1to2(db: SQLiteDatabase) {
        run {
            db.execSQL("ALTER TABLE cards ADD COLUMN currency TEXT NOT NULL DEFAULT 'USD'")
            db.execSQL("ALTER TABLE cards ADD COLUMN package_name TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE cards ADD COLUMN keywords TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE cards ADD COLUMN sort INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE cards SET kind = 'DEBIT' WHERE kind = 'PAYMENT'")

            val olds = ArrayList<OldAccount>()
            db.rawQuery("SELECT * FROM accounts", null).use { c ->
                while (c.moveToNext()) {
                    olds.add(
                        OldAccount(
                            c.lng("id"), c.str("name"), c.str("institution"), c.str("type"), c.str("currency"),
                            c.str("package_name"), c.str("keywords"), c.str("last4"), c.int("sort"),
                        )
                    )
                }
            }
            for (a in olds) {
                val existing = db.rawQuery("SELECT id FROM cards WHERE account_id = ? LIMIT 1", arrayOf(a.id.toString())).use { c ->
                    if (c.moveToFirst()) c.getLong(0) else null
                }
                if (existing != null) {
                    db.execSQL(
                        "UPDATE cards SET currency = ?, package_name = ?, keywords = ?, sort = ? WHERE id = ?",
                        arrayOf<Any>(a.currency, a.pkg, a.keywords, a.sort, existing)
                    )
                } else {
                    val kind = when (a.type) {
                        "CREDIT" -> "CREDIT"
                        "CASH" -> "CASH"
                        "CRYPTO", "CAMPUS" -> "PREPAID"
                        else -> "DEBIT"
                    }
                    val cv = ContentValues().apply {
                        put("kind", kind)
                        put("nickname", a.name)
                        put("issuer", a.institution)
                        put("last4", a.last4)
                        put("color", Seeds.colorFor(a.name))
                        put("currency", a.currency)
                        put("package_name", a.pkg)
                        put("keywords", a.keywords)
                        put("sort", a.sort)
                        put("account_id", a.id)
                    }
                    db.insert("cards", null, cv)
                }
            }

            // Transactions now point at cards.
            db.execSQL("ALTER TABLE txns ADD COLUMN card_id INTEGER")
            db.execSQL("ALTER TABLE txns ADD COLUMN balance_applied INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                "UPDATE txns SET card_id = (SELECT c.id FROM cards c WHERE c.account_id = txns.account_id LIMIT 1) " +
                    "WHERE account_id IS NOT NULL"
            )
            createBalances(db)
            db.execSQL("DROP TABLE accounts")
        }
    }
}

private class OldAccount(
    val id: Long, val name: String, val institution: String, val type: String, val currency: String,
    val pkg: String, val keywords: String, val last4: String, val sort: Int,
)

/** First-run cards and their brand-ish colours. */
object Seeds {
    fun colorFor(name: String): Long {
        val n = name.lowercase()
        return when {
            "hsbc" in n -> 0xFFDB0011
            "bank of america" in n || "bofa" in n -> 0xFF012169
            "wise" in n -> 0xFF9FE870
            "krak" in n -> 0xFF5741D9
            "plasma" in n -> 0xFF1A1A1A
            "yonder" in n -> 0xFFE8A33D
            "cash" in n -> 0xFF2E7D32
            else -> 0xFF0F3D3E
        }
    }

    val cards: List<WalletCard> = listOf(
        WalletCard(kind = CardKind.DEBIT, nickname = "HSBC US", issuer = "HSBC", currency = "USD", keywords = "HSBC US|HSBC USA"),
        WalletCard(kind = CardKind.DEBIT, nickname = "HSBC UK", issuer = "HSBC", currency = "GBP", keywords = "HSBC UK"),
        WalletCard(kind = CardKind.DEBIT, nickname = "HSBC HK", issuer = "HSBC", currency = "HKD", keywords = "HSBC HK|HSBC Hong Kong|滙豐"),
        WalletCard(kind = CardKind.DEBIT, nickname = "HSBC China", issuer = "HSBC", currency = "CNY", keywords = "HSBC China|汇丰"),
        WalletCard(kind = CardKind.DEBIT, nickname = "Bank of America", issuer = "Bank of America", currency = "USD", keywords = "Bank of America|BofA|BankAmerica"),
        WalletCard(kind = CardKind.DEBIT, nickname = "Wise", issuer = "Wise", currency = "USD", keywords = "Wise"),
        WalletCard(kind = CardKind.PREPAID, nickname = "Krak", issuer = "Kraken", currency = "USD", keywords = "Krak"),
        WalletCard(kind = CardKind.PREPAID, nickname = "Plasma One", issuer = "Plasma", currency = "USDT", keywords = "Plasma One|Plasma"),
        WalletCard(kind = CardKind.CREDIT, nickname = "Yonder", issuer = "Yonder", currency = "GBP", keywords = "Yonder"),
        WalletCard(kind = CardKind.PREPAID, nickname = "U-card", currency = "USD"),
        WalletCard(kind = CardKind.CASH, nickname = "Cash", currency = "USD"),
    ).mapIndexed { i, c -> c.copy(sort = i, color = colorFor(c.nickname)) }
}

// ---------- Cursor helpers ----------

internal fun Cursor.str(col: String): String = getString(getColumnIndexOrThrow(col)) ?: ""
internal fun Cursor.lng(col: String): Long = getLong(getColumnIndexOrThrow(col))
internal fun Cursor.int(col: String): Int = getInt(getColumnIndexOrThrow(col))
private fun Cursor.lngOrNull(col: String): Long? {
    val i = getColumnIndexOrThrow(col)
    return if (isNull(i)) null else getLong(i)
}
private fun Cursor.intOrNull(col: String): Int? {
    val i = getColumnIndexOrThrow(col)
    return if (isNull(i)) null else getInt(i)
}
private fun Cursor.strOrNull(col: String): String? {
    val i = getColumnIndexOrThrow(col)
    return if (isNull(i)) null else getString(i)
}

internal fun Cursor.toTxn() = Txn(
    id = lng("id"),
    timestamp = lng("ts"),
    amount = str("amount").toBigDecimalOrNull() ?: BigDecimal.ZERO,
    currency = str("currency"),
    direction = Direction.from(str("direction")),
    merchant = str("merchant"),
    category = str("category"),
    cardId = lngOrNull("card_id"),
    source = TxSource.from(str("source")),
    rawId = lngOrNull("raw_id"),
    transferGroup = strOrNull("transfer_group"),
    note = str("note"),
    balanceApplied = int("balance_applied") != 0,
)

internal fun Cursor.toRaw() = RawMessage(
    id = lng("id"),
    timestamp = lng("ts"),
    source = str("source"),
    sender = str("sender"),
    title = str("title"),
    body = str("body"),
    status = RawStatus.from(str("status")),
    txnId = lngOrNull("txn_id"),
)

internal fun Cursor.toCard() = WalletCard(
    id = lng("id"),
    kind = CardKind.from(str("kind")),
    nickname = str("nickname"),
    issuer = str("issuer"),
    network = str("network"),
    last4 = str("last4"),
    expiry = str("expiry"),
    color = lng("color"),
    currency = str("currency"),
    packageName = str("package_name"),
    keywords = str("keywords"),
    creditLimit = str("credit_limit"),
    dueDay = intOrNull("due_day"),
    rewards = str("rewards"),
    barcode = str("barcode"),
    barcodeFormat = str("barcode_format"),
    notes = str("notes"),
    sort = int("sort"),
)

internal fun Cursor.toBalance() = Balance(
    cardId = lng("card_id"),
    currency = str("currency"),
    amount = str("amount").toBigDecimalOrNull() ?: BigDecimal.ZERO,
    updatedAt = lng("updated_at"),
    source = BalanceSource.from(str("source")),
)

internal fun Txn.toValues() = ContentValues().apply {
    put("ts", timestamp)
    put("amount", amount.toPlainString())
    put("currency", currency)
    put("direction", direction.name)
    put("merchant", merchant)
    put("category", category)
    if (cardId == null) putNull("card_id") else put("card_id", cardId)
    put("source", source.name)
    if (rawId == null) putNull("raw_id") else put("raw_id", rawId)
    if (transferGroup == null) putNull("transfer_group") else put("transfer_group", transferGroup)
    put("note", note)
    put("balance_applied", if (balanceApplied) 1 else 0)
}

internal fun RawMessage.toValues() = ContentValues().apply {
    put("ts", timestamp)
    put("source", source)
    put("sender", sender)
    put("title", title)
    put("body", body)
    put("status", status.name)
    if (txnId == null) putNull("txn_id") else put("txn_id", txnId)
}

internal fun WalletCard.toValues() = ContentValues().apply {
    put("kind", kind.name)
    put("nickname", nickname)
    put("issuer", issuer)
    put("network", network)
    put("last4", last4)
    put("expiry", expiry)
    put("color", color)
    put("currency", currency)
    put("package_name", packageName)
    put("keywords", keywords)
    put("credit_limit", creditLimit)
    if (dueDay == null) putNull("due_day") else put("due_day", dueDay)
    put("rewards", rewards)
    put("barcode", barcode)
    put("barcode_format", barcodeFormat)
    put("notes", notes)
    put("sort", sort)
}
