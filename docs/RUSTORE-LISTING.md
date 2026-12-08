# RuStore listing preparation — RublePlan V1

Status: draft for publication preparation. This document does not submit or publish the app.

## Store identity

- App name: RublePlan
- Android application ID: `com.rubleplan.app`
- Release version currently configured in Gradle: `1.0.0` (version code `1`)
- Product category suggestion: Finance
- Supported interface languages: Russian (`ru-RU`) and English (`en-IN`)
- Primary currency: Russian rubles (₽)
- Product model: offline-first, local-only personal finance and household budgeting
- Monetisation: none implemented in V1

## English (en-IN)

### Short description

Track income, expenses, monthly budgets, recurring payments and savings goals offline.

### Full description

RublePlan helps you organise everyday finances and household plans in Russian rubles. Record income and expenses, see your monthly balance, set category budgets, keep recurring payments on schedule and track progress towards savings goals.

**Manage everyday money**
- Record income and expenses with a description, amount, category and date.
- Review your current balance and recent transactions.
- Navigate between months to review your ledger.

**Plan ahead**
- Set monthly limits for spending categories and monitor spent and remaining amounts.
- Create weekly, monthly or yearly recurring payment schedules and mark payments as paid.
- Create savings goals, follow progress and add contributions.

**Private by design**
- Financial records are stored locally on your device.
- V1 does not require an account, bank connection or internet permission.
- No advertising, analytics SDK or cloud synchronisation is included.
- Amounts are stored as integer kopecks for reliable financial calculations.

RublePlan is a personal organisation tool. It does not connect to banks, initiate payments, provide investment recommendations or replace professional financial advice.

Your records are local to the app. Uninstalling the app or clearing its storage may permanently remove locally stored records. Keep your device and app data safe.

## Русский (ru-RU)

### Краткое описание

Учитывайте доходы и расходы, планируйте бюджет, платежи и накопления — без интернета.

### Полное описание

RublePlan помогает вести личные и семейные финансы в российских рублях. Записывайте доходы и расходы, следите за балансом, устанавливайте месячные лимиты по категориям, планируйте регулярные платежи и отслеживайте накопления.

**Контроль повседневных финансов**
- Добавляйте доходы и расходы с описанием, суммой, категорией и датой.
- Просматривайте текущий баланс и последние операции.
- Переключайтесь между месяцами и просматривайте историю операций.

**Планирование**
- Устанавливайте месячные лимиты по категориям и контролируйте потраченные и оставшиеся суммы.
- Создавайте еженедельные, ежемесячные и ежегодные регулярные платежи и отмечайте их оплаченными.
- Создавайте цели накопления, отслеживайте прогресс и добавляйте взносы.

**Конфиденциальность**
- Финансовые записи хранятся локально на устройстве.
- Для работы V1 не нужны аккаунт, подключение к банку или разрешение на доступ в интернет.
- В приложении нет рекламы, аналитических SDK и облачной синхронизации.
- Денежные суммы хранятся в целых копейках для надёжных расчётов.

RublePlan — инструмент для личного учёта и планирования. Приложение не подключается к банкам, не выполняет платежи, не даёт инвестиционных рекомендаций и не заменяет консультацию финансового специалиста.

Записи хранятся локально в приложении. Удаление приложения или очистка его данных может привести к безвозвратной потере записей. Берегите устройство и данные приложения.

## Publication asset and metadata checklist

- [ ] Confirm final store title, category and content rating in the RuStore console.
- [ ] Confirm RuStore's current description, icon, screenshot and graphic asset dimensions before preparing final uploads.
- [ ] Capture genuine app screenshots from the final release build; do not use mock UI or claim unimplemented features.
- [ ] Review the final Russian and English copy in the store console for formatting and character limits.
- [ ] Add a public privacy-policy URL only if the store submission process requires one; do not invent a URL.
- [ ] Confirm the final APK artifact, package ID, version code/name and signing certificate fingerprint.
- [ ] Perform the publisher's final release review and explicitly authorise submission.

## V1 scope boundary

Not included in this V1 listing: multiple wallets, financial reports/trends, data export/import, bank integrations, payment initiation, cloud sync, accounts, ads or analytics. Do not advertise these as available features.
