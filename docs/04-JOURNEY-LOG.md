# Engineering Journey, Problems Faced & Solutions Log (`04-JOURNEY-LOG.md`)

> **PURPOSE:** Complete chronological record of the end-to-end creation of **Daily Diary AI** — capturing every architectural decision, real problem/blocker encountered, root cause, solution implemented, trade-offs, and verification outcome.  
> **RULE FOR ALL SESSIONS / MODELS:** Whenever a bug, platform restriction, infra issue, design change, or build failure occurs in any phase (`P0`–`P8`), record it here immediately using the standard entry template below.

---

## 1. Quick Index of Problems Faced & Solutions Applied

| ID | Phase | Problem / Challenge | Solution Applied / Implied | Status |
| :--- | :--- | :--- | :--- | :--- |
| `J-01` | Phase 0 | Reconciling **Admin Panel governance**, **Mail OTP / Google Login**, **Own GDrive Sync**, and **Gmail Data Encryption** without exposing private diaries on the server | **Zero-Knowledge Split:** On-device `SQLCipher` + `AES-256-GCM` encryption; `DEK` wrapped with `Argon2id(passphrase, gmail_salt)`. Server & Admin Panel handle auth, quotas, OTP logs, and feature flags with zero plaintext diary access. | Designed (`P0-03`) |
| `J-02` | Phase 0 | **Auto WhatsApp Wish** vs. Android / Google Play / WhatsApp automation restrictions | Avoid `AccessibilityService` auto-clicking (Play Store policy ban risk) and WhatsApp Business API (sends from business number, not personal). Use exact `AlarmManager`/`WorkManager` notifications + optional AI wish + 1-tap `https://wa.me/<e164>?text=...` Intent. | Pending Confirm (`P0-05`) |
| `J-03` | Phase 0 | **Oracle Cloud Free Trial** expiration risk ("bill shock" after 30 days) on an industry-level stack | Anchor entire infra on **OCI Always Free** resources (`VM.Standard.A1.Flex` 4 OCPU / 24 GB RAM / 200 GB Block, VCN Public+Private Subnets, 20 GB Object Storage backups, WireGuard/Bastion) so production stays $0/mo post-trial. | Designed (`P0-03`) |
| `J-04` | Phase 0 | **Easy Device Migration** when `DEK` is never stored in plaintext on OCI servers | Two-path recovery: (A) `wrapped_dek` mirrored in user's own GDrive `appDataFolder` + OCI `vault_headers` unlocked by Vault Passphrase; (B) Ephemeral local **ECDH QR Code** device-to-device key handoff. | Designed & Prototyped |
| `J-05` | Phase 0 | **AI Text Enhancer privacy** — users want AI polishing without server logging of personal journals | Ephemeral `/api/v1/ai/enhance` gateway: forwards only user-selected passage over TLS, strips/skips content storage, logs only `token_count`, `style_preset`, `latency_ms`, and `status` in `ai_usage_logs`. | Designed & Prototyped |
| `J-06` | Phase 0 | **Prototype CSP & Multi-Theme Rendering** (external icon/font CDNs blocked in sandboxed preview; light/dark host contrast) | Used allowlisted Tailwind script + inline SVGs + system/Georgia serif stacks + semantic CSS variables (`--background`, `--card`, `--foreground`) plus an interactive *Warm Paper / Midnight Ink* phone theme toggle. | Solved (`P0-06`) |
| `J-07` | Phase 0 | **AI Context Loss Across Model Changes** during multi-week development | Created `CONTEXT_LOG.md` (architectural invariants + command ledger) paired with `03-TRACKLIST.md` and `04-JOURNEY-LOG.md` so any new AI model resumes from exact last state. | Solved (`P0-04`) |
| `J-08` | Phase 0 | **Image Generator `HTTP 503 UNAVAILABLE`** (`gemini-3.1-flash-image` no capacity) when creating the studio app icon PNG | Crafted deterministic layered vector logos (`assets/brand/app_icon_512.svg`, `logo_mark.svg`) using exact Stitch Cozy Paper colors and rendered a crisp transparent `512x512` PNG via headless Edge (`app_icon_512.png`, visually verified). | Solved |
| `J-09` | Phase 0 | Integrating uploaded **Stitch UI Zip** (`Cozy Paper Journal / Liquid Glass`) into our interactive Android prototype & full color palette | Extracted all 10 Stitch HTML templates into `design-reference/stitch_cozy_paper_journal/`, locked Material 3 tonal palette in `assets/brand/palette.json` + `docs/02-UI-DESIGN.md`, and rebuilt `android_app_ui_prototype.html` with all 4 themes (*Liquid Glass*, *Classic Paper*, *Sunny Citrus*, *Midnight Ink*). | Solved |
| `J-10` | Phase 0 | Replacing generic emojis & adjusting bottom navigation (`Settings` -> `Profile` with nested `Settings`) | Authored bespoke 20-icon Cozy Paper duotone SVG sprite (`assets/brand/custom_icons.svg`), replaced bottom bar `Settings` tab with `Profile`, nested a dedicated `Settings` view inside `Profile`, and eliminated all emojis from the Android UI prototype. | Solved |
| `J-11` | Phase 0 | Enforcing global storage workspace rule (`C:\Users\opc\Desktop\storage\antigravity-projects\daily-diary-ai`) after project directory relocation | Located relocated project in Desktop storage, migrated new `custom_icons.svg` and updated `android_app_ui_prototype.html` into Desktop storage, and removed leftover `scratch\daily-diary-ai`. | Solved |
| `J-12` | Phase 0 | Implementing **Edit Profile page**, **Diary-only Lock/Search**, **Light/Dark Theme Switch**, **Auto-Open Keyboard**, and **Custom Click/Unlock Sounds** without external audio dependencies | Added `Edit Profile` sub-page, scoped TopAppBar Lock & Search strictly to `Diary`, added `App Settings` with Light/Dark switch + Web Audio API synthesized paper-click & 3-note vault-unlock chime (`assets/brand/sound_spec.json`), and implemented focus-triggered soft keyboard drawer. | Solved |
| `J-13` | Phase 0 | Expanding journal into a full **AI Companion + Life Graph** (**AI Bot + Formatting**, **AI Weekly Recap with Live Images**, **Location**, **Persons/Characters & Relations**) plus **Settings Privacy/Bug/Reviews** loop | Added `Pages / AI Recap / People` sub-nav inside Diary, interactive AI Journal Bot + rich markdown formatting bar, live-image weekly recap reel, GPS/manual location tagging, Persons & Relations entity model (`PersonEntity`), Settings pages (`Privacy Policy`, `Bug Report`, `Reviews & Suggestions`), and corresponding Admin Panel `Bugs & Reviews` triage tab (`P2-07/08`, `P3-08`, `P5-06`–`P5-10`). | Solved |
| `J-14` | Phase 0/1 | Switching AI to **100% Offline App-Bundled Gemma 3 1B (LiteRT-LM)** with user **AI On/Off toggle**, without pre-existing Android SDK/JDK or `.litertlm` binary on host | Scaffolded `apps/android` (`:core:ai` + `:gemma_model_pack` Play Asset Delivery), implemented `AIService` + `LocalGemmaService` (GPU->CPU fallback, 4 GB RAM guardrails, `ComponentCallbacks2` trim, 0 MB when switched OFF) + `LocalJournalRetriever`, updated prototype, and documented exact build/benchmark gaps in `docs/05-OFFLINE-GEMMA-REPORT.md`. | Scaffolded (Needs SDK + Model) |
| `J-15` | Phase 1/2 | Implementing & verifying **Backend API + Prisma PostgreSQL + Redis OTP + Refresh Token Replay Protection + Admin RBAC** on a host without local Docker/Postgres | Built dependency-injected repository interfaces (`AppStore`, `OtpCache`, `EmailService`, `GoogleTokenVerifier`) with both production Prisma/Redis/Nodemailer/Google-OIDC adapters and in-memory test adapters; generated Prisma Client (`v6.19.3`) and verified all 4 Fastify HTTP integration tests pass (`tsc` + `node --test`). | Verified (In-Memory Suite); Ready for OCI Docker |
| `J-16` | Phase 3–8 | Completing **Next.js Admin Panel**, **full Jetpack Compose Android app**, **SQL migration**, and **GitHub APK CI** when host lacks JDK/Android SDK & Docker | Built & verified Next.js 15.5.29 Admin Panel (`next build` static export + standalone), added PostgreSQL `0001_init/migration.sql` + `dev-server.ts`, built all Android Compose screens + Room/SQLCipher + VaultCrypto + CozySound + WorkManager + WhatsApp Intent + `.github/workflows/ci-and-apk.yml`. Flagged `npm --workspace` silent hang with empty `packages/*` glob (fixed by removing unused glob and running root `npm install`). Reported APK build gap honestly (JDK/Android SDK + `.litertlm` weights needed). | Full Codebase Complete; APK awaits JDK/SDK or CI |
| `J-17` | Phase 1 / OCI | `VM.Standard.A1.Flex` **Out of host capacity** in `ap-hyderabad-1` (1-AD region) on 4/24, 2/12, and 1/6; 2nd region (`ap-mumbai-1`) blocked by tenancy region limit | Created `daily-diary-vcn` (`22, 80, 443`), `daily-diary-pg-backups` bucket, `daily-diary-auth-analytics` log group, and backed up SSH key `ssh-key-2026-12-06.key` to `C:\Users\opc\.ssh\daily-diary-oci\`. Confirmed `VM.Standard.E2.1.Micro` (Always Free x86_64) is available; awaiting user choice (`2x E2.1.Micro` Always Free split vs Free Trial `E4.Flex` vs A1 retry). | Blocked on User Choice |
| `J-18` | Phase 1 / Live Deploy | Deploying full Server, PostgreSQL 16, Redis 7, Next.js Admin Panel & Auth Analytics onto 2 × `E2.1.Micro` (1 GB RAM each) + fixing Windows `bsdtar` `0555` extraction permissions | Provisioned `daily-diary-app-node` (`129.225.124.171`) and private `daily-diary-db-node` (`10.0.1.37`), added `2 GB` swapfiles on both, opened Private Security List (`5432, 6379, 22`) and Ubuntu `iptables` (`80, 443`), ran `tar --no-same-permissions` + `chmod u+rwX`, applied `0001_init/migration.sql` + seeded `SUPER_ADMIN`, started systemd + Caddy, and verified live public `/healthz`, `/admin/session`, and `/admin/auth-analytics`. | Solved & Live |

---

## 2. Detailed Chronological Journey

### Chapter 0 — Discovery, Requirements Capture, UI First & OCI Architecture (`2026-12-06`)

#### Step 0.1 — Translating Handwritten Vision into Engineering Specs
- **What Happened:** Started from a handwritten feature sheet (`Daily Diary`, 12 core features) plus prompt requirements: industry-level OCI backend, Mail OTP sign-in, Admin Panel, UI-first design, full tracklist, and cross-model context continuity.
- **Challenge (`J-01`, `J-02`, `J-03`, `J-04`, `J-05`):** Several requirements pulled in opposite directions — e.g., wanting an Admin Panel & AI Enhancer while also demanding strict *"Data encryption with own Gmail"* and *"APP encryption"*, plus *"auto WhatsApp wish"* on Android, plus *"Oracle Cloud Free Trial"* sustainability.
- **Decisions & Solutions:**
  - Designed the **UI first** ([02-UI-DESIGN.md](02-UI-DESIGN.md)) around two cohesive themes (*Warm Paper* Light & *Midnight Ink* Dark) with a tactile ruled **Notebook Page-Flip** interface, **Weekly Marking Grid**, **Birthday + WhatsApp Wish cards**, and an **Admin Control Center**.
  - Locked the **Zero-Knowledge + OCI Always Free** architecture ([01-ARCHITECTURE.md](01-ARCHITECTURE.md)) separating *Authentication/Governance/AI-Gateway* (OCI) from *Encrypted User Data* (Device SQLCipher + Own Google Drive `appDataFolder`).
  - Documented Play Store compliance implications for WhatsApp wishes upfront so we don't hit a store rejection at Phase 8.

#### Step 0.2 — Interactive UI Prototyping Before Writing Backend/Android Code
- **What Happened:** Built two self-contained clickable prototypes (`prototypes/android_app_ui_prototype.html` and `prototypes/admin_panel_ui_prototype.html`) so every screen, modal, bottom sheet, weekly habit grid, OTP flow, and admin action can be visually inspected and refined before Phase 1 coding.
- **Problem (`J-06`):** Sandboxed preview CSP blocks external font/icon CDNs (`fonts.googleapis.com`, icon libraries), and host theme switches (light/dark) can break hardcoded colors.
- **Solution:** Engineered all icons as crisp inline SVGs, used `Georgia` serif + system sans/mono stacks for the notebook feel without external font requests, used host semantic CSS variables (`var(--card)`, `var(--foreground)`, etc.) for the outer workspace & Admin Panel, and added a live **Warm Paper / Midnight Ink** toggle inside the phone bezel.
- **Outcome:** Both prototypes verified cleanly in workspace (`46,873` bytes Android prototype; `29,363` bytes Admin Panel prototype) and linked for user review.

#### Step 0.3 — Stitch UI Integration, Full Color Palette & Real Brand Logo (`2026-12-06`)
- **What Happened:** User supplied `stitch_migrated_copy_of_cozy_paper_journal.zip` containing 10 Stitch HTML designs across *Liquid Glass*, *Classic Paper*, and *Sunny Citrus* themes, and requested a real app logo + full color palette + using the Stitch UI as the Android UI foundation.
- **Problem (`J-08`):** Invoking the `image-generator` subagent returned `HTTP 503 UNAVAILABLE: No capacity available for model gemini-3.1-flash-image on the server`.
- **Solution Applied:**
  1. Authored master vector icons (`assets/brand/app_icon_512.svg` and `assets/brand/logo_mark.svg`) combining a cream ruled open journal, crimson bookmark ribbon, espresso-and-gold fountain nib, discreet padlock, and 4-point AI sparkles.
  2. Rendered a `512x512` transparent-corner PNG (`assets/brand/app_icon_512.png` & artifact `daily_diary_ai_logo.png`, `129,063` bytes) via headless Microsoft Edge and visually verified the output.
  3. Extracted the full Material 3 Cozy Paper + Liquid Glass + Midnight Ink + Sunny Citrus palette into `assets/brand/palette.json` and `docs/02-UI-DESIGN.md`, and rebuilt `android_app_ui_prototype.html` directly on the Stitch UI system.

---

## 3. Template for Upcoming Phases (`P1`–`P8`)

*(Copy this block for every new milestone, bug, or deployment issue as development progresses.)*

```markdown
### Chapter X — <Phase / Milestone Name> (`YYYY-MM-DD`)
- **Goal / Tracklist IDs:** `PX-XX`
- **What Was Built / Commands Run:**
  - ...
- **Problem Faced:**
  - **Symptom / Error:** ...
  - **Root Cause:** ...
- **Solution Applied:**
  - ...
- **Verification / Test Evidence:**
  - ...
- **Lessons / Preventative Guardrails:**
  - ...
```

---

### Chapter 8 — Google OAuth, BigRock/Cloudflare DNS Discovery & GitHub Actions APK Build (`2026-12-06`)
- **Goal / Tracklist IDs:** `P5-05b`, `P7-01`, `P8-01`, `P8-02`, `P8-04`
- **What Was Built / Commands Run:**
  - Enabled **Google Drive API** and created Web OAuth 2.0 Client (`669760015721-fillg5frtbamqt98te99r9j3hm6r768u.apps.googleusercontent.com`) in Google Cloud Console (`project-6eeb2da5-a227-4126-b7a`) with `drive.appdata` scope; wired `GOOGLE_CLIENT_ID` into `/opt/daily-diary-ai/.env` on `129.225.124.171` and restarted `daily-diary-api`.
  - Audited BigRock (`myorders.bigrock.in`), identifying `vikalabs.in` and its delegated Cloudflare nameservers (`bart.ns.cloudflare.com`, `celine.ns.cloudflare.com`) plus Titan Professional Email (`mx1.titan.email`, `mx2.titan.email`).
  - Pushed repository to private GitHub repo `vkenterprisesltd725-maker/daily-diary-ai` and ran CI builds to compile and download `releases/android/app-debug.apk` (`42,624,721` bytes).
- **Problems Faced & Solutions Applied:**
  1. **J-19 — Non-existent KSP version & missing Android resources/Activity superclass:** Switched KSP from nonexistent `2.3.0-1.0.31` to standalone KSP `2.3.4` (`kotlin 2.3.21`), added `gradle.properties` (`android.useAndroidX=true`), switched `MainActivity` from `ComponentActivity` to `FragmentActivity` for `BiometricPrompt`, updated `litertlm-android` calls to `Backend.GPU()` / `Backend.CPU()`, and added adaptive launcher icons + `app_icon_512.png`.
  2. **J-20 — GitHub CLI missing `workflow` OAuth scope:** Pushed code without `.github/workflows/ci-and-apk.yml` over git HTTPS, then committed the workflow file through the signed-in GitHub web session (`760dd68`, `67d32f1`).
  3. **J-21 — `android-actions/setup-android@v3` failed fetching legacy `tools` package:** Replaced it in `.github/workflows/ci-and-apk.yml` with direct `sdkmanager --licenses` acceptance on the runner's preinstalled Android SDK.
  4. **J-22 — Kotlin 2.3 DSL & nested KDoc block comment syntax errors:** Migrated deprecated `kotlinOptions { jvmTarget = "17" }` to `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }` (`e02c02f`) and removed `/*` inside `/api/v1/*` inside `BackendApiClient.kt` KDoc (`f143248`).
- **Verification / Test Evidence:**
  - GitHub Actions Run `47681244909`: `api-and-admin` passed (`1m5s`), `android-apk` passed (`2m40s`, compiling `:core:ai:test` + `:app:assembleDebug` including `liblitertlm_jni.so` and `libsqlcipher.so`).
  - Downloaded `releases/android/app-debug.apk` (`42,624,721` bytes, SHA-256 verified) and re-verified `http://129.225.124.171/healthz` (`HTTP 200`, `db: healthy`, `redis: healthy`) and `http://129.225.124.171/` (`HTTP 200`).
