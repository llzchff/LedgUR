package com.ledgur.app.ui

import com.ledgur.app.data.BalanceSource
import com.ledgur.app.data.Currencies
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Formatting that follows the language chosen in LedgUR (not just the phone's language). */
object Fmt {
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val s: Strings get() = I18n.current

    fun money(amount: BigDecimal, currency: String): String {
        val decimals = Currencies.decimals(currency)
        val pattern = if (decimals == 0) "#,##0" else "#,##0." + "0".repeat(2) + "#".repeat((decimals - 2).coerceAtLeast(0))
        val df = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
        val num = df.format(amount.abs().setScale(decimals, RoundingMode.HALF_UP))
        val sign = if (amount.signum() < 0) "−" else ""
        val sym = Currencies.symbol(currency)
        return if (sym.isNotEmpty()) "$sign$sym$num" else "$sign$num $currency"
    }

    fun signedMoney(amount: BigDecimal, currency: String, isIncome: Boolean): String =
        (if (isIncome) "+" else "−") + money(amount.abs(), currency)

    fun localDate(ts: Long): LocalDate = Instant.ofEpochMilli(ts).atZone(zone).toLocalDate()

    private fun fmt(pattern: String): DateTimeFormatter = DateTimeFormatter.ofPattern(pattern, s.locale)

    fun dayHeader(d: LocalDate): String {
        val today = LocalDate.now(zone)
        return when (d) {
            today -> s.today
            today.minusDays(1) -> s.yesterday
            else -> d.format(fmt(s.dayPattern))
        }
    }

    fun time(ts: Long): String = Instant.ofEpochMilli(ts).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
    fun dateTime(ts: Long): String = Instant.ofEpochMilli(ts).atZone(zone).format(fmt(s.dateTimePattern))
    fun month(m: YearMonth): String = m.format(fmt(s.monthPattern))

    fun monthRange(m: YearMonth): Pair<Long, Long> {
        val start = m.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = m.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        return start to end
    }

    fun ago(ts: Long): String {
        if (ts <= 0L) return s.never
        val mins = (System.currentTimeMillis() - ts) / 60_000
        return when {
            mins < 1 -> s.justNow
            mins < 60 -> s.minutesAgo(mins)
            mins < 60 * 24 -> s.hoursAgo(mins / 60)
            else -> s.daysAgo(mins / (60 * 24))
        }
    }

    fun balanceSource(src: BalanceSource): String = when (src) {
        BalanceSource.ALERT -> s.fromAlert
        BalanceSource.CALCULATED -> s.calculated
        BalanceSource.MANUAL -> s.enteredByYou
    }
}
