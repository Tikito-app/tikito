# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What is Tikito

Self-hosted personal finance tracker. Users import bank/brokerage transactions, track securities (stocks, ETFs, crypto), visualise portfolio growth, and manage loans.

Three sub-projects:
- `tikito-backend/` — Spring Boot 4.0.6, Java 25, MariaDB
- `tikito-ui/` — Angular 22 (standalone components)
- `tikito-test/` — Playwright E2E tests

## Commands

### Backend (`tikito-backend/`)

```bash
# Local development — copy and fill in credentials first
cp src/main/resources/application-local.yaml.example src/main/resources/application-local.yaml

mvn spring-boot:run -Dspring-boot.run.profiles=local   # run with local profile
mvn test                                                # all tests (needs Docker for Testcontainers)
mvn test -Dtest=SecurityHoldingServiceTest              # single test class
mvn test -Dtest=SecurityHoldingServiceTest#methodName   # single test method
mvn package -DskipTests                                 # build JAR
```

### Frontend (`tikito-ui/`)

```bash
npm install
npm start          # dev server at http://localhost:4200 (expects backend at localhost:8080)
npm test           # Karma/Jasmine unit tests
npm run build      # production build
```

### E2E (`tikito-test/`)

```bash
npm install
npx playwright test           # all E2E tests (needs full stack running)
npx playwright test --ui      # interactive UI mode
```

### Full stack via Docker

```bash
cp example.env .env   # fill in values
docker compose up
```

## Backend Architecture

### Layered structure

```
controller/   →   service/   →   repository/   →   entity/
                  (+ dto/)
```

- `controller/request/` — request body POJOs
- `dto/` — response DTOs, grouped by domain (`money/`, `security/`, `loan/`, `export/`)
- `entity/` — JPA entities, grouped by domain (`money/`, `security/`, `loan/`)
- `exception/` — custom exceptions; `TikitoControllerAdvice` maps them to HTTP responses

### Authentication

`AuthorizationFilter` reads a JWT from either the `Authorization: Bearer` header or the `jwt` cookie. The JWT is signed with `tikito.api-key` from `TikitoProperties`. After validation, it populates Spring Security's context with an `AuthUser` object. The `@AuthUser` method parameter annotation (resolved by `AuthUserResolver`) injects the current user into controller methods.

User sessions are stored in two cookies: `jwt` (the token) and `logged-in-user` (serialised user JSON). Both expire after 7 days.

Public endpoints: `/api/user/register`, `/api/user/login`, `/api/user/initial-installation`.

### In-memory cache (`CacheService`)

Holds securities, ISINs, currency exchange-rate history, and a `firstEverUser` flag. **Static methods** are used for reads; **instance methods** (`refreshSecurities()`, `refreshCurrencies()`, `refreshFirstEverUser()`) reload from the DB. Any service that mutates securities, prices, or users must call the relevant refresh after saving. Integration tests call these in `@BeforeEach`/`@AfterEach`.

### Async job system

Long-running calculations are queued as `Job` entities (persisted in DB) and processed by `JobExecutor`. `JobType` enumerates all job kinds. `JobProcessor` implementations declare `canProcess(Job)` and `process(Job)`. `JobFactoryService` creates and persists jobs. `UpdaterService` schedules nightly cron jobs (2 am currencies, 3 am securities/money recalculations).

### Security domain (`Security` / `Isin`)

Both stocks, ETFs, crypto, and fiat currencies are modelled as `Security` with a `SecurityType` discriminator. ISINs are time-ranged (`Isin` has start/end dates) because symbols can change; `IsinHelper.isValid()` checks date validity. Historical prices live in `SecurityPrice`.

### Import pipeline

`service/importer/money/` — bank importers: ABN AMRO (Excel + MT940), ING (Excel), Bunq (CSV), Bitvavo (CSV), and a generic custom-header CSV. `service/importer/security/` — brokerage importers: DeGiro (account + transactions CSV), EODHD, Yahoo, and a custom CSV. After raw import, enrichers in `service/money/enricher/` normalise currency, date, and transaction metadata.

### MT940 parser

`service/MT940/` contains a full MT940 bank-statement parser used by the ABN AMRO importer. Each `MT940Line*` class handles a specific field tag.

## Frontend Architecture

### Module layout

```
src/app/
  api/          # one *Api service class per domain (AccountApi, MoneyApi, SecurityApi, …)
  service/      # shared services (AuthService, HttpService, CacheService, EnvService, …)
  dto/          # TypeScript interfaces/classes mirroring backend DTOs
  components/   # shared UI components (paginator, charts, …)
  account/      # account CRUD + file import UI
  money/        # transaction list + grouping
  security/     # holdings list + overview charts
  loan/         # mortgage/loan CRUD
  admin/        # admin panel (users, securities, export/import, jobs, logs)
  user/         # login, register, logout
  overview/     # dashboard
```

### Key patterns

**Startup sequence**: `AuthService` constructor calls `initialiseUserSession()`, which checks for a valid JWT cookie; if found it calls `CacheService.init()` (loads currencies and accounts) and then emits on `systemReadySubject$`. Components hook into this via `authService.onSystemReady(() => { … })` in `ngAfterViewInit` — do not fetch data before this fires.

**HTTP layer**: All API calls go through `HttpService`, which prepends `EnvService.TIKITO_API_HOSTNAME` to relative URLs and injects the JWT as a `Bearer` header. In production, the hostname is injected by nginx at startup from the `TIKITO_API_HOSTNAME` env var into `window.__env`; in dev it falls back to `http://localhost:8080` (see `environment.ts`).

**i18n**: `@ngx-translate/core`. Error keys from the backend are surfaced via `exception.<key>` translation entries and displayed with `DialogService.snackbar()`.

**CacheService (frontend)**: Static arrays/maps holding accounts and currencies. Loaded once at startup. Read via `CacheService.getAccountById()`, `CacheService.getCurrencyById()`, etc.

## Testing

### Backend unit tests

Extend `BaseTest` (no Spring context, fast). Use `@ExtendWith(MockitoExtension.class)` or plain instantiation.

### Backend integration tests

Extend `BaseIntegrationTest` (imports `TestcontainersConfiguration` which spins up a MariaDB container). Test data is wiped and cache is refreshed in `@BeforeEach`/`@AfterEach`. `withDefaultData()` seeds a user, accounts, and currencies. `loginWithDefaultUser()` sets the security context for the current test.

### Backend Cucumber/BDD tests

Feature files live in `src/test/resources/features/`. Step definitions are in `src/test/java/org/tikito/cucumber/`. Run via `RunCucumberTest`. These are integration tests (also use Testcontainers).

### Playwright E2E

Located in `tikito-test/`. Requires the full stack (UI at `http://localhost:4200`, backend at its configured port). Run in serial (`fullyParallel: false`).


## Functionality

### Money exchange rate
The exchange rate is set per transaction and in the transaction it is stored in its original currency
The holding value and the aggregated value on a specific date is not in the original currency, but in euros.
The ui then could transform the actual value to the then applicable currency set by the user.

### Security holding
A security holding is stored twice. 
Once with an account id and once without.
The security holding without an account, is the aggregated amount of securities for all accounts.
### Security performance
`HistoricalSecurityHoldingValue` is stored per day, per holding. Besides the cumulative totals it stores the per-day `netCashFlow` (money bought/sold) and `dailyProfit` (change of the worth without that cash flow). Any period or filter can therefore be calculated: the aggregated values are summed on request (`POST /api/security/holding/historical-values/aggregated`, nothing is persisted), and the UI calculates the time weighted return from them (`SecurityUtil.getTimeWeightedReturns`).
Security amounts are fractional (crypto, fractional shares).
