# RuStore listing preparation — RublePlan V1

Status: publication-preparation draft. This document does not submit or publish the app.

## Store identity

- App name: RublePlan
- Android application ID: `com.rubleplan.app`
- Release version configured in Gradle: `1.0.0` (version code `1`)
- Suggested category: Finance
- Interface languages: Russian (`ru-RU`) and English (`en-IN`)
- Primary currency: Russian rubles (₽)
- Product model: offline-first, local-only personal finance and household budgeting
- Monetisation: none implemented in V1

## English (en-IN)

### Short description

Track income, expenses, budgets, payments and savings offline.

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

Доходы, расходы, бюджеты, платежи и накопления офлайн.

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

## Verified RuStore publication requirements

Checked against the official RuStore publication guidance on 8 December 2026:

- App name: maximum 30 characters.
- Short description: maximum 80 characters.
- Full description: maximum 4,000 characters (prepare the opening 2,000 characters to work as a useful collapsed preview).
- At least one developer contact method is required: email, VK group or website.
- Mobile app screenshots are mandatory: at least 3 phone screenshots.
- Optional tablet screenshots can be supplied separately; at least 3 are required for each device type for which screenshots are uploaded.
- Mobile icon: PNG or JPG, 512 × 512 px, maximum 3 MB, with the background filled to all edges.
- Phone screenshots: PNG or JPG, maximum 3 MB each, maximum 2160 × 3840 px; recommended 16:9 aspect ratio.
- Tablet screenshots: PNG or JPG, maximum 5 MB each.
- APK upload: digitally signed, unique package name, configured build, maximum 5 GB. Subsequent versions must retain the same package and signing identity and use a higher version number.
- RuStore accepts APK and AAB. This V1 pipeline currently produces a signed APK; no AAB deliverable is claimed.
- The app's current name, package, min SDK and version are sourced from the Android project, not manually invented for the listing.

Official references:
- RuStore publication requirements: https://www.rustore.ru/help/en/developers/publishing-and-verifying-apps/app-publication
- RuStore APK/AAB signing: https://www.rustore.ru/help/en/developers/publishing-and-verifying-apps/app-publication/apk-signature

## Publication asset and metadata checklist

- [x] Create and commit `branding/rubleplan-store-icon-512.png` (512 × 512 PNG, full-bleed background, under 3 MB); retain `branding/rubleplan-logo.svg` as the editable master.
- [ ] Capture at least 3 genuine phone screenshots from the final release app; do not use mock UI or claim unimplemented features.
- [ ] Decide whether separate tablet screenshots are worthwhile; if supplied, prepare at least 3.
- [ ] Confirm final store title, category, age rating and up to 5 optional search tags in RuStore Console.
- [ ] Check the short descriptions and full descriptions against the character limits above.
- [ ] Supply at least one publisher contact method in the store console.
- [ ] Provide a public privacy-policy URL only if required by the store process; do not invent a URL.
- [ ] Confirm the final APK artifact, package ID, version code/name and signing certificate fingerprint.
- [ ] Review the final store listing and explicitly authorise submission.

## Android developer verification readiness

Google's Android developer-verification rollout is separate from RuStore's app-moderation process. Google's published December 2026 guidance says the rollout expands globally during 2027, including installation sources beyond the initial participating stores. Before broad distribution, confirm the developer identity and register package `com.rubleplan.app` through the appropriate Android Developer Console process if required for the intended distribution. This is a future distribution-readiness check, not a claim that RuStore moderation has completed.

Official guidance: https://developer.android.com/developer-verification

## V1 scope boundary

Not included in this V1 listing: multiple wallets, financial reports/trends, data export/import, bank integrations, payment initiation, cloud sync, accounts, ads or analytics. Do not advertise these as available features.
