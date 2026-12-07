# RublePlan

**Personal finance and household budgeting for Android.**

RublePlan is an offline-first Android application for recording income and expenses, planning monthly budgets, organising recurring payments and tracking savings in Russian rubles (₽).

## Product foundation

RublePlan is a clean-room native Android implementation informed by selected concepts from the Expense Tracker and Income & Savings Tracker prototypes in the separate **LedgerLeaf** repository. LedgerLeaf is a read-only reference and is not modified by this project.

## V1 direction

- Native Android application (Kotlin, Jetpack Compose).
- Local-first financial records using Room / SQLite.
- Income and expense entries with category, note and date.
- Monthly budget tracking.
- Recurring payment management.
- Savings overview and net balance.
- Russian (ru-RU) and English (en-IN) interfaces.
- Phone and tablet responsive layouts.
- No account, analytics, advertising, cloud sync or paid API dependency.

## Future roadmap

- Multiple wallets.
- Financial reports and trends.
- Data export and import facilities.

## Engineering principles

- Financial data stays on the device in V1.
- No credentials, banking passwords, card numbers or authentication secrets are collected.
- Monetary values are stored as integer minor units, never binary floating-point amounts.
- Database schema changes must use explicit migrations; do not silently discard user records.
- Validate user input and keep calculations deterministic.
- Accessibility, readable contrast and large-screen usability are part of the product.

## Build

The project uses Gradle and the Android Gradle Plugin. GitHub Actions builds the debug APK and runs local unit tests. A release APK must not be described as signed or publication-ready until a release signing configuration and its output have been independently verified.

## License

All Rights Reserved. No permission is granted to copy, modify, distribute, sublicense, or create derivative works except as expressly authorised in writing by the copyright holder.
