# Industry-Level System Architecture — Daily Diary AI

> **Target Cloud:** Oracle Cloud Infrastructure (OCI) — Built to leverage **Free Trial** credits during launch and stay 100% sustainable on **OCI Always Free Tier** afterwards.  
> **Core Principle:** Zero-Knowledge User Privacy (diary entries, photos, todos, and birthdays are encrypted on-device and synced to the user's own Google Drive; **all AI journaling features run 100% offline on-device via bundled Gemma 3 1B INT4 + LiteRT-LM with a user AI On/Off toggle** — zero cloud AI APIs, zero Gemini Nano/AICore; the OCI backend handles Auth/OTP, Vault headers, Bug/Review triage, Feature Flags, and Admin Governance).

---

## 1. High-Level System Topology

```mermaid
flowchart TB
    subgraph Client["Android App (Kotlin + Jetpack Compose)"]
        UI["Notebook UI / Todos / Events / Birthdays"]
        Crypto["Crypto Engine (SQLCipher + AES-256-GCM + Argon2id)"]
        GDriveSync["Google Drive Sync Worker (Own appDataFolder)"]
        WA["Birthday Reminder + WhatsApp Intent"]
    end

    subgraph Google["User's Google Account"]
        GAuth["Google Sign-In (OAuth 2.0 / OIDC)"]
        GDrive["User's Own Google Drive (Encrypted Blobs + Photos)"]
    end

    subgraph OCI["Oracle Cloud Infrastructure (VCN: 10.0.0.0/16)"]
        subgraph PubSub["Public Subnet (10.0.1.0/24)"]
            LB["OCI Load Balancer / Caddy Reverse Proxy (TLS 1.3 + Rate Limit)"]
        end
        subgraph PrivSub["Private Subnet (10.0.2.0/24) - Ampere A1 ARM (4 OCPU / 24 GB RAM)"]
            API["Backend API Server (NestJS / Fastify - REST + OpenAPI)"]
            AdminUI["Admin Panel Web App (Next.js behind Zero-Trust/VPN/MFA)"]
            PG[("PostgreSQL 16 (Users, Sessions, OTP Audit, AI Quotas, Flags)")]
            Redis[("Redis 7 (OTP Hashes TTL 5m, Rate Limits, BullMQ Queues)")]
        end
        ObjStore["OCI Object Storage (20GB Free - Encrypted DB Backups)"]
        Vault["OCI Vault (Master Secrets & Signing Key Backup)"]
        Email["Email Delivery (OCI Email Delivery / Resend / SMTP)"]
    end

    LLM["External AI Provider (Gemini API / OpenAI via Backend Gateway)"]

    UI --> Crypto
    Crypto --> GDriveSync
    GDriveSync <-->|Encrypted Delta + Photos| GDrive
    Client <-->|ID Token| GAuth
    Client <-->|HTTPS / TLS 1.3| LB
    LB --> API
    LB --> AdminUI
    AdminUI --> API
    API <--> PG
    API <--> Redis
    API --> Email
    API <-->|Ephemeral Text Only| LLM
    PG -->|Automated Nightly Encrypted Dump| ObjStore
    API -.-> Vault
```

---

## 2. Oracle Cloud Infrastructure (OCI) Free-Tier Resource Plan

Designed so you never hit surprise bills when the 30-day Free Trial expires:

| OCI Resource | Always Free Allocation | How We Use It |
| :--- | :--- | :--- |
| **Compute (VM.Standard.A1.Flex)** | Up to **4 ARM OCPUs, 24 GB RAM, 200 GB Block Storage** | **Node 1 (App & Data, 4 OCPU / 24 GB RAM)** running Docker Compose with isolated internal bridge networks, OR split into **2 VMs (2 OCPU / 12 GB each)**: `app-node` (Public/DMZ reverse proxy + API + Admin) and `data-node` (Private subnet: Postgres + Redis). *(2-VM split is recommended for true industry-grade network segmentation!)* |
| **Virtual Cloud Network (VCN)** | Free (up to 2 VCNs) | 2 Subnets: Public Subnet (ports `80`, `443`, Bastion/WireGuard) + Private Subnet (no public IPs for DB/Redis). |
| **OCI Flexible Load Balancer** | 1 LB @ 10 Mbps Always Free | Terminates TLS 1.3 + health checks -> routes to `app-node` (or Caddy directly on `app-node` with Let's Encrypt). |
| **OCI Object Storage** | 20 GB Standard + 10 GB Archive | Daily encrypted `pg_dump` snapshots + WAL archiving + container config backups. |
| **OCI Bastion / WireGuard** | Free | Zero-exposure SSH & Admin Panel access without opening port 22 or `/admin` to the public internet. |
| **Email OTP Delivery** | OCI Email Delivery (or external SMTP free tier) | High-deliverability transactional OTP emails with SPF, DKIM, and DMARC configured. |

---

## 3. Security, Authentication & Zero-Knowledge Encryption

### 3.1 Authentication Flow (Mail OTP + Google Login)
1. **Mail OTP Sign-In:**
   - User submits email -> API checks Redis rate limits (max 3 OTPs / 10 mins per email, max 10 / hr per IP).
   - Server generates a CSPRNG 6-digit OTP, stores `HMAC_SHA256(otp, server_pepper)` in Redis with `TTL = 300s` and `attempts = 0` (max 5 attempts).
   - BullMQ worker dispatches email asynchronously via SMTP/Email API and logs status (`QUEUED -> SENT`) in `otp_logs`.
   - On verification, server issues **EdDSA/RS256 Access JWT (15 min)** + **Opaque Refresh Token (30 days, SHA-256 hashed in `user_sessions` table, bound to `device_id`)**.
2. **Google Login:**
   - Android uses **Google Credential Manager** to obtain an OIDC `id_token`.
   - Backend verifies Google signature, `aud` (Client ID), `iss`, and `email_verified == true`.
   - Automatically links to existing account with the same verified email or creates a new user record.

### 3.2 Zero-Knowledge Encryption ("Data encryption with own Gmail" + "APP encryption")
- **Local At-Rest Encryption:**
  - Android stores all diary entries, todos, birthdays, and events in **Room + SQLCipher (AES-256-CBC)**, and attachments/photos as **AES-256-GCM encrypted files** in app-private storage.
  - Local SQLCipher passphrase is protected by **Android Keystore (`BiometricPrompt`)** and optional **App Lock PIN** (`FLAG_SECURE` prevents screenshots in app switcher).
- **Cloud Sync Encryption (User's Own Google Drive):**
  - On first setup, device generates a random 256-bit **Data Encryption Key (`DEK`)**.
  - User sets a **Vault Passphrase / Master PIN** -> device derives a **Key Encryption Key (`KEK`)** using `Argon2id(passphrase, salt = sha256(user_gmail + vault_salt))`.
  - `DEK` is encrypted with `KEK` -> `wrapped_dek`, stored both in the user's **Google Drive (`appDataFolder/vault_header.json`)** and optionally mirrored (encrypted!) on our backend so the user can restore on a new phone after verifying Email OTP + entering their Vault Passphrase.
  - **Result:** Neither Oracle Cloud servers, nor the Admin Panel, nor Google Drive can read a single diary word or photo.

### 3.3 Easy Device Migration
Two effortless paths when switching phones:
1. **Cloud Restore (Primary):** Install app -> Sign in with Google / Mail OTP -> App detects `vault_header.json` in own Google Drive -> User enters Vault Passphrase -> `DEK` is unwrapped -> Encrypted SQLite snapshot + encrypted photos download & decrypt seamlessly.
2. **Direct QR Migration (No Passphrase Typing):** Old device displays a short-lived **Migration QR Code** containing an ephemeral ECDH public key + one-time pairing token; new device scans QR -> performs local/relayed encrypted `DEK` handoff -> pulls Drive backup immediately.

---

## 4. Core Backend Modules & API Contract (`apps/api`)

| Module | Endpoints (Prefix `/api/v1`) | Responsibility |
| :--- | :--- | :--- |
| **Auth** | `POST /auth/otp/request`, `POST /auth/otp/verify`, `POST /auth/google`, `POST /auth/refresh`, `POST /auth/logout` | Passwordless OTP, Google OIDC, rotating refresh tokens, device tracking |
| **Vault Meta** | `GET /vault/header`, `PUT /vault/header`, `POST /vault/migration-token` | Stores *only* `wrapped_dek`, `kdf_salt`, `kdf_params` (never plaintext keys/data) |
| **AI Companion & Recap** | `POST /ai/enhance`, `POST /ai/bot`, `POST /ai/weekly-recap`, `GET /ai/quota` | Ephemeral text formatting, conversational journal bot, and weekly story digest without storing diary plaintext |
| **Feedback & Bugs** | `POST /feedback/bugs`, `POST /feedback/reviews` | Receives categorized bug reports & 5-star reviews/suggestions from Settings |
| **App Config** | `GET /config/bootstrap` | Returns active feature flags, min app version, AI tone presets |
| **Admin** | `GET/PATCH /admin/users/*`, `GET /admin/otp-logs`, `GET/PUT /admin/ai-config`, `GET/PATCH /admin/feedback/*`, `GET/PUT /admin/flags`, `GET /admin/health`, `GET /admin/audit` | Protected by `AdminAuthGuard` (JWT + TOTP MFA + RBAC Role check) |

---

## 5. PostgreSQL Database Schema (Core Tables)

1. `users`: `id (uuid)`, `email (unique)`, `email_verified`, `google_sub (nullable unique)`, `display_name`, `role (USER|SUPPORT|SUPER_ADMIN)`, `plan_tier (FREE|PRO)`, `status (ACTIVE|SUSPENDED)`, `created_at`, `last_active_at`
2. `user_sessions`: `id`, `user_id`, `device_id`, `device_name`, `refresh_token_hash`, `last_ip`, `expires_at`, `revoked_at`
3. `vault_headers`: `user_id (PK/FK)`, `wrapped_dek`, `kdf_salt`, `kdf_algorithm`, `key_version`, `updated_at`
4. `otp_logs`: `id`, `email`, `ip_hash`, `purpose`, `delivery_status`, `provider_msg_id`, `verified_at`, `attempts`, `created_at`
5. `ai_usage_logs`: `id`, `user_id`, `style_preset`, `input_tokens`, `output_tokens`, `model_used`, `latency_ms`, `status`, `created_at` *(Note: NO prompt/diary text stored!)*
6. `system_configs`: `key (PK)`, `value_json`, `updated_by`, `updated_at` (AI model, prompt templates, quotas, maintenance mode, feature flags)
7. `bug_reports`: `id (uuid)`, `user_id`, `category`, `severity`, `description`, `app_version`, `device_meta_json`, `status (OPEN|TRIAGED|RESOLVED)`, `created_at`
8. `user_reviews`: `id (uuid)`, `user_id`, `stars (1..5)`, `feedback_type (REVIEW|SUGGESTION)`, `message`, `created_at`
9. `admin_audit_logs`: `id`, `admin_id`, `action`, `target_type`, `target_id`, `diff_json`, `ip_address`, `created_at`

---

## 6. Android App Architecture (`apps/android`)

- **Pattern:** Clean Architecture + MVI (`UiState`, `UiIntent`, `SideEffect`) across modular Gradle packages:
  - `:core:ai` (**Offline Bundled Gemma 3 1B INT4 via Google LiteRT-LM** — `AIService`, `LocalGemmaService`, `LocalJournalRetriever`, `AiPreferences` On/Off toggle, `ComponentCallbacks2` low-memory eviction; zero cloud AI / zero AICore)
  - `:gemma_model_pack` (Play Asset Delivery `install-time` pack for `gemma3-1b-it-int4.litertlm` `~529 MB`)
  - `:core:crypto` (SQLCipher key management, AES-256-GCM file encryption, Argon2id KDF)
  - `:core:database` (Room + SQLCipher DAOs for `DiaryEntry`, `DiaryPhoto`, `DiaryLocation`, `PersonEntity`, `EntryPersonCrossRef`, `WeeklyRecapCache`, `TodoItem`, `WeeklyMark`, `EventItem`, `FriendBirthday`)
  - `:core:network` (Ktor/Retrofit + OkHttp Certificate Pinning + Token Authenticator)
  - `:core:drive` (Google Drive REST v3 `appDataFolder` incremental delta sync & photo blob upload/download via `WorkManager`)
  - `:feature:auth`, `:feature:diary`, `:feature:todo`, `:feature:events`, `:feature:settings`
- **Birthday Reminder & WhatsApp Wish Engine:**
  - `AlarmManager` (exact alarm with `SCHEDULE_EXACT_ALARM` / `WorkManager` fallback) triggers rich local notification on friend's birthday at user-chosen hour.
  - Notification action `[Send WhatsApp Wish]` / in-app button invokes `Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$e164Phone?text=${Uri.encode(wishText)}"))` with optional AI-generated personalized message. *(Compliant with Google Play & WhatsApp policies — no forbidden AccessibilityService spoofing.)*
