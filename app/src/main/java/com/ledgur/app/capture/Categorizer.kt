package com.ledgur.app.capture

import com.ledgur.app.data.Categories
import com.ledgur.app.data.Direction

/**
 * Picks a category for a transaction.
 * 1. Your own rules win: whenever you change a transaction's category, LedgUR remembers it for that merchant.
 * 2. Otherwise a built-in keyword list (English + Chinese merchants).
 */
object Categorizer {

    private val builtIn: List<Pair<String, List<String>>> = listOf(
        "Coffee" to listOf("starbucks", "costa", "pret", "dunkin", "blue bottle", "peet", "luckin", "瑞幸", "星巴克", "coffee", "cafe", "café"),
        "Dining" to listOf("mcdonald", "burger", "kfc", "chipotle", "subway", "nando", "wagamama", "pizza", "sushi", "restaurant",
            "uber eats", "ubereats", "deliveroo", "doordash", "grubhub", "just eat", "foodpanda", "美团", "饿了么", "麦当劳", "肯德基", "餐厅", "饭店"),
        "Groceries" to listOf("tesco", "sainsbury", "asda", "aldi", "lidl", "waitrose", "morrisons", "co-op", "whole foods", "trader joe",
            "safeway", "kroger", "costco", "walmart", "wellcome", "parknshop", "盒马", "超市", "7-eleven", "7-11", "h mart", "wegmans"),
        "Transport" to listOf("uber", "lyft", "tfl", "mta", "metro", "octopus", "mtr", "trainline", "amtrak", "national rail", "bolt",
            "滴滴", "地铁", "公交", "parking", "ez pass", "e-zpass"),
        "Fuel" to listOf("shell", "bp ", "exxon", "chevron", "esso", "texaco", "sunoco", "mobil", "加油", "中石化", "中石油"),
        "Shopping" to listOf("amazon", "target", "ebay", "etsy", "ikea", "apple store", "best buy", "argos", "boots", "uniqlo", "zara",
            "taobao", "淘宝", "京东", "jd.com", "天猫", "拼多多", "shein", "temu", "aliexpress"),
        "Subscriptions" to listOf("netflix", "spotify", "youtube", "icloud", "apple.com/bill", "disney", "hulu", "hbo", "prime video",
            "chatgpt", "openai", "anthropic", "claude", "github", "google one", "google storage", "patreon", "adobe", "microsoft 365"),
        "Bills & Utilities" to listOf("verizon", "at&t", "t-mobile", "comcast", "xfinity", "con ed", "coned", "national grid", "spectrum",
            "british gas", "octopus energy", "thames water", "ee ", "vodafone", "o2", "three", "电费", "水费", "话费", "中国移动", "中国联通"),
        "Rent & Housing" to listOf("landlord", "mortgage", "airbnb monthly", "房租", "物业"),
        "Travel" to listOf("airbnb", "booking.com", "expedia", "hotel", "marriott", "hilton", "hyatt", "airline", "airways", "united",
            "delta", "american air", "jetblue", "ryanair", "easyjet", "cathay", "携程", "trip.com", "航空", "酒店"),
        "Entertainment" to listOf("cinema", "amc", "odeon", "steam", "playstation", "xbox", "nintendo", "ticketmaster", "eventbrite", "电影"),
        "Health" to listOf("pharmacy", "cvs", "walgreens", "duane reade", "superdrug", "clinic", "dental", "hospital", "药房", "医院"),
        "Education" to listOf("university", "college", "tuition", "bookstore", "coursera", "udemy", "学费"),
        "Fees & Interest" to listOf("service fee", "monthly fee", "foreign transaction fee", "interest charge", "late charge", "atm fee", "手续费", "利息"),
        "Cash" to listOf("atm", "cash withdrawal", "取现"),
    )

    /**
     * ASCII keywords must start at a word boundary, so "tfl" doesn't match "neTFLix".
     * Chinese keywords match anywhere (no spaces between words in Chinese).
     */
    private val compiled: List<Pair<String, List<Regex>>> = builtIn.map { (category, words) ->
        category to words.map { w ->
            if (w.all { it.code < 128 }) Regex("""(?<![a-z0-9])""" + Regex.escape(w)) else Regex(Regex.escape(w))
        }
    }

    /** Normalised merchant name used as the key for your learned rules. */
    fun merchantKey(merchant: String): String =
        merchant.lowercase()
            .replace(Regex("""[0-9#*]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .split(" ")
            .take(3)
            .joinToString(" ")

    fun categorize(
        merchant: String,
        fullText: String,
        direction: Direction,
        rules: Map<String, String>,
        isConversion: Boolean = false,
    ): String {
        if (isConversion) return Categories.TRANSFER
        val key = merchantKey(merchant)
        if (key.isNotEmpty()) rules[key]?.let { return it }

        val haystack = merchant.lowercase() + " "
        for ((category, matchers) in compiled) {
            if (matchers.any { it.containsMatchIn(haystack) }) return category
        }
        if (direction == Direction.IN) {
            val t = fullText.lowercase()
            if (listOf("salary", "payroll", "direct deposit", "工资", "薪").any { t.contains(it) }) return Categories.INCOME
        }
        return Categories.UNCATEGORIZED
    }
}
