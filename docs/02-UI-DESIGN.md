# UI & UX Design Specification — Daily Diary AI ("Cozy Paper Journal")

> **Status:** v2.0 — **Aligned to Uploaded Stitch Design System (`Cozy Paper Journal / Liquid Glass`)**  
> **Reference Files:** `design-reference/stitch_cozy_paper_journal/`  
> **Logo Assets:** `assets/brand/daily_diary_ai_logo.png` + `assets/brand/logo-mark.svg`  
> **Platforms:** Android (Jetpack Compose / Material 3) + Web Admin Panel (Next.js / Tailwind / shadcn/ui)

---

## 1. Brand Logo Specification

- **Concept:** Tactile open journal page with a bookmark ribbon, deep espresso fountain nib, warm-gold AI 4-point sparkle, and a discreet privacy lock motif—zero text inside the icon so it scales cleanly from `24dp` notification badges to `512px` Play Store artwork.
- **Files:**
  - Studio App Icon (`1:1`): `assets/brand/daily_diary_ai_logo.png`
  - Vector Mark / Adaptive Foreground: `assets/brand/logo-mark.svg`

---

## 2. Full Color Palette (Extracted from Stitch `Cozy Paper Journal — Liquid Glass`)

### 2.1 Primary Theme: Cozy Paper / Liquid Glass (Light)
| Material 3 Token | Hex | Role & Usage |
| :--- | :--- | :--- |
| `background` / `surface` / `surface-bright` | `#FEF8F4` | Warm cream canvas with floating fluid ambient blobs |
| `surface-container-lowest` | `#FFFFFF` | Pure crisp highlights, glass inner sheen |
| `surface-container-low` | `#F9F2EF` | Elevated subtle card fill |
| `surface-container` | `#F3EDE9` | Secondary card / sidebar active container |
| `surface-container-high` | `#EDE7E3` | Nested chips, toggle track background |
| `surface-container-highest` / `surface-variant` | `#E7E1DE` | Dividers, inactive pill backgrounds |
| `surface-dim` | `#DFD9D5` | Dimmed container surface |
| `primary` | `#453722` | **Deep Espresso Ink** — primary headlines, FAB, active tab, ribbon |
| `on-primary` | `#FFFFFF` | Text/icons on primary buttons |
| `primary-container` | `#5D4E37` | Warm espresso container (FAB glass, dark accents) |
| `on-primary-container` | `#D5C0A3` | Antique parchment text/icons on `primary-container` |
| `primary-fixed` | `#F6DFC1` | Warm Apricot Parchment — fluid background blob & warm highlights |
| `primary-fixed-dim` / `inverse-primary` | `#D9C3A6` | Antique Gold — primary accent in Dark Mode |
| `secondary` | `#6A5D45` | **Warm Amber Umber** — subtle actions, medium-priority strip |
| `secondary-container` | `#F0DDBF` | Warm sand pill / selected chip background |
| `secondary-fixed` | `#F3E0C2` | Diary entry card left accent strip |
| `tertiary` | `#333948` | **Slate Dusk Blue** — high-priority tasks, event highlights |
| `tertiary-container` | `#4A5060` | Event calendar dot & card left accent strip |
| `tertiary-fixed` | `#DDE2F6` | Soft Periwinkle Mist — second fluid background blob & card accent |
| `on-background` / `on-surface` | `#1D1B19` | Deep charcoal ink primary text |
| `on-surface-variant` | `#4C463D` | Diary prose, metadata, inactive icons |
| `outline` | `#7E766C` | Muted borders, completed task strikethrough |
| `outline-variant` | `#CFC5B9` | Hairline dividers, checkbox rings |
| `error` | `#BA1A1A` | Errors + **classic red vertical notebook margin line** (`20%` alpha) |
| `error-container` | `#FFDAD6` | Soft error container fill |

### 2.2 Classic Paper Variant & Optional Accent Themes
- **Cozy Classic Paper (`diary_entry`):** `#FFF8F3` background, `#FCECD6` container, `#F6E6D0` container-high, `#221A0D` on-surface.
- **Midnight Ink (Dark Mode):** `#181614` canvas, `#23201D` glass panel (`rgba(50,48,46,0.55)`), `#D9C3A6` primary, `#F6F0EC` text, `#2E2A26` ruled lines.
- **Sunny Citrus (Optional Theme Preset in Settings):** `#FFF8F0` background, `#FF6B35` primary citrus, `#06D6A0` mint accent, `#2D2A26` ink.
- **Semantic Status Colors:**
  - `success` (Synced / Completed / E2EE Active): `#2E7D5B` (Light) / `#52B788` (Dark)
  - `warning` (Pending Sync / Expiring OTP): `#C77D1A` (Light) / `#E6A23C` (Dark)
  - `whatsapp` (Birthday Wish CTA): `#25D366`

### 2.3 Liquid Glass & Notebook Surface Tokens
- **Glass Panel:** `rgba(254, 248, 244, 0.55)` + `backdrop-filter: blur(16px)` + `1px solid rgba(255,255,255,0.6)` + shadow `0 8px 32px rgba(108,92,68,0.10)`.
- **Notebook Gutter & Margin:** Left accent strip (`4px` `secondary-fixed` / `tertiary-fixed`), inner vertical border `rgba(126,118,108,0.2)`, classic red margin line `rgba(186,26,26,0.2)` at `28px`, horizontal ruled lines every `32px` (`rgba(126,118,108,0.12)`).
- **Ribbon Bookmark:** Top-right `clip-path: polygon(0 0, 100% 0, 100% 100%, 50% 85%, 0 100%)` in `primary/85` with pin icon.

---

## 3. Typography System (From Stitch)
- **Display & Headlines (`headline-lg`, `headline-lg-mobile`):** `EB Garamond` / `Playfair Display` (Serif — `28px–32px`, weight `500–700`).
- **Date Stamp Handwriting:** `Nothing You Could Do` / warm italic serif (`22px–24px`).
- **Body & Diary Prose:** `Hanken Grotesk` / `Literata` (`16px–17px`, line-height `32px` aligned to ruled lines).
- **Labels & Nav (`label-sm`):** `Hanken Grotesk` (`12px`, weight `600`, `tracking-wider`).
- **Monospace (OTP, Recovery Key, Admin Logs):** `JetBrains Mono`.

---

## 4. Screen Architecture (Android App — Using Stitch Layout + All 12 Features)

1. **Auth & Security Gate:**
   - **Sign In (`A1`):** Brand Logo + *Daily Diary AI*, **Continue with Google** glass button, **Email OTP** 6-digit flow, zero-knowledge guarantee card.
   - **Vault Setup & Device Migration (`A2`):** Gmail-salted Argon2id Vault Passphrase setup + **Scan Migration QR** option.
   - **App Lock (`A2b`):** Biometric + PIN pad over frosted glass backdrop (`FLAG_SECURE` active).
2. **Main 4-Tab Liquid Glass Shell (Floating Bottom Bar: `Diary` | `Todos` | `Events` | `Profile`):**
   - **Icon System:** Zero emojis — every tab, header action, and feature CTA uses bespoke rounded-stroke duotone vector logos (`assets/brand/custom_icons.svg`: `#ic-diary`, `#ic-todos`, `#ic-events`, `#ic-profile`, `#ic-edit`, `#ic-settings`, `#ic-sound`, `#ic-keyboard`, `#ic-lock`, `#ic-ai`, `#ic-photo`, `#ic-cloud`, `#ic-qr`, `#ic-birthday`, `#ic-whatsapp`, `#ic-key`).
   - **TopAppBar Scope Rule:** Lock & Search buttons appear **ONLY on the `Diary` (`Reflections`) section**; `Todos`, `Events`, and `Profile` keep a clean header with no lock or search icons (and nested `Edit Profile` / `App Settings` pages show a clean `←` Back button).
   - **Auto-Opening Soft Keyboard:** Input-focused flows (OTP entry, Diary Search, New Diary Page, Daily To-Do Quick Add, Edit Profile, WhatsApp Wish) automatically request focus and open the soft keyboard (`FocusRequester` + `SoftwareKeyboardController.show()`).
   - **Custom Sound System (`assets/brand/sound_spec.json`):** Tactile paper-click (`32ms` transient) on button/tab taps and warm ascending 3-note chime on App/Vault unlock, controlled by a toggle in **App Settings**.
   - **Diary (`Reflections` — `Pages` | `AI Recap` | `People`):**
     - Sticky Liquid Glass TopAppBar (`Lock`, `Reflections`, `Search`).
     - **Pages:** Notebook cards with colored left strip, handwritten date, weather, mood, **Location tag pill** (GPS detect or manual place), **Text Formatting toolbar** (`B`, `I`, `H1`, `• List`, `“ Quote`), **Tagged Persons/Characters** chips (`+ Tag Person`), vertical red margin gutter + horizontal ruled lines, **Live Photo thumbnails** (`+ Add Photo`), **AI Bot** button (opens conversational **Reflections AI Companion Bot** to brainstorm prompts, format text & insert directly), **Format / AI Enhance** pill, and **Page Flip (`←` / `→`)** + Espresso `+` FAB.
     - **AI Weekly Recap:** Dedicated visual digest view with an interactive **Live Images Reel** pulled from that week's diary photos, AI narrative summary, dominant mood, locations visited, and people mentioned.
     - **People & Characters:** Dedicated connection manager to create/edit persons & characters with **Relation Types** (`Best Friend`, `Family`, `Partner`, `Mentor`, `Colleague`, `Character`), notes, and 1-tap entry filtering.
   - **Todos (`Tasks`):**
     - Clean header (no Lock/Search). Liquid Glass segmented switcher: **Daily** vs. **Weekly Marking** (Mon–Sun habit/task grid with live `✓ / ◐ / ✗ / ·` marking) + Quick-Add task bar with auto-keyboard.
   - **Events (`Calendar & Birthdays`):**
     - Clean header (no Lock/Search). Liquid Glass Bento Monthly Calendar Grid + Segmented switcher between **Upcoming Events** and **Friend Birthdays** (with 9 AM reminder toggle and 1-tap **Send Auto WhatsApp Wish**).
   - **Profile (`Account, Edit Profile, Sync & Nested App Settings`):**
     - Glass Profile Card with **Edit Profile** button -> opens dedicated **Edit Profile** page (Avatar tint, Full Name, Bio/Tagline, Phone, verified email).
     - **Own Google Drive Sync** card (`appDataFolder` status + Sync Now), **App Settings** button -> opens dedicated **App Settings** page (Light/Dark Theme toggle switch + Light Paper style selector, **Custom Click & Unlock Sounds** switch, **Auto-Open Keyboard** switch, Biometric/PIN App Lock, `FLAG_SECURE`, Wi-Fi sync, Birthday Alerts, plus **Legal, Support & Community Feedback** sub-pages: **Privacy Policy**, **Report a Bug**, and **Reviews & Suggestions**), **Easy Device Migration** (QR), and Log Out.

---

## 5. Admin Panel Design
*(Consistent Espresso `#453722` + Warm Cream `#FEF8F4` / Slate Dusk `#333948` enterprise palette with Light/Dark theme sync; see `prototypes/admin_panel_ui_prototype.html`.)*
- Overview & OCI Always-Free Health, Users & Devices (Zero-Knowledge notice), Mail OTP Logs, AI Gateway & Prompt Editor, Feature Flags & OCI Object Storage Backups, Immutable Admin Audit Trail.
