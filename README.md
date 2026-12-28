<div align="center">

<img src="app/src/main/res/drawable/img_app_icon.png" alt="VarSel Expense Tracker icon" width="116" height="116" />

# VarSel Expense Tracker

**An offline-first, privacy-focused personal finance and bank statement tracker for Android.**

Read your bank statements directly on your device, auto-categorize transactions, track budgets, loans, payees, and cash flow — with **no server, no ads, no tracking, and zero internet permission**.

<p>
  <a href="https://github.com/Rupesh-rn/Aistudio-Varsel/releases/latest">
    <img src="https://img.shields.io/badge/version-1.1.6-2E7D32?style=flat-square" alt="Version 1.1.6" />
  </a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Offline-No%20Internet%20Permission-00695C?style=flat-square" alt="No Internet Permission" />
  <img src="https://img.shields.io/badge/Database-SQLCipher%20Encrypted-1565C0?style=flat-square" alt="SQLCipher Encrypted" />
  <img src="https://img.shields.io/badge/Built%20with-Kotlin%20%26%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin and Jetpack Compose" />
</p>

<p>
  <a href="https://github.com/Rupesh-rn/Aistudio-Varsel/releases/latest">
    <img src="https://img.shields.io/badge/Download_APK-Latest_Release-2E7D32?style=for-the-badge&logo=github&logoColor=white" alt="Download Latest Release APK" />
  </a>
  <a href="https://github.com/Rupesh-rn/Aistudio-Varsel/issues/new">
    <img src="https://img.shields.io/badge/Report_Bug-Open_Issue-D84315?style=for-the-badge&logo=github&logoColor=white" alt="Report a Bug" />
  </a>
  <a href="https://github.com/Rupesh-rn/Aistudio-Varsel">
    <img src="https://img.shields.io/badge/Source_Code-GitHub-24292F?style=for-the-badge&logo=github&logoColor=white" alt="View Source on GitHub" />
  </a>
</p>

<p>
  <a href="#features">Features</a> &bull;
  <a href="#supported-banks">Supported Banks</a> &bull;
  <a href="#privacy--security">Privacy &amp; Security</a> &bull;
  <a href="#tech-stack">Tech Stack</a> &bull;
  <a href="#build-from-source">Build from Source</a> &bull;
  <a href="#project-layout">Project Layout</a> &bull;
  <a href="#contributing">Contributing</a>
</p>

</div>

---

| 🔒 100% Offline | 🛡️ Encrypted on Device | 🚫 Zero Tracking |
| :---: | :---: | :---: |
| No `INTERNET` permission. Statement parsing and OCR never leave your phone. | Room database encrypted with SQLCipher using keys stored in Android KeyStore. | No ads, no analytics, no telemetry, no accounts or sign-ups required. |

## Features

### Statement Import & Reconciliation
- **PDF & OCR Import** — Extract transactions from PDF statements (including password-protected PDFs) or scanned statement images using on-device ML Kit OCR.
- **Auto Bank Detection** — Automatically detects supported bank formats and selects the matching parser.
- **Duplicate Protection** — A transaction fingerprint prevents importing the same entry twice.
- **Balance Reconciliation** — Compares credits, debits, and opening/closing balances and flags any mismatch.
- **Safe Import Management** — Deleting an import snapshot removes its transactions cleanly while unlinking paired transfers and loan payments so surviving entries stay consistent.

### Reports, Payees & Insights
- **Overview, Compare & Insights** — Track net cash flow, money flow breakdowns, multi-month category comparisons, and a **50/30/20** (Needs / Wants / Savings) view.
- **Categories & Payees Lens** — Switch seamlessly between category and payee breakdowns with automatic **Merchant vs Person** classification.
- **Payee Controls** — Rename payees, smart-merge duplicates, fix Merchant vs Person tags, reset overrides, and tap unrecognized transactions to assign a name and save a reusable rule.
- **Interactive Drill-Downs** — Inspect any category or payee with live search and month filters, then open individual transaction details smoothly.
- **Calendar Heatmap** — Visualize daily spending intensity across the month.

### Planning, Tracking & Fast Entry
- **Smart Categorization** — Built-in keyword rules plus custom user rules (your rules always take priority).
- **Budgets & Savings Goals** — Set monthly category limits, track spending progress, and manage savings targets.
- **Loans & EMIs** — Track EMI schedules, amortization, floating rate updates, prepayment estimates, and linked loan payment transactions.
- **Recurring Bills & Subscriptions** — Manage upcoming bills and subscriptions with next due dates, overdue catch-up, and brand icons.
- **Transfers & Linked Events** — Auto-pair transfers across accounts and group lent amounts with their repayments.
- **Built-in Calculator Keypad** — Enter amounts with inline `+`, `−`, `×`, `÷`, and `%` expressions, live result preview inside the `=` key, and smart plain-number retention when dismissed.
- **Home Screen Widget & Shortcuts** — Track monthly/daily spending at a glance and jump straight into **Add Expense**, **Add Income**, or **Import Statement**.
- **Data Quality Dashboard** — Spot records that need review (unlinked transfers, missing categories, mismatches, and more).
- **Export & Backup** — Export to **CSV** or **PDF**, and create/restore local backups with import links preserved.

## Supported Banks

VarSel currently includes built-in parsers for five Indian banks:

| Bank | Format Support |
| :--- | :--- |
| **Indian Bank** | PDF statements & OCR |
| **ICICI Bank** | PDF statements & OCR |
| **HDFC Bank** | PDF statements & OCR |
| **SBI** | PDF statements & OCR |
| **Axis Bank** | PDF statements & OCR |

> Missing your bank? Request parser support by [opening an issue](https://github.com/Rupesh-rn/Aistudio-Varsel/issues/new).

## Privacy & Security

VarSel is built to guarantee your financial data stays strictly on your device:

- **No Internet Permission** — `android.permission.INTERNET` is intentionally absent from `AndroidManifest.xml`, so the app cannot transmit data over the network.
- **On-Device Processing** — PDF text extraction (`pdfbox-android`) and image OCR (`ML Kit Text Recognition`) run locally.
- **Encrypted Storage** — The local Room database is encrypted with **SQLCipher**, with the encryption key protected by the **Android KeyStore**.
- **No Auto Cloud Backup** — `android:allowBackup="false"` prevents unencrypted OS cloud backups of your ledger.
- **Biometric / PIN Lock** — Optionally lock the app using fingerprint, face unlock, or your device PIN.
- **Minimal Permissions** — Only `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED` are declared (for optional local bill/reminder notifications).

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language** | Kotlin `2.2.20` |
| **UI & Motion** | Jetpack Compose (BOM `2026.11.01`), Material 3, Shared Axis X transitions |
| **Architecture** | MVVM, Hilt (`2.59.2`), Navigation Compose (`2.10.2`), Coroutines & Flow |
| **Storage** | Room (`2.8.5`), SQLCipher (`4.22.0`), Jetpack DataStore (`1.3.0`) |
| **PDF & OCR** | PDFBox-Android (`2.0.27.0`), ML Kit Text Recognition (`16.0.1`) |
| **Security** | Android KeyStore, AndroidX Biometric (`1.4.0`) |
| **Testing** | JUnit 4, Robolectric (`4.18.1`), Room Testing |

## Requirements

- **Android:** 8.0 (API 26) or newer (`targetSdk 35`, `compileSdk 37.1`)
- **JDK:** JDK 21 (CI builds with Temurin 21; bytecode targets JVM 17)
- **Build System:** Gradle Wrapper (included in the repository)

## Build from Source

```bash
git clone https://github.com/Rupesh-rn/Aistudio-Varsel.git
cd Aistudio-Varsel

# Build debug APK
./gradlew assembleDebug

# Run local unit & Robolectric tests
./gradlew testDebugUnitTest
```

> Release APK and AAB builds are generated and signed via GitHub Actions (`.github/workflows/release.yml`) using repository signing secrets. No keystore secrets are committed to the repository.

## Project Layout

```text
app/src/main/java/com/varsel/expensetracker/
├── category/    Keyword rules and user-learned categorization rules
├── data/        Room database, DAOs, repositories, DataStore, export/backup
├── developer/   Developer diagnostics and debug utilities
├── di/          Hilt dependency injection modules
├── domain/      Models, repository interfaces, use cases, calculation engines
├── parser/      Bank detection, tokenizers, and the five statement parsers
├── security/    KeyStore key management and biometric/PIN app lock
├── ui/          Jetpack Compose screens, components, motion, and ViewModels
├── util/        PDF/OCR extraction, numeric keypad evaluator, notifications
└── widget/      Home screen quick-add spending widget
```

## Contributing

Found a bug, spotted a parsing mismatch, or want support for another bank?

<p>
  <a href="https://github.com/Rupesh-rn/Aistudio-Varsel/issues/new">
    <img src="https://img.shields.io/badge/Open_an_Issue-GitHub-181717?style=for-the-badge&logo=github&logoColor=white" alt="Open an Issue on GitHub" />
  </a>
</p>

When reporting a bank statement parsing issue, please **redact all personal details, account numbers, and balances** before sharing any sample text or screenshots.

## Disclaimer

VarSel is not a bank, financial adviser, or tax service. Bank statement layouts change, and OCR can misread text — always verify imported transactions before relying on them. Bank names and trademarks belong to their respective owners; VarSel is not affiliated with or endorsed by any bank.

The app is provided **"as is"**, without warranty of any kind. The authors are not liable for any loss or damage resulting from its use.

## License

No license file is included in this repository yet.

### Open-Source Libraries

VarSel uses open-source libraries including [Jetpack Compose](https://developer.android.com/compose), [Material Icons](https://fonts.google.com/icons), [SQLCipher](https://www.zetetic.net/sqlcipher/), [PDFBox-Android](https://github.com/TomRoush/PdfBox-Android), [Google ML Kit](https://developers.google.com/ml-kit), [Hilt](https://dagger.dev/hilt/), and [Robolectric](https://robolectric.org/).
