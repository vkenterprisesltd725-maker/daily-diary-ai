# Daily Diary AI — Full-Stack Workspace

## Structure
- `apps/api` — Fastify + Prisma PostgreSQL + Redis Backend API (Mail OTP, Google OIDC, Rotating Refresh Tokens, Zero-Knowledge Vault Headers, Feedback/Bug Reports, Admin RBAC+MFA APIs)
- `apps/admin` — Next.js App Router Web Admin Panel
- `apps/android` — Kotlin + Jetpack Compose Android App (`:core:ai` Offline Bundled Gemma 3 1B via LiteRT-LM + `:gemma_model_pack` Play Asset Delivery + SQLCipher + Own GDrive Sync + WhatsApp Birthday Wish)
- `infra/oci` — Oracle Cloud Infrastructure Always-Free Docker Compose, Caddy TLS 1.3, Encrypted Object Storage Backup Script & Setup Runbook
- `docs/` — Architecture, UI Design, Tracklist, Journey Log, Offline Gemma Report
- `CONTEXT_LOG.md` — Cross-model context & chronological command ledger

## Local Testing (Zero Docker Required)
1. **API Tests:** `npm run test:api`
2. **Start Seeded Dev API:** `npm run dev:api` (listens on `http://127.0.0.1:4000`)
3. **Start Admin Panel:** `npm run dev:admin` (opens `http://127.0.0.1:3001` — click *Dev Mode: Auto-Connect Local Seeded API*)

## Building the Android APK / AAB
Requires **JDK 17+** and **Android SDK (API 35)** locally, OR push to GitHub to run `.github/workflows/ci-and-apk.yml` automatically:
1. Place `gemma3-1b-it-int4.litertlm` in `apps/android/gemma_model_pack/src/main/assets/`.
2. Paste verbatim Gemma Terms into `apps/android/core/ai/src/main/assets/GEMMA_TERMS_OF_USE.txt`.
3. Run `gradle :core:ai:test :app:assembleDebug` inside `apps/android/` (or `./gradlew` once initialized in Android Studio).

## Deploying to Oracle Cloud (OCI Always Free)
Follow `infra/oci/OCI-SETUP-RUNBOOK.md` and `apps/api/prisma/migrations/0001_init/migration.sql`.
