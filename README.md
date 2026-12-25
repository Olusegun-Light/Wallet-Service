# wallet-service

A customer wallet in front of a double-entry ledger — Java 25, Spring Boot 4.2, PostgreSQL, RabbitMQ, Redis.
Customers sign up (password or Google), top up by card through Flutterwave, send money to each other
within KYC tier limits, and get notified when money lands. Every kobo lives in
[ledger-service](https://github.com/Olusegun-Light/Ledger-service); this service owns users, rules and integrations.
Project 2 of 4 in a mini fintech backend.

## Architecture

```mermaid
flowchart LR
    Client -->|JWT, REST /api/v1| API
    Browser -->|Sign in with Google| API
    Flutterwave -->|webhook charge.completed| API
    subgraph wallet-service
        API[Controllers] --> Services
        Services --> Ports["LedgerGateway / PaymentProvider ports"]
        Services --> Outbox[(outbox_events)]
        Relay[Outbox relay + scheduled jobs] --> Outbox
    end
    Ports -->|HTTP + Idempotency-Key| Ledger[ledger-service]
    Ports -->|HTTP| Flutterwave
    Services --> DB[(PostgreSQL)]
    Relay -->|publish, confirms| Rabbit[(RabbitMQ)]
    Rabbit -->|payment.credited| Notifications[Notification consumer]
    Services --> Redis[(Redis: throttle, rate limits, locks, cache)]
```

Ports and adapters: services depend on `LedgerGateway` and `PaymentProvider` interfaces;
`RestLedgerGateway` and `FlutterwaveClient` are the adapters, and in-memory fakes replace them in tests.

## How a card top-up works

```mermaid
sequenceDiagram
    actor C as Customer
    participant W as wallet-service
    participant F as Flutterwave
    participant L as ledger-service
    participant R as RabbitMQ

    C->>W: POST /payments {amount}
    W->>F: create checkout (tx_ref)
    W-->>C: checkout link
    C->>F: pays by card
    F->>W: webhook charge.completed (verif-hash)
    W->>F: verify tx_ref (never trust the webhook body)
    W->>W: SUCCESSFUL + outbox rows (same transaction)
    W->>L: deposit, Idempotency-Key payment:<ref>
    W->>R: payment.credited (publisher confirm)
    R->>W: consumer stores notification (idempotent by messageId)
    Note over W,F: If the webhook never comes: /verify or the reconciliation job settles it
```

## Run it

Requires Docker, and [ledger-service](https://github.com/Olusegun-Light/Ledger-service) running on port 8080
(`docker compose --profile app up -d` in its folder).
Create `.env` in this folder (git-ignored) with:

| Variable | Used for |
|---|---|
| `FLUTTERWAVE_SECRET_KEY` | Flutterwave test-mode API calls |
| `FLUTTERWAVE_WEBHOOK_HASH` | Verifying `verif-hash` on webhooks |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Sign in with Google (the app won't start without a client id) |
| `WALLET_JWT_SECRET` | Signing access tokens in the container (`prod` profile); 32+ characters |

**Everything in containers:**
```bash
docker compose --profile app up -d --build
open http://localhost:8081/swagger-ui.html
```

**Development** (infrastructure in Docker, app from Maven, `dev` profile):
```bash
docker compose up -d          # Postgres :5435, RabbitMQ :5673 (UI :15673), Redis :6380
./mvnw spring-boot:run
```

**Tests:** `./mvnw clean test` — 208 tests; integration tests start Postgres, RabbitMQ and Redis
with Testcontainers.

## API (highlights)

| Method | Path | |
|---|---|---|
| POST | `/api/v1/users` | sign up (opens a ledger wallet) |
| POST | `/api/v1/auth/login` · `/refresh` · `/logout` | JWT + rotating refresh tokens |
| GET | `/oauth2/authorization/google` → POST `/api/v1/auth/google/exchange` | sign in with Google |
| GET | `/api/v1/me/balance` · `/me/limits` · `/me/notifications` | the customer's own data |
| POST | `/api/v1/transfers` | send money — requires `Idempotency-Key` |
| POST | `/api/v1/payments` · `/payments/{id}/verify` | card top-up via Flutterwave |
| POST | `/api/v1/webhooks/flutterwave` | Flutterwave `charge.completed` (verif-hash) |
| GET | `/api/v1/banks` | Nigerian banks (cached 24h) |
| POST | `/api/v1/admin/tier-requests/{id}/approve` | KYC upgrade, maker-checker |
| POST | `/api/v1/admin/payments/{id}/reconcile` | support: settle a payment now |

Errors are RFC 9457 `application/problem+json` with a stable `code`.

## When a dependency is down

| Down | What the user sees | How it recovers |
|---|---|---|
| **ledger-service** | 503 + `Retry-After` on balance and transfers; signup still succeeds | Wallet opened later by the outbox (`user.open-wallet`); payment credits retried by the outbox relay with backoff; transfers resume from their PENDING reservation on retry |
| **Flutterwave** | 503 when starting a payment; bank list still served from cache | Webhooks are retried by Flutterwave; the reconciliation job (every 10 min, last 24h) settles anything still unsettled |
| **RabbitMQ** | Nothing visible — payments still credit | Notifications are delayed, not lost: `payment.publish-credited` stays PENDING in the outbox until the broker confirms |
| **Redis** | Logins work; rate limits off; Google sign-in fails | Login throttle and rate limiter fail open; scheduled jobs run without the lock (all are idempotent); OIDC one-time codes fail closed; bank list fetched uncached |
| **PostgreSQL** | Everything fails | It's the source of truth for users and payments — no partial service is safer than inconsistent data |

## Design decisions

| Decision | Why | Proven by |
|---|---|---|
| Ledger is the only place money lives | One source of truth; wallet never stores balances | `BalanceTest` |
| Idempotency keys, namespaced per sender and hashed to the ledger's 64-char limit | A retried transfer or top-up moves money once | `TransferTest.retryingWithTheSameKeySendsTheMoneyOnce`, `TransferTest.aUuidIdempotencyKeyWorks` |
| PENDING transfer reserved under a per-sender row lock before calling the ledger | Parallel transfers can't exceed the daily limit | `TransferReservationTest.parallelTransfersCannotTogetherExceedTheDailyLimit` |
| Payment state machine + `@Version` | Late success after expiry/cancel is honoured; no double transitions | `PaymentCheckoutTest.aCancelledPaymentIsStillCheckedBecauseTheMoneyMayHaveArrived` |
| Never trust the webhook body — re-query the provider | A forged or replayed webhook can't credit money | `FlutterwaveWebhookTest.theWebhookIsNotTrustedOnItsOwnTheProviderIsAskedAgain` |
| Credit once: ledger deposit key `payment:<reference>` | Webhook, verify and reconciliation can all race safely | `FlutterwaveWebhookTest.duplicateWebhooksCreditOnce` |
| Transactional outbox, `FOR UPDATE SKIP LOCKED`, leases, exponential backoff, DEAD | Side effects survive crashes and outages; scales across instances | `OutboxTest.aPaymentConfirmedWhileTheLedgerWasDownIsCreditedWithoutAnyoneAsking` |
| Publisher confirms + `mandatory`; idempotent consumer; DLQ | Events are neither lost nor processed twice | `PaymentNotificationTest.aMessageDeliveredTwiceIsRecordedOnce`, `…EndsUpInTheDeadLetterQueue` |
| Refresh-token rotation with reuse detection | A stolen refresh token burns its whole family | `RefreshTokenTest.reusingAnOldRefreshTokenRevokesTheWholeFamily` |
| 404 (not 403) for other customers' resources | No user enumeration | `UserAccessTest.someoneElsesIdLooksExactlyLikeAnIdThatDoesNotExist` |
| Maker-checker for tier upgrades | No single admin can raise a limit alone | `TierChangeRequestLockingTest.twoAdminsDecidingAtTheSameMomentCannotBothWin` |
| Login throttle (Lua `INCR`+`PEXPIRE`), fail open | Stops password guessing without making Redis a login dependency | `LoginThrottleTest`, `LoginThrottleFailOpenTest` |
| Redis job lock with owner token + Lua compare-and-delete | One instance per scheduled run; an overrunning job can't release another's lock | `JobLockTest.aJobThatOverstaysItsLockDoesNotDeleteTheNextOwnersLock` |
| Reconciliation job | No payment depends on the customer returning or a webhook arriving | `PaymentReconciliationTest.aPaymentNobodyVerifiedIsSettledAndCreditedByTheJob` |
| Google linking by `sub`, email only if `email_verified`; staff must use passwords | Prevents account takeover through social login | `GoogleSignInTest.anUnverifiedGoogleEmailIsRefused`, `…staffCannotSignInWithGoogle` |
| Cache only the bank list (JSON, 24h, immediate writes); never balances | Speed where staleness is harmless | `BankListTest` |

## What I'd improve next

- Map Flutterwave's response for a never-paid reference explicitly in the reconciler.
- A "set password" flow for Google-created accounts; MFA for staff.
- Shared test fixtures (`customer()`, `accessToken()` are repeated across test classes).
- Run wallet and ledger in one compose network instead of via `host.docker.internal`.

## Tech

Java 25 · Spring Boot 4.2 · Spring Security 7 (JWT resource server, OAuth2 client) · Spring Data JPA ·
PostgreSQL 18 · Flyway · RabbitMQ 4.2 (Spring AMQP) · Redis 8.6 (Spring Data Redis, Spring Cache) ·
RestClient · springdoc-openapi · JUnit 5 · AssertJ · Mockito · Awaitility · Testcontainers · Docker
