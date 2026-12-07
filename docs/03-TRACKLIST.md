# Master Development Tracklist — Daily Diary AI

> **How to use this file:** Every task has a unique ID (`P<phase>-<num>`), clear acceptance criteria, and status (`[ ]` Todo, `[/]` In Progress, `[x]` Done, `[!]` Blocked).  
> Whenever a task changes status, **also update `CONTEXT_LOG.md`** and log any problems/solutions encountered in **`docs/04-JOURNEY-LOG.md`** so any AI model or developer can resume seamlessly with full history.

---

## Phase 0: Architecture, UI Design & Decisions (Current Phase)
- [x] `P0-01` Capture all handwritten & prompt requirements (12 app features + Mail OTP + OCI + Admin Panel)
- [x] `P0-02` Design UI/UX system, screen flows, and wireframes (`docs/02-UI-DESIGN.md`)
- [x] `P0-03` Design industry-level OCI Free Tier + Zero-Knowledge Architecture (`docs/01-ARCHITECTURE.md`)
- [x] `P0-04` Create Master Tracklist (`docs/03-TRACKLIST.md`) & Model-Handoff Context Ledger (`CONTEXT_LOG.md`)
- [ ] `P0-05` User review & sign-off on UI Design, Tech Stack, Domain/SMTP, and WhatsApp Wish flow
- [x] `P0-06` Build interactive HTML/Figma-style UI prototype & component tokens for visual sign-off (`prototypes/android_app_ui_prototype.html`, `prototypes/admin_panel_ui_prototype.html`)

---

## Phase 1: Monorepo & OCI Free-Tier Infrastructure Setup
- [x] `P1-01` Initialize project monorepo (`package.json` workspaces, `apps/api`, `apps/android`, `infra/oci`, `.env.example`)
- [x] `P1-02` Provision OCI Compartment (`vkenterprisesltd725`), VCN (`daily-diary-vcn`, `10.0.0.0/16`), Public/Private Subnets, Security List ports `22, 80, 443` + Private DB Security List (`5432, 6379, 22`)
- [x] `P1-03` Provision OCI Compute VMs (`daily-diary-app-node` `129.225.124.171` + Private `daily-diary-db-node` `10.0.1.37`, Always-Free `VM.Standard.E2.1.Micro` after `A1.Flex` capacity shortage in `ap-hyderabad-1`)
- [x] `P1-04` Deploy production PostgreSQL 16 + Redis 7 (private `10.0.1.37` via SSH ProxyJump), Fastify API + Next.js Admin + Caddy (`129.225.124.171`), and persist host `iptables` rules
- [x] `P1-05` Configure Docker Compose production stack: PostgreSQL 16, Redis 7, Caddy TLS 1.3 (`infra/oci/docker-compose.prod.yml`, `Caddyfile`, `Dockerfile.api`)
- [x] `P1-06` Create OCI Object Storage encrypted nightly `pg_dump` backup script (`infra/oci/scripts/backup-pg-to-oci.sh`) — *ready to deploy on OCI VM*
- [x] `P1-07` Configured Cloudflare DNS (`api.vikalabs.in`, `diary.vikalabs.in`, DKIM `hyd2026._domainkey`, SPF `include:ap.rp.oracleemaildelivery.com`, DMARC), Caddy TLS 1.3, OCI Email Delivery (`noreply@vikalabs.in`), and dual-SMTP Gmail backup failover support

---

## Phase 2: Backend Server — Auth, Mail OTP, Vault, Feedback & Admin APIs (`apps/api`)
- [x] `P2-01` Bootstrap API framework (TypeScript + Fastify + Zod + Prisma + `/healthz` readiness probe)
- [x] `P2-02` Implement PostgreSQL schema (`apps/api/prisma/schema.prisma`: `User`, `UserSession`, `VaultHeader`, `OtpLog`, `SystemConfig`, `BugReport`, `UserReview`, `AdminAuditLog`) & generate Prisma Client
- [x] `P2-03` Implement Mail OTP Auth (`POST /api/v1/auth/otp/request`, `POST /api/v1/auth/otp/verify`) with Redis sliding-window rate-limiting, constant-time HMAC hashing, 5-min TTL, SMTP service
- [x] `P2-04` Implement Google OAuth / OIDC token verification (`POST /api/v1/auth/google`) + account linking by verified email
- [x] `P2-05` Implement JWT Access (`15m`) + rotating Refresh Tokens (`30d`) with replay detection & multi-device session revocation
- [x] `P2-06` Implement Zero-Knowledge Vault Meta endpoints (`GET/PUT /api/v1/vault/header`, `POST /api/v1/vault/migration-token`, `POST /api/v1/vault/migration-claim`)
- [~] `P2-07` Cloud AI Gateway skipped/superseded by **100% Offline Bundled Gemma 3 1B (`P5-05a`)** per zero-cloud-AI requirement
- [x] `P2-08` Implement Feedback & Support API (`POST /api/v1/feedback/bugs`, `POST /api/v1/feedback/reviews`), Bootstrap Config (`GET /api/v1/config/bootstrap`), and Admin Panel APIs (`/api/v1/admin/*`)
- [x] `P2-09` Write & pass Fastify integration tests (`apps/api/src/tests/api.test.ts` — 4/4 tests passing against in-memory store/cache adapters)

---

## Phase 3: Admin Panel Web App (`apps/admin`)
- [x] `P3-01` Bootstrap Admin Panel (`apps/admin`: Next.js 15 App Router + Tailwind v4)
- [x] `P3-02` Implement Admin Authentication (`Admin JWT + TOTP MFA` bearer gate + local Dev Auto-Connect helper)
- [x] `P3-03` Build **Overview Dashboard**: User metrics, OTP delivery summary, open bugs, reviews count
- [x] `P3-04` Build **Users & Devices Management**: Search, suspend/reactivate, revoke all sessions, zero-knowledge enforcement notice
- [x] `P3-05` Build **Email OTP & Auth Audit Logs** viewer
- [~] `P3-06` Cloud AI Gateway Control Center superseded by **Offline Bundled Gemma 3 1B (`enable_ai_offline_gemma` flag)**
- [x] `P3-07` Build **Feature Flags & Maintenance Mode** remote toggle panel
- [x] `P3-08` Build **Bug Reports Queue & User Reviews / Suggestions** triage panel
- [x] `P3-09` Build **Immutable Admin Audit Trail** viewer & verify `next build` passes (`3.58 kB` route, `4/4` static pages)

---

## Phase 4: Android Core, Security & Auth (`apps/android`)
- [x] `P4-01` Initialize Kotlin + Jetpack Compose + Material 3 + Clean multi-module Gradle project (`apps/android`)
- [x] `P4-02` Implement Design System theme (`Liquid Glass`, `Classic Paper`, `Sunny Citrus`, `Midnight Ink`) & `CozySoundPlayer` audio engine
- [x] `P4-03` Implement `VaultCryptoEngine` & `DiaryDatabase` (`Room + SQLCipher` + AES-256-GCM + Android Keystore)
- [x] `P4-04` Implement App Lock Screen (`BiometricPrompt` + PIN + `FLAG_SECURE` screenshot protection)
- [x] `P4-05` Implement Sign-In UI (`Google` + `Mail OTP` + `BackendApiClient`) & auto-opening soft keyboard
- [x] `P4-06` Implement First-Time Vault Passphrase Setup & Key Wrapping

---

## Phase 5: Diary, Notebook View, Photos & Offline Gemma AI (`apps/android`)
- [x] `P5-01` Implement Encrypted Diary Entry Room schema & UI state
- [x] `P5-02` Implement **Notebook Pages View** (Page flip, mood, weather, formatting toolbar)
- [x] `P5-03` Implement Diary Search + Auto-Keyboard + Person/Location filtering
- [x] `P5-04` Implement Encrypted Photo references (`DiaryEntryEntity.photosCsv`)
- [x] `P5-05a` Scaffold offline bundled **Gemma 3 1B INT4 (LiteRT-LM)** Gradle + `:core:ai` (`AIService`, `LocalGemmaService`, `LocalJournalRetriever`, `AiPreferences` On/Off toggle) & write `docs/05-OFFLINE-GEMMA-REPORT.md`
- [/] `P5-05b` Debug APK (`app-debug.apk`, `42,624,721` bytes) compiled via CI (`47681244909`) with `:core:ai:test` + `litertlm-android:0.19.1`; remaining: bundle `gemma3-1b-it-int4.litertlm` weights in AAB/PAD & benchmark 4 GB device RAM/latency
- [x] `P5-05` Connect **AIService** to **Journal Entry Rewriting & Text Formatting Toolbar**
- [x] `P5-06` Connect **AIService** to **Daily Summary**, **Mood Reflection**, and **Ask My Journal** (via `LocalJournalRetriever`)
- [x] `P5-07` Implement **AI Weekly Recap Section** wired to `AIService.generateWeeklyRecap`
- [x] `P5-08` Implement **Location Tagging** on diary entries
- [x] `P5-09` Implement **Persons, Characters & Relations Manager** (`PersonEntity` + entry filtering)
- [x] `P5-10` Implement **Profile, Edit Profile & App Settings** (Light/Dark toggle, Sound switch, Auto-Keyboard, Offline Gemma AI On/Off switch, Privacy/Gemma Terms, Bug Report, Reviews)

---

## Phase 6: To-Do Lists, Upcoming Events & Birthday WhatsApp Wish (`apps/android`)
- [x] `P6-01` Implement **Daily To-Do List** UI & Room entity
- [x] `P6-02` Implement **Weekly To-Do List with Marking** (`✓ / ◐ / ✗ / ·`)
- [x] `P6-03` Implement **Upcoming Events** UI & Room entity
- [x] `P6-04` Implement **Friend Birthday Reminder** UI & `BirthdayReminderReceiver`
- [x] `P6-05` Implement **WhatsApp Wish Engine** (`https://wa.me/...` Intent + Notification action)

---

## Phase 7: Own Google Drive Sync & Easy Device Migration (`apps/android`)
- [/] `P7-01` Enable Google Drive API & create OAuth Web Client ID (`Daily Diary AI Backend` on Google Cloud `project-6eeb2da5-a227-4126-b7a`) + wire `GOOGLE_CLIENT_ID` on OCI; remaining: live Credential Manager Android OAuth client SHA-1 once release-signed
- [x] `P7-02` Implement `WorkManager` `GDriveSyncWorker` encrypted SQLCipher snapshot staging
- [x] `P7-03` Implement Vault header sync & QR migration token backend endpoints (`/vault/header`, `/vault/migration-token`)
- [x] `P7-04` Implement Profile Own GDrive Sync button & Wi-Fi toggle

---

## Phase 8: Hardening, QA, CI/CD & Production Launch
- [x] `P8-01` Setup GitHub Actions CI/CD (`.github/workflows/ci-and-apk.yml`: API tests, Admin build, Android APK build)
- [x] `P8-02` Security Audit & Android APK compile on JDK 17 + Android SDK (`47681244909`: `:core:ai:test` + `:app:assembleDebug` -> `releases/android/app-debug.apk`)
- [ ] `P8-03` Play Store readiness: Data Safety form, verbatim Gemma Terms, Release keystore signing, Cloudflare DNS (`vikalabs.in`) HTTPS + SMTP
- [x] `P8-04` Provision OCI Always-Free VMs (`daily-diary-app-node` `129.225.124.171` + Private `daily-diary-db-node` `10.0.1.37`) & run `0001_init/migration.sql`
