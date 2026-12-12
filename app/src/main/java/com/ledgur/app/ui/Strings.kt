package com.ledgur.app.ui

import com.ledgur.app.data.CardKind
import com.ledgur.app.data.RawStatus
import java.util.Locale

/**
 * All UI text. English is the base; the Chinese versions override every entry.
 * Switching language just swaps which object is used - no restart needed.
 */
open class Strings {
    open val locale: Locale = Locale.ENGLISH

    // Navigation
    open val tabLedger = "Ledger"
    open val tabWallet = "Wallet"
    open val tabInbox = "Inbox"
    open val tabSettings = "Settings"
    open val back = "Back"

    // Lock
    open val lockedTitle = "LedgUR is locked"
    open val unlock = "Unlock"
    open val unlockPromptTitle = "Unlock LedgUR"
    open val unlockPromptSubtitle = "Your finances stay on this phone"

    // Common
    open val add = "Add"
    open val save = "Save"
    open val cancel = "Cancel"
    open val delete = "Delete"
    open val edit = "Edit"
    open val none = "None"
    open val today = "Today"
    open val yesterday = "Yesterday"

    // Dates
    open val dayPattern = "EEEE, d MMM"
    open val monthPattern = "MMMM yyyy"
    open val dateTimePattern = "d MMM yyyy, HH:mm"
    open val never = "never"
    open val justNow = "just now"
    open fun minutesAgo(n: Long) = "$n min ago"
    open fun hoursAgo(n: Long) = "$n h ago"
    open fun daysAgo(n: Long) = if (n == 1L) "1 day ago" else "$n days ago"

    // Ledger
    open val spent = "Spent"
    open fun income(amount: String) = "Income $amount"
    open fun notConverted(n: Int) = "$n transaction(s) not converted yet - refresh rates in Settings"
    open val previousMonth = "Previous month"
    open val nextMonth = "Next month"
    open val allCards = "All cards"
    open val card = "Card"
    open val noCard = "No card"
    open val ledgerEmptyTitle = "Nothing here yet"
    open val ledgerEmptyBody = "Transactions from your linked bank apps appear automatically. Tap + to add one by hand."
    open val transfer = "Transfer"

    // Transaction editor
    open val newTransaction = "New transaction"
    open val editTransaction = "Edit transaction"
    open val moneyOut = "Money out"
    open val moneyIn = "Money in"
    open val amount = "Amount"
    open val currency = "Currency"
    open val merchant = "Merchant"
    open val from = "From"
    open val category = "Category"
    open fun date(d: String) = "Date: $d"
    open val note = "Note"
    open fun alwaysUse(category: String, merchant: String) = "Always use \"$category\" for $merchant"
    open val linkedTransfer = "Linked as a transfer between your cards, so it's left out of spending."
    open val unlinkTransfer = "Not a transfer - unlink"

    // Wallet
    open val walletPrivacy = "Only the last 4 digits are ever stored - no full card numbers, no CVVs."
    open val balances = "Balances"
    open val owedOnCredit = "Owed on credit cards"
    open val balancesNote = "Each currency is kept separate - nothing is converted or mixed."
    open val paymentCards = "Bank & payment cards"
    open val otherCards = "Loyalty, membership & ID"
    open val walletEmptyTitle = "No cards yet"
    open val walletEmptyBody = "Add your bank cards, loyalty cards and your U-card with the + button."
    open val addCard = "Add card"
    open val balanceNotSet = "Balance not set"
    open val owed = "Owed"
    open fun dueOnDay(day: Int) = "Due on day $day"

    // Card detail
    open val cardDetails = "Details"
    open val setBalance = "Set balance"
    open val addCurrencyBalance = "Add a currency balance"
    open val removeBalance = "Remove this balance"
    open fun balanceUpdated(ago: String, how: String) = "Updated $ago · $how"
    open val fromAlert = "from bank alert"
    open val calculated = "calculated from transactions"
    open val enteredByYou = "entered by you"
    open val linkedApp = "Bank app"
    open val noAppLinked = "No app linked - alerts can't be captured"
    open val spentThisMonth = "Spent this month"
    open val creditLimit = "Credit limit"
    open val paymentDue = "Payment due"
    open fun dayOfMonth(day: Int) = "Day $day of each month"
    open val rewards = "Rewards"
    open val notes = "Notes"
    open val recentTransactions = "Recent transactions"
    open val noTransactions = "No transactions on this card yet"
    open val balanceHelp = "LedgUR updates this from your bank's alerts. If an alert doesn't say the balance, each captured transaction is added or subtracted."
    open val amountOwed = "Amount owed"

    // Card editor
    open val newCard = "New card"
    open val editCard = "Edit card"
    open val type = "Type"
    open val cardName = "Name (e.g. BofA Visa, U-card)"
    open val cardNamePlaceholder = "Card name"
    open val issuer = "Issuer"
    open val network = "Network"
    open val last4 = "Last 4"
    open val expiry = "Expiry MM/YY"
    open val dueDay = "Due day"
    open val creditLimitOptional = "Credit limit (optional)"
    open val rewardsHint = "Rewards (e.g. 3% dining, 1% else)"
    open val memberNumber = "Card / member number"
    open val barcodeType = "Barcode type"
    open val mainCurrency = "Main currency"
    open val bankAppToWatch = "Bank app to watch"
    open val smsKeywords = "SMS keywords (separate with |)"
    open val smsKeywordsHelp = "e.g. HSBC|汇丰 - texts from senders containing these are captured"
    open fun cantDraw(format: String) = "Can't draw this value as $format"
    open val captureSection = "Automatic capture"
    open val startingBalance = "Current balance (optional)"

    open fun kind(k: CardKind): String = when (k) {
        CardKind.DEBIT -> "Debit / bank card"
        CardKind.CREDIT -> "Credit card"
        CardKind.PREPAID -> "Prepaid / campus / crypto"
        CardKind.CASH -> "Cash"
        CardKind.LOYALTY -> "Loyalty / membership"
        CardKind.ID -> "ID card"
    }

    // Inbox
    open val inboxBody = "Every alert LedgUR captured from your bank apps. The ones it couldn't read wait here - book them by hand, or share the wording so the parser can learn that format."
    open val needsReview = "Needs review"
    open val all = "All"
    open val clear = "Clear"
    open val allCaughtUp = "All caught up"
    open val nothingCaptured = "Nothing captured yet"
    open val inboxEmptyBody = "Link your bank apps to cards and turn on notification access in Settings."
    open val notATransaction = "Not a transaction"
    open val retry = "Retry"
    open val addByHand = "Add by hand"
    open val remove = "Remove"
    open val booked = "Booked"
    open val stillCantRead = "Still can't read it - add it by hand"
    open fun status(s: RawStatus): String = when (s) {
        RawStatus.PARSED -> "Booked"
        RawStatus.UNPARSED -> "Needs review"
        RawStatus.DUPLICATE -> "Duplicate"
        RawStatus.IGNORED -> "Ignored"
        RawStatus.BALANCE -> "Balance updated"
    }

    // Settings
    open val language = "Language"
    open val followSystem = "Follow system"
    open val autoCapture = "Automatic capture"
    open val notifOn = "Notification access is on"
    open val notifOff = "Notification access is off - LedgUR can't see your bank alerts yet"
    open val turnOnNotif = "Turn on notification access"
    open val restrictedHint = "If Android greys the switch out, open App info for LedgUR → ⋮ menu → \"Allow restricted settings\", then try again. Installing from Android Studio usually avoids this."
    open val openAppInfo = "Open App info"
    open val smsOk = "Bank texts can be read"
    open val smsNo = "SMS permission not granted"
    open val allowSms = "Allow reading bank texts"
    open val captureSms = "Capture bank SMS"
    open val captureSmsSub = "Only texts matching a card's keywords are kept"
    open val findApps = "Find my bank apps automatically"
    open fun linkedN(n: Int) = "Linked $n card(s) to their apps"
    open val noNewMatches = "No new matches - link apps in each card's settings"
    open val appsPerCard = "Each card has its own bank app link - open a card in the Wallet to change it."
    open val currencyRates = "Currency & rates"
    open val showTotalsIn = "Show spending totals in"
    open fun ratesUpdated(ago: String) = "Rates updated $ago"
    open val updateRates = "Update rates now"
    open val updating = "Updating…"
    open val ratesUpdatedToast = "Rates updated"
    open val cryptoOptions = "Crypto price options"
    open val hideCryptoOptions = "Hide crypto price options"
    open val cryptoHelp = "Crypto prices come from CoinGecko. If they fail to load, paste a free CoinGecko demo API key here."
    open val coingeckoKey = "CoinGecko demo key (optional)"
    open val securityBackup = "Security & backup"
    open val appLock = "App lock"
    open val appLockSub = "Fingerprint, face or screen lock when opening LedgUR"
    open val exportCsv = "Export transactions (CSV)"
    open val exportHint = "LedgUR keeps everything on this phone and is excluded from Google backups, so export now and then."
    open val exported = "Exported"
    open val exportFailed = "Export failed"
    open val testParser = "Test the parser"
    open val testParserHint = "Paste a bank notification or text to see what LedgUR reads from it."
    open val message = "Message"
    open val parserIgnored = "Ignored: looks like a one-time code"
    open val parserNothing = "No transaction found"
    open val pAmount = "Amount"
    open val pDirection = "Direction"
    open val pMerchant = "Merchant"
    open val pCard = "Card"
    open val pCategory = "Category"
    open val pBalance = "Balance"
    open val currencyGuessed = "(currency guessed)"
    open val looksLikeTransfer = "Looks like a transfer between your own cards"
    open val footer = "LedgUR 0.2 · your data never leaves this device"

    // Categories (stored in English, shown translated)
    open fun categoryName(key: String): String = key
}

object EnglishStrings : Strings()

object SimplifiedChineseStrings : Strings() {
    override val locale: Locale = Locale.SIMPLIFIED_CHINESE

    override val tabLedger = "账本"
    override val tabWallet = "卡包"
    override val tabInbox = "收件箱"
    override val tabSettings = "设置"
    override val back = "返回"

    override val lockedTitle = "LedgUR 已锁定"
    override val unlock = "解锁"
    override val unlockPromptTitle = "解锁 LedgUR"
    override val unlockPromptSubtitle = "你的财务数据只保存在这台手机上"

    override val add = "添加"
    override val save = "保存"
    override val cancel = "取消"
    override val delete = "删除"
    override val edit = "编辑"
    override val none = "无"
    override val today = "今天"
    override val yesterday = "昨天"

    override val dayPattern = "M月d日 EEEE"
    override val monthPattern = "yyyy年M月"
    override val dateTimePattern = "yyyy年M月d日 HH:mm"
    override val never = "从未"
    override val justNow = "刚刚"
    override fun minutesAgo(n: Long) = "${n}分钟前"
    override fun hoursAgo(n: Long) = "${n}小时前"
    override fun daysAgo(n: Long) = "${n}天前"

    override val spent = "支出"
    override fun income(amount: String) = "收入 $amount"
    override fun notConverted(n: Int) = "有 $n 笔交易尚未换算——请在设置中更新汇率"
    override val previousMonth = "上个月"
    override val nextMonth = "下个月"
    override val allCards = "全部卡片"
    override val card = "卡片"
    override val noCard = "不关联卡片"
    override val ledgerEmptyTitle = "还没有记录"
    override val ledgerEmptyBody = "已关联银行 App 的交易会自动出现在这里。点 + 可手动记一笔。"
    override val transfer = "转账"

    override val newTransaction = "记一笔"
    override val editTransaction = "编辑交易"
    override val moneyOut = "支出"
    override val moneyIn = "收入"
    override val amount = "金额"
    override val currency = "币种"
    override val merchant = "商户"
    override val from = "来自"
    override val category = "分类"
    override fun date(d: String) = "日期：$d"
    override val note = "备注"
    override fun alwaysUse(category: String, merchant: String) = "以后 $merchant 都归为「$category」"
    override val linkedTransfer = "已识别为你自己卡片之间的转账，不计入支出。"
    override val unlinkTransfer = "不是转账——取消关联"

    override val walletPrivacy = "只保存卡号后四位——不保存完整卡号，也不保存 CVV。"
    override val balances = "余额"
    override val owedOnCredit = "信用卡待还"
    override val balancesNote = "各币种分开记录，不做换算、不合并。"
    override val paymentCards = "银行卡与支付卡"
    override val otherCards = "会员卡、积分卡与证件"
    override val walletEmptyTitle = "还没有卡片"
    override val walletEmptyBody = "点 + 添加银行卡、会员卡和你的 U-card。"
    override val addCard = "添加卡片"
    override val balanceNotSet = "未设置余额"
    override val owed = "待还"
    override fun dueOnDay(day: Int) = "每月${day}日还款"

    override val cardDetails = "详情"
    override val setBalance = "设置余额"
    override val addCurrencyBalance = "添加币种余额"
    override val removeBalance = "删除此余额"
    override fun balanceUpdated(ago: String, how: String) = "$ago 更新 · $how"
    override val fromAlert = "来自银行通知"
    override val calculated = "根据交易计算"
    override val enteredByYou = "手动输入"
    override val linkedApp = "银行 App"
    override val noAppLinked = "未关联 App——无法自动记录通知"
    override val spentThisMonth = "本月支出"
    override val creditLimit = "信用额度"
    override val paymentDue = "还款日"
    override fun dayOfMonth(day: Int) = "每月${day}日"
    override val rewards = "权益"
    override val notes = "备注"
    override val recentTransactions = "最近交易"
    override val noTransactions = "这张卡还没有交易"
    override val balanceHelp = "LedgUR 会根据银行通知更新余额；如果通知里没有余额，就按每笔交易自动加减。"
    override val amountOwed = "待还金额"

    override val newCard = "添加卡片"
    override val editCard = "编辑卡片"
    override val type = "类型"
    override val cardName = "名称（如 BofA Visa、U-card）"
    override val cardNamePlaceholder = "卡片名称"
    override val issuer = "发卡机构"
    override val network = "卡组织"
    override val last4 = "后四位"
    override val expiry = "有效期 MM/YY"
    override val dueDay = "还款日"
    override val creditLimitOptional = "信用额度（可选）"
    override val rewardsHint = "权益（如 餐饮 3%，其他 1%）"
    override val memberNumber = "卡号 / 会员号"
    override val barcodeType = "条码类型"
    override val mainCurrency = "主要币种"
    override val bankAppToWatch = "关联的银行 App"
    override val smsKeywords = "短信关键词（用 | 分隔）"
    override val smsKeywordsHelp = "如 HSBC|汇丰——发件人或内容包含这些词的短信会被记录"
    override fun cantDraw(format: String) = "无法生成 $format 条码"
    override val captureSection = "自动记账"
    override val startingBalance = "当前余额（可选）"

    override fun kind(k: CardKind): String = when (k) {
        CardKind.DEBIT -> "借记卡 / 银行卡"
        CardKind.CREDIT -> "信用卡"
        CardKind.PREPAID -> "预付卡 / 校园卡 / 加密货币卡"
        CardKind.CASH -> "现金"
        CardKind.LOYALTY -> "会员卡 / 积分卡"
        CardKind.ID -> "证件"
    }

    override val inboxBody = "LedgUR 从银行 App 收到的每条通知都在这里。读不懂的会留在这里等你处理——可以手动记账，或把原文发给我改进识别规则。"
    override val needsReview = "待处理"
    override val all = "全部"
    override val clear = "清空"
    override val allCaughtUp = "全部处理完了"
    override val nothingCaptured = "还没有收到通知"
    override val inboxEmptyBody = "请在卡片中关联银行 App，并在设置里开启通知使用权。"
    override val notATransaction = "不是交易"
    override val retry = "重试"
    override val addByHand = "手动记账"
    override val remove = "移除"
    override val booked = "已记账"
    override val stillCantRead = "还是无法识别——请手动记账"
    override fun status(s: RawStatus): String = when (s) {
        RawStatus.PARSED -> "已记账"
        RawStatus.UNPARSED -> "待处理"
        RawStatus.DUPLICATE -> "重复"
        RawStatus.IGNORED -> "已忽略"
        RawStatus.BALANCE -> "已更新余额"
    }

    override val language = "语言"
    override val followSystem = "跟随系统"
    override val autoCapture = "自动记账"
    override val notifOn = "通知使用权已开启"
    override val notifOff = "通知使用权未开启——LedgUR 暂时看不到银行通知"
    override val turnOnNotif = "开启通知使用权"
    override val restrictedHint = "如果开关是灰色的：打开 LedgUR 的「应用信息」→ 右上角 ⋮ →「允许受限制的设置」，再试一次。用 Android Studio 安装通常不会遇到这个问题。"
    override val openAppInfo = "打开应用信息"
    override val smsOk = "可以读取银行短信"
    override val smsNo = "未授予短信权限"
    override val allowSms = "允许读取银行短信"
    override val captureSms = "记录银行短信"
    override val captureSmsSub = "只保留与卡片关键词匹配的短信"
    override val findApps = "自动查找我的银行 App"
    override fun linkedN(n: Int) = "已为 $n 张卡关联 App"
    override val noNewMatches = "没有找到新的匹配——请在每张卡的设置里手动关联"
    override val appsPerCard = "每张卡单独关联银行 App——在卡包中打开卡片即可修改。"
    override val currencyRates = "币种与汇率"
    override val showTotalsIn = "支出合计显示币种"
    override fun ratesUpdated(ago: String) = "汇率更新于$ago"
    override val updateRates = "立即更新汇率"
    override val updating = "正在更新…"
    override val ratesUpdatedToast = "汇率已更新"
    override val cryptoOptions = "加密货币价格选项"
    override val hideCryptoOptions = "收起加密货币价格选项"
    override val cryptoHelp = "加密货币价格来自 CoinGecko。如果加载失败，可以在这里粘贴免费的 CoinGecko demo API key。"
    override val coingeckoKey = "CoinGecko demo key（可选）"
    override val securityBackup = "安全与备份"
    override val appLock = "应用锁"
    override val appLockSub = "打开 LedgUR 时需要指纹、面容或锁屏密码"
    override val exportCsv = "导出交易（CSV）"
    override val exportHint = "LedgUR 的数据只存在这台手机上，也不参与 Google 备份，请定期导出。"
    override val exported = "已导出"
    override val exportFailed = "导出失败"
    override val testParser = "测试识别"
    override val testParserHint = "粘贴一条银行通知或短信，看看 LedgUR 能读出什么。"
    override val message = "消息内容"
    override val parserIgnored = "已忽略：看起来是验证码"
    override val parserNothing = "没有识别到交易"
    override val pAmount = "金额"
    override val pDirection = "方向"
    override val pMerchant = "商户"
    override val pCard = "卡号"
    override val pCategory = "分类"
    override val pBalance = "余额"
    override val currencyGuessed = "（币种为推测）"
    override val looksLikeTransfer = "看起来是你自己卡片之间的转账"
    override val footer = "LedgUR 0.2 · 你的数据不会离开这台设备"

    private val categories = mapOf(
        "Groceries" to "超市买菜", "Dining" to "餐饮", "Coffee" to "咖啡", "Transport" to "交通", "Fuel" to "加油",
        "Shopping" to "购物", "Subscriptions" to "订阅", "Bills & Utilities" to "账单缴费", "Rent & Housing" to "房租住房",
        "Travel" to "旅行", "Entertainment" to "娱乐", "Health" to "医疗健康", "Education" to "教育", "Fees & Interest" to "手续费与利息",
        "Gifts" to "礼物", "Cash" to "现金", "Income" to "收入", "Transfer" to "转账", "Uncategorized" to "未分类",
    )
    override fun categoryName(key: String): String = categories[key] ?: key
}

object TraditionalChineseStrings : Strings() {
    override val locale: Locale = Locale.TRADITIONAL_CHINESE

    override val tabLedger = "帳本"
    override val tabWallet = "卡包"
    override val tabInbox = "收件匣"
    override val tabSettings = "設定"
    override val back = "返回"

    override val lockedTitle = "LedgUR 已鎖定"
    override val unlock = "解鎖"
    override val unlockPromptTitle = "解鎖 LedgUR"
    override val unlockPromptSubtitle = "你的財務資料只保存在這部手機上"

    override val add = "新增"
    override val save = "儲存"
    override val cancel = "取消"
    override val delete = "刪除"
    override val edit = "編輯"
    override val none = "無"
    override val today = "今天"
    override val yesterday = "昨天"

    override val dayPattern = "M月d日 EEEE"
    override val monthPattern = "yyyy年M月"
    override val dateTimePattern = "yyyy年M月d日 HH:mm"
    override val never = "從未"
    override val justNow = "剛剛"
    override fun minutesAgo(n: Long) = "${n}分鐘前"
    override fun hoursAgo(n: Long) = "${n}小時前"
    override fun daysAgo(n: Long) = "${n}天前"

    override val spent = "支出"
    override fun income(amount: String) = "收入 $amount"
    override fun notConverted(n: Int) = "有 $n 筆交易尚未換算——請在設定中更新匯率"
    override val previousMonth = "上個月"
    override val nextMonth = "下個月"
    override val allCards = "全部卡片"
    override val card = "卡片"
    override val noCard = "不關聯卡片"
    override val ledgerEmptyTitle = "還沒有紀錄"
    override val ledgerEmptyBody = "已關聯銀行 App 的交易會自動出現在這裡。點 + 可手動記一筆。"
    override val transfer = "轉帳"

    override val newTransaction = "記一筆"
    override val editTransaction = "編輯交易"
    override val moneyOut = "支出"
    override val moneyIn = "收入"
    override val amount = "金額"
    override val currency = "幣別"
    override val merchant = "商戶"
    override val from = "來自"
    override val category = "分類"
    override fun date(d: String) = "日期：$d"
    override val note = "備註"
    override fun alwaysUse(category: String, merchant: String) = "以後 $merchant 都歸為「$category」"
    override val linkedTransfer = "已識別為你自己卡片之間的轉帳，不計入支出。"
    override val unlinkTransfer = "不是轉帳——取消關聯"

    override val walletPrivacy = "只保存卡號後四碼——不保存完整卡號，也不保存 CVV。"
    override val balances = "餘額"
    override val owedOnCredit = "信用卡待繳"
    override val balancesNote = "各幣別分開記錄，不做換算、不合併。"
    override val paymentCards = "銀行卡與支付卡"
    override val otherCards = "會員卡、積分卡與證件"
    override val walletEmptyTitle = "還沒有卡片"
    override val walletEmptyBody = "點 + 新增銀行卡、會員卡和你的 U-card。"
    override val addCard = "新增卡片"
    override val balanceNotSet = "未設定餘額"
    override val owed = "待繳"
    override fun dueOnDay(day: Int) = "每月${day}日繳款"

    override val cardDetails = "詳情"
    override val setBalance = "設定餘額"
    override val addCurrencyBalance = "新增幣別餘額"
    override val removeBalance = "刪除此餘額"
    override fun balanceUpdated(ago: String, how: String) = "$ago 更新 · $how"
    override val fromAlert = "來自銀行通知"
    override val calculated = "根據交易計算"
    override val enteredByYou = "手動輸入"
    override val linkedApp = "銀行 App"
    override val noAppLinked = "未關聯 App——無法自動記錄通知"
    override val spentThisMonth = "本月支出"
    override val creditLimit = "信用額度"
    override val paymentDue = "繳款日"
    override fun dayOfMonth(day: Int) = "每月${day}日"
    override val rewards = "權益"
    override val notes = "備註"
    override val recentTransactions = "最近交易"
    override val noTransactions = "這張卡還沒有交易"
    override val balanceHelp = "LedgUR 會根據銀行通知更新餘額；如果通知裡沒有餘額，就按每筆交易自動加減。"
    override val amountOwed = "待繳金額"

    override val newCard = "新增卡片"
    override val editCard = "編輯卡片"
    override val type = "類型"
    override val cardName = "名稱（如 BofA Visa、U-card）"
    override val cardNamePlaceholder = "卡片名稱"
    override val issuer = "發卡機構"
    override val network = "卡組織"
    override val last4 = "後四碼"
    override val expiry = "有效期 MM/YY"
    override val dueDay = "繳款日"
    override val creditLimitOptional = "信用額度（選填）"
    override val rewardsHint = "權益（如 餐飲 3%，其他 1%）"
    override val memberNumber = "卡號 / 會員號"
    override val barcodeType = "條碼類型"
    override val mainCurrency = "主要幣別"
    override val bankAppToWatch = "關聯的銀行 App"
    override val smsKeywords = "簡訊關鍵字（用 | 分隔）"
    override val smsKeywordsHelp = "如 HSBC|滙豐——寄件人或內容包含這些字的簡訊會被記錄"
    override fun cantDraw(format: String) = "無法產生 $format 條碼"
    override val captureSection = "自動記帳"
    override val startingBalance = "目前餘額（選填）"

    override fun kind(k: CardKind): String = when (k) {
        CardKind.DEBIT -> "扣帳卡 / 銀行卡"
        CardKind.CREDIT -> "信用卡"
        CardKind.PREPAID -> "預付卡 / 校園卡 / 加密貨幣卡"
        CardKind.CASH -> "現金"
        CardKind.LOYALTY -> "會員卡 / 積分卡"
        CardKind.ID -> "證件"
    }

    override val inboxBody = "LedgUR 從銀行 App 收到的每則通知都在這裡。讀不懂的會留在這裡等你處理——可以手動記帳，或把原文傳給我改進識別規則。"
    override val needsReview = "待處理"
    override val all = "全部"
    override val clear = "清空"
    override val allCaughtUp = "全部處理完了"
    override val nothingCaptured = "還沒有收到通知"
    override val inboxEmptyBody = "請在卡片中關聯銀行 App，並在設定裡開啟通知存取權。"
    override val notATransaction = "不是交易"
    override val retry = "重試"
    override val addByHand = "手動記帳"
    override val remove = "移除"
    override val booked = "已記帳"
    override val stillCantRead = "還是無法識別——請手動記帳"
    override fun status(s: RawStatus): String = when (s) {
        RawStatus.PARSED -> "已記帳"
        RawStatus.UNPARSED -> "待處理"
        RawStatus.DUPLICATE -> "重複"
        RawStatus.IGNORED -> "已忽略"
        RawStatus.BALANCE -> "已更新餘額"
    }

    override val language = "語言"
    override val followSystem = "跟隨系統"
    override val autoCapture = "自動記帳"
    override val notifOn = "通知存取權已開啟"
    override val notifOff = "通知存取權未開啟——LedgUR 暫時看不到銀行通知"
    override val turnOnNotif = "開啟通知存取權"
    override val restrictedHint = "如果開關是灰色的：打開 LedgUR 的「應用程式資訊」→ 右上角 ⋮ →「允許受限制的設定」，再試一次。用 Android Studio 安裝通常不會遇到這個問題。"
    override val openAppInfo = "打開應用程式資訊"
    override val smsOk = "可以讀取銀行簡訊"
    override val smsNo = "未授予簡訊權限"
    override val allowSms = "允許讀取銀行簡訊"
    override val captureSms = "記錄銀行簡訊"
    override val captureSmsSub = "只保留與卡片關鍵字相符的簡訊"
    override val findApps = "自動尋找我的銀行 App"
    override fun linkedN(n: Int) = "已為 $n 張卡關聯 App"
    override val noNewMatches = "沒有找到新的相符項目——請在每張卡的設定裡手動關聯"
    override val appsPerCard = "每張卡單獨關聯銀行 App——在卡包中打開卡片即可修改。"
    override val currencyRates = "幣別與匯率"
    override val showTotalsIn = "支出合計顯示幣別"
    override fun ratesUpdated(ago: String) = "匯率更新於$ago"
    override val updateRates = "立即更新匯率"
    override val updating = "正在更新…"
    override val ratesUpdatedToast = "匯率已更新"
    override val cryptoOptions = "加密貨幣價格選項"
    override val hideCryptoOptions = "收起加密貨幣價格選項"
    override val cryptoHelp = "加密貨幣價格來自 CoinGecko。如果載入失敗，可以在這裡貼上免費的 CoinGecko demo API key。"
    override val coingeckoKey = "CoinGecko demo key（選填）"
    override val securityBackup = "安全與備份"
    override val appLock = "App 鎖"
    override val appLockSub = "打開 LedgUR 時需要指紋、臉部或螢幕鎖定密碼"
    override val exportCsv = "匯出交易（CSV）"
    override val exportHint = "LedgUR 的資料只存在這部手機上，也不參與 Google 備份，請定期匯出。"
    override val exported = "已匯出"
    override val exportFailed = "匯出失敗"
    override val testParser = "測試識別"
    override val testParserHint = "貼上一則銀行通知或簡訊，看看 LedgUR 能讀出什麼。"
    override val message = "訊息內容"
    override val parserIgnored = "已忽略：看起來是驗證碼"
    override val parserNothing = "沒有識別到交易"
    override val pAmount = "金額"
    override val pDirection = "方向"
    override val pMerchant = "商戶"
    override val pCard = "卡號"
    override val pCategory = "分類"
    override val pBalance = "餘額"
    override val currencyGuessed = "（幣別為推測）"
    override val looksLikeTransfer = "看起來是你自己卡片之間的轉帳"
    override val footer = "LedgUR 0.2 · 你的資料不會離開這部裝置"

    private val categories = mapOf(
        "Groceries" to "超市買菜", "Dining" to "餐飲", "Coffee" to "咖啡", "Transport" to "交通", "Fuel" to "加油",
        "Shopping" to "購物", "Subscriptions" to "訂閱", "Bills & Utilities" to "帳單繳費", "Rent & Housing" to "房租住房",
        "Travel" to "旅行", "Entertainment" to "娛樂", "Health" to "醫療健康", "Education" to "教育", "Fees & Interest" to "手續費與利息",
        "Gifts" to "禮物", "Cash" to "現金", "Income" to "收入", "Transfer" to "轉帳", "Uncategorized" to "未分類",
    )
    override fun categoryName(key: String): String = categories[key] ?: key
}

/** Language options shown in Settings - each name in its own language. */
enum class AppLanguage(val code: String, val nativeName: String?) {
    SYSTEM("system", null),
    ENGLISH("en", "English"),
    SIMPLIFIED_CHINESE("zh-Hans", "简体中文"),
    TRADITIONAL_CHINESE("zh-Hant", "繁體中文");

    companion object {
        fun from(code: String): AppLanguage = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

object I18n {
    /** The strings in use right now (also read by non-Compose code such as date formatting). */
    @Volatile
    var current: Strings = EnglishStrings
        private set

    fun resolve(code: String, systemLocale: Locale = Locale.getDefault()): Strings = when (AppLanguage.from(code)) {
        AppLanguage.ENGLISH -> EnglishStrings
        AppLanguage.SIMPLIFIED_CHINESE -> SimplifiedChineseStrings
        AppLanguage.TRADITIONAL_CHINESE -> TraditionalChineseStrings
        AppLanguage.SYSTEM -> fromSystem(systemLocale)
    }

    private fun fromSystem(l: Locale): Strings {
        if (l.language != "zh") return EnglishStrings
        val traditional = l.script == "Hant" || (l.script.isEmpty() && l.country in setOf("TW", "HK", "MO"))
        return if (traditional) TraditionalChineseStrings else SimplifiedChineseStrings
    }

    /** Name of the language "Follow system" currently resolves to, e.g. "繁體中文". */
    fun systemLanguageName(): String = when (resolve(AppLanguage.SYSTEM.code)) {
        SimplifiedChineseStrings -> "简体中文"
        TraditionalChineseStrings -> "繁體中文"
        else -> "English"
    }

    fun apply(code: String): Strings {
        current = resolve(code)
        return current
    }
}
