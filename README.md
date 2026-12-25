# VarSel

An offline-first personal finance and expense tracker for Android. VarSel reads your bank statements on the device, sorts the transactions into categories, and shows budgets, loans and spending reports. It has no server and no internet permission.

## Features

- **Statement import** — read text from PDF statements or photos (OCR). Password-protected PDFs are supported.
- **Five bank formats** — Indian Bank, ICICI Bank, HDFC Bank, SBI and Axis Bank.
- **Duplicate protection** — a fingerprint on each transaction stops the same entry from being imported twice.
- **Balance check** — the app compares credits, debits and opening/closing balances, and reports a mismatch.
- **Categories** — built-in keyword rules plus your own rules. A user rule always wins.
- **Budgets and goals** — monthly limits per category, spending progress, savings targets.
- **Loans** — EMI, amortization schedule, prepayment estimate, and linking of EMI payments to transactions.
- **Recurring items** — subscriptions and bills, next due date, overdue catch-up.
- **Transfers and links** — pair a transfer out with a transfer in. Group a lent amount with its repayment.
- **Reports** — cash flow, category split, month comparison, 50/30/20 view (Needs / Wants / Savings).
- **Data quality** — a dashboard that lists records that need review.
- **Export and backup** — CSV, PDF and local backup/restore.

## Privacy

- No internet permission. The app cannot send data anywhere.
- PDF text extraction and OCR run on the device.
- The local database is encrypted with SQLCipher. The key is held in the Android KeyStore.
- You can lock the app with biometrics or the device PIN.



## Requirements

- Android 8.0 (API 26) or newer
- JDK 21
- Android SDK with compile SDK 37.1


## Project layout

```
app/src/main/java/com/varsel/expensetracker/
├── data/       Room database, repository implementations, DataStore, export
├── domain/     models, repository interfaces, use cases, calculation engines
├── parser/     bank detection and the five statement parsers
├── category/   keyword rules and user-learned rules
├── security/   database key and biometric lock
├── util/       PDF/OCR extraction, notifications, error handling
└── ui/         Compose screens and ViewModels
```

## Contributing

Found a bug or want a new bank supported? Open an issue: https://github.com/Rupesh-rn/Aistudio-Varsel//issues

## Disclaimer

VarSel is not a bank, adviser or tax service. Bank statement layouts change, and OCR can misread text. Check the imported transactions before you rely on them. Bank names and trademarks belong to their owners. VarSel is not connected to or endorsed by any bank.

The app is provided "as is", with no warranty. The authors are not liable for any loss or damage that results from its use.

## License

No license file is included in this repository yet.
