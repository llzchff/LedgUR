# LedgUR — "ledger yours"

A personal, local-first bookkeeping app for Android. It records your transactions automatically
from bank notifications and texts, and keeps a wallet of your cards. Your data stays on the phone.
The internet is only used to download public exchange rates and crypto prices.

## Build and install (one time, about 15 minutes)

1. Install **Android Studio** (any recent version): https://developer.android.com/studio
2. **File → Open** this `LedgUR` folder. Let Gradle sync; the first sync downloads the Android SDK and libraries.
   If Studio offers to upgrade the Android Gradle Plugin, you can accept or skip it. Both work.
3. On your phone: **Settings → About phone →** tap **Build number** 7 times, then
   **Settings → System → Developer options → USB debugging** (or **Wireless debugging**).
4. Plug the phone in (or pair it wirelessly), pick it in the device menu, and press **Run ▶**.

Every APK build also drops a copy straight into this folder: **Build → Build App Bundle(s) / APK(s) → Build APK(s)**
gives `LedgUR-<version>-debug.apk`, and a release build (`./gradlew assembleRelease`) gives `LedgUR-<version>.apk`.

Installing from Android Studio goes through ADB, so it isn't affected by Android's sideloading
restrictions or developer-verification rules. To get a standalone APK file instead, use
**Build → Build App Bundle(s) / APK(s) → Build APK(s)**. The file appears under
`app/build/outputs/apk/`.

## What's new in 0.2
- **Languages:** English, 简体中文 and 繁體中文, or follow the phone (*Settings → Language*). Switching is instant, with no restart.
- **Cards replace accounts.** Your card is the only thing you manage. Each card holds its own balances and its bank-app link.
  Updating from 0.1 migrates everything automatically.
- **Balances, UnionPay (云闪付)-style:** each card keeps a balance per currency, and currencies are never mixed or converted.
  Balances update from the figure in bank alerts ("余额1,234.56元", "Your GBP balance is…"),
  otherwise by adding or subtracting each captured transaction. Tap a balance to correct it.
  Credit cards show the amount owed.
- **Telegram-style motion:** pages slide over the previous screen, which shifts back and dims;
  swipe right (or use predictive back) and the page follows your finger. Numbers roll digit by digit.

## First run

1. **Settings → Turn on notification access**. If the switch is greyed out, open *App info → ⋮ → Allow restricted settings*.
2. **Settings → Find my bank apps automatically**. This links HSBC US/UK/HK/China, Bank of America,
   Wise, Krak, Plasma One and Yonder to their apps. To fix a wrong link, open the card in the Wallet and tap ✎.
3. In each bank app, turn on alerts for **every** card purchase (for Bank of America, set the purchase alert threshold to $0.01).
4. Optional: allow SMS if a bank texts you instead of sending push notifications.

## How it works

| Piece | File |
|---|---|
| Notification capture (only from linked apps) | `capture/NotificationCaptureService.kt` |
| SMS capture (only texts matching card keywords) | `capture/SmsReceiver.kt` |
| Parser (English, Simplified and Traditional Chinese, all your currencies + USDT/XPL/BTC/ETH, balances) | `capture/TxParser.kt` |
| Auto-categories, plus rules learned from your edits | `capture/Categorizer.kt` |
| Pipeline: inbox → parse → dedupe → transfer matching | `capture/Ingest.kt` |
| Exchange rates (Frankfurter) and crypto prices (CoinGecko) | `fx/FxRates.kt` |
| SQLite storage, balance logic, v0.1 → v0.2 migration | `data/` |
| UI text in 3 languages | `ui/Strings.kt` |
| Telegram-style page stack and rolling numbers | `ui/Transitions.kt` |
| Compose UI: Ledger, Wallet, Inbox, Settings | `ui/` |

**Transfers:** money leaving one of your cards and roughly the same value arriving on another within
3 days (within 1% in the same currency, or 3% across currencies) is linked as a transfer and left out of spending.
Wise conversions are always treated as transfers.

**Inbox:** every captured alert goes here. If LedgUR couldn't read one, it waits under *Needs review*.
Copy its wording into *Settings → Test the parser* to see what LedgUR reads from it, and share examples
so the parser can learn that bank's format.

**Privacy:** no INTERNET use beyond the rates, no analytics, no Google cloud backup
(`allowBackup=false` plus data-extraction rules). The wallet stores only the last 4 digits of each card, never full numbers or CVVs.
Use *Settings → Export transactions (CSV)* now and then as a backup.

## Ideas for next versions
- Due-date reminders for credit cards
- Import CSV/OFX statements to fill in history and check for missed transactions
- Subscription detection and price-change alerts
- Suggest which card to pay with, based on each card's rewards
- Home-screen widget and Quick Settings tile for quick entry
- Encrypted backup/restore file
