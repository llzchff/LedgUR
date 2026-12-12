package com.ledgur.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.math.BigDecimal

/**
 * Single source of truth. All methods are blocking - call them from Dispatchers.IO.
 * The StateFlows are refreshed after every write so the UI updates by itself.
 */
class Repository(context: Context) {

    private val helper = LedgurDb(context.applicationContext)
    private val db get() = helper.writableDatabase

    private val _cards = MutableStateFlow<List<WalletCard>>(emptyList())
    val cards: StateFlow<List<WalletCard>> = _cards.asStateFlow()

    private val _balances = MutableStateFlow<List<Balance>>(emptyList())
    val balances: StateFlow<List<Balance>> = _balances.asStateFlow()

    private val _txns = MutableStateFlow<List<Txn>>(emptyList())
    val txns: StateFlow<List<Txn>> = _txns.asStateFlow()

    private val _raw = MutableStateFlow<List<RawMessage>>(emptyList())
    val raw: StateFlow<List<RawMessage>> = _raw.asStateFlow()

    private val _rules = MutableStateFlow<Map<String, String>>(emptyMap())
    val rules: StateFlow<Map<String, String>> = _rules.asStateFlow()

    @Synchronized
    fun refreshAll() {
        refreshCards(); refreshBalances(); refreshTxns(); refreshRaw(); refreshRules()
    }

    private fun refreshCards() {
        db.rawQuery("SELECT * FROM cards ORDER BY sort, id", null).use { c ->
            val list = ArrayList<WalletCard>()
            while (c.moveToNext()) list.add(c.toCard())
            _cards.value = list
        }
    }

    private fun refreshBalances() {
        db.rawQuery("SELECT * FROM balances ORDER BY card_id, currency", null).use { c ->
            val list = ArrayList<Balance>()
            while (c.moveToNext()) list.add(c.toBalance())
            _balances.value = list
        }
    }

    private fun refreshTxns() {
        db.rawQuery("SELECT * FROM txns ORDER BY ts DESC, id DESC", null).use { c ->
            val list = ArrayList<Txn>()
            while (c.moveToNext()) list.add(c.toTxn())
            _txns.value = list
        }
    }

    private fun refreshRaw() {
        db.rawQuery("SELECT * FROM raw_msgs ORDER BY ts DESC, id DESC LIMIT 500", null).use { c ->
            val list = ArrayList<RawMessage>()
            while (c.moveToNext()) list.add(c.toRaw())
            _raw.value = list
        }
    }

    private fun refreshRules() {
        db.rawQuery("SELECT * FROM rules", null).use { c ->
            val map = HashMap<String, String>()
            while (c.moveToNext()) map[c.getString(0)] = c.getString(1)
            _rules.value = map
        }
    }

    // ---------- Cards ----------

    fun getCard(id: Long): WalletCard? =
        db.rawQuery("SELECT * FROM cards WHERE id = ?", arrayOf(id.toString())).use { c ->
            if (c.moveToFirst()) c.toCard() else null
        }

    @Synchronized
    fun saveCard(card: WalletCard): Long {
        val id = if (card.id == 0L) {
            val sort = if (card.sort == 0) (_cards.value.maxOfOrNull { it.sort } ?: 0) + 1 else card.sort
            db.insert("cards", null, card.copy(sort = sort).toValues())
        } else {
            db.update("cards", card.toValues(), "id=?", arrayOf(card.id.toString())); card.id
        }
        refreshCards()
        return id
    }

    @Synchronized
    fun deleteCard(id: Long) {
        db.execSQL("UPDATE txns SET card_id = NULL, balance_applied = 0 WHERE card_id = ?", arrayOf<Any>(id))
        db.delete("balances", "card_id=?", arrayOf(id.toString()))
        db.delete("cards", "id=?", arrayOf(id.toString()))
        refreshCards(); refreshBalances(); refreshTxns()
    }

    // ---------- Balances ----------

    fun getBalance(cardId: Long, currency: String): Balance? =
        db.rawQuery(
            "SELECT * FROM balances WHERE card_id = ? AND currency = ?",
            arrayOf(cardId.toString(), currency)
        ).use { c -> if (c.moveToFirst()) c.toBalance() else null }

    @Synchronized
    fun setBalance(cardId: Long, currency: String, amount: BigDecimal, source: BalanceSource) {
        db.execSQL(
            "INSERT OR REPLACE INTO balances(card_id, currency, amount, updated_at, source) VALUES(?, ?, ?, ?, ?)",
            arrayOf<Any>(cardId, currency, amount.toPlainString(), System.currentTimeMillis(), source.name)
        )
        refreshBalances()
    }

    @Synchronized
    fun deleteBalance(cardId: Long, currency: String) {
        db.delete("balances", "card_id=? AND currency=?", arrayOf(cardId.toString(), currency))
        refreshBalances()
    }

    /** Adds the transaction's effect to its card's balance - only if that balance is known. Returns the txn marked accordingly. */
    private fun applyToBalance(t: Txn): Txn {
        val cardId = t.cardId ?: return t.copy(balanceApplied = false)
        val card = getCard(cardId) ?: return t.copy(balanceApplied = false)
        if (!card.kind.holdsMoney) return t.copy(balanceApplied = false)
        val bal = getBalance(cardId, t.currency) ?: return t.copy(balanceApplied = false)
        val newAmount = bal.amount.add(BalanceMath.delta(card.kind, t.direction, t.amount))
        setBalance(cardId, t.currency, newAmount, BalanceSource.CALCULATED)
        return t.copy(balanceApplied = true)
    }

    private fun revertFromBalance(t: Txn) {
        if (!t.balanceApplied) return
        val cardId = t.cardId ?: return
        val card = getCard(cardId) ?: return
        val bal = getBalance(cardId, t.currency) ?: return
        val newAmount = bal.amount.subtract(BalanceMath.delta(card.kind, t.direction, t.amount))
        setBalance(cardId, t.currency, newAmount, BalanceSource.CALCULATED)
    }

    // ---------- Transactions ----------

    /**
     * Stores a new transaction and keeps the card balance in step.
     * If the bank's alert stated the balance, that figure wins (it already includes this transaction).
     */
    @Synchronized
    fun addTxn(t: Txn, alertBalance: BigDecimal? = null, alertBalanceCurrency: String? = null): Long {
        val cardId = t.cardId
        val card = cardId?.let { getCard(it) }
        val toSave = if (alertBalance != null && card != null && card.kind != CardKind.CREDIT && card.kind.holdsMoney) {
            setBalance(card.id, alertBalanceCurrency ?: t.currency, alertBalance, BalanceSource.ALERT)
            t.copy(balanceApplied = false)
        } else {
            applyToBalance(t)
        }
        val id = db.insert("txns", null, toSave.copy(id = 0).toValues())
        refreshTxns()
        return id
    }

    /** Updates a transaction, moving its effect on balances if the amount, card or direction changed. */
    @Synchronized
    fun updateTxn(t: Txn) {
        val old = getTxn(t.id) ?: return
        val balanceRelevantChange = old.amount.compareTo(t.amount) != 0 || old.currency != t.currency ||
            old.direction != t.direction || old.cardId != t.cardId
        val toSave = if (balanceRelevantChange) {
            revertFromBalance(old)
            applyToBalance(t)
        } else {
            t.copy(balanceApplied = old.balanceApplied)
        }
        db.update("txns", toSave.toValues(), "id=?", arrayOf(t.id.toString()))
        refreshTxns()
    }

    @Synchronized
    fun deleteTxn(id: Long) {
        val old = getTxn(id) ?: return
        revertFromBalance(old)
        db.delete("txns", "id=?", arrayOf(id.toString()))
        val group = old.transferGroup
        if (group != null) {
            db.execSQL(
                "UPDATE txns SET transfer_group = NULL, category = ? WHERE transfer_group = ?",
                arrayOf<Any>(Categories.UNCATEGORIZED, group)
            )
        }
        db.execSQL("UPDATE raw_msgs SET txn_id = NULL, status = ? WHERE txn_id = ?", arrayOf<Any>(RawStatus.UNPARSED.name, id))
        refreshTxns(); refreshRaw()
    }

    fun getTxn(id: Long): Txn? =
        db.rawQuery("SELECT * FROM txns WHERE id = ?", arrayOf(id.toString())).use { c ->
            if (c.moveToFirst()) c.toTxn() else null
        }

    fun txnsBetween(fromTs: Long, toTs: Long): List<Txn> =
        db.rawQuery(
            "SELECT * FROM txns WHERE ts BETWEEN ? AND ? ORDER BY ts DESC",
            arrayOf(fromTs.toString(), toTs.toString())
        ).use { c ->
            val list = ArrayList<Txn>()
            while (c.moveToNext()) list.add(c.toTxn())
            list
        }

    /** Same amount, currency and direction within the window: almost certainly the same purchase seen twice. */
    fun findDuplicate(amount: BigDecimal, currency: String, direction: Direction, ts: Long, windowMs: Long): Txn? =
        txnsBetween(ts - windowMs, ts + windowMs).firstOrNull {
            it.currency == currency && it.direction == direction && it.amount.compareTo(amount) == 0
        }

    @Synchronized
    fun linkTransfer(a: Txn, b: Txn, group: String) {
        db.execSQL(
            "UPDATE txns SET transfer_group = ?, category = ? WHERE id IN (?, ?)",
            arrayOf<Any>(group, Categories.TRANSFER, a.id, b.id)
        )
        refreshTxns()
    }

    @Synchronized
    fun unlinkTransfer(group: String) {
        db.execSQL(
            "UPDATE txns SET transfer_group = NULL, category = ? WHERE transfer_group = ?",
            arrayOf<Any>(Categories.UNCATEGORIZED, group)
        )
        refreshTxns()
    }

    // ---------- Raw inbox ----------

    @Synchronized
    fun insertRaw(r: RawMessage): Long {
        val id = db.insert("raw_msgs", null, r.toValues())
        db.execSQL("DELETE FROM raw_msgs WHERE id NOT IN (SELECT id FROM raw_msgs ORDER BY ts DESC LIMIT 2000)")
        refreshRaw()
        return id
    }

    @Synchronized
    fun setRawStatus(id: Long, status: RawStatus, txnId: Long?) {
        if (txnId == null) {
            db.execSQL("UPDATE raw_msgs SET status = ?, txn_id = NULL WHERE id = ?", arrayOf<Any>(status.name, id))
        } else {
            db.execSQL("UPDATE raw_msgs SET status = ?, txn_id = ? WHERE id = ?", arrayOf<Any>(status.name, txnId, id))
        }
        refreshRaw()
    }

    @Synchronized
    fun deleteRaw(id: Long) {
        db.delete("raw_msgs", "id=?", arrayOf(id.toString()))
        refreshRaw()
    }

    @Synchronized
    fun clearRaw() {
        db.delete("raw_msgs", null, null)
        refreshRaw()
    }

    fun rawSeenRecently(source: String, title: String, body: String, sinceTs: Long): Boolean =
        db.rawQuery(
            "SELECT 1 FROM raw_msgs WHERE source = ? AND title = ? AND body = ? AND ts >= ? LIMIT 1",
            arrayOf(source, title, body, sinceTs.toString())
        ).use { it.moveToFirst() }

    // ---------- Category rules ----------

    @Synchronized
    fun setRule(merchantKey: String, category: String) {
        if (merchantKey.isBlank()) return
        db.execSQL("INSERT OR REPLACE INTO rules(merchant_key, category) VALUES(?, ?)", arrayOf<Any>(merchantKey, category))
        refreshRules()
    }

    // ---------- First run ----------

    @Synchronized
    fun seedIfEmpty() {
        val count = db.rawQuery("SELECT COUNT(*) FROM cards", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
        if (count > 0) return
        Seeds.cards.forEach { db.insert("cards", null, it.toValues()) }
        refreshCards()
    }
}
