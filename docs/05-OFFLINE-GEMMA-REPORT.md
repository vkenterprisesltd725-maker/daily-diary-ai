# Offline Bundled Gemma 3 1B Engineering & Packaging Report (`05-OFFLINE-GEMMA-REPORT.md`)

> **Status:** Architecture, Gradle & Kotlin AI Module Scaffolded (`apps/android/`) — **Awaiting Android SDK / JDK + `.litertlm` Weights + Physical 4 GB Device for Build & Benchmarks**  
> **Privacy Mode:** 100% Local On-Device Inference (Zero Cloud AI APIs, Zero API Keys, Zero Gemini Nano / Android AICore) + User **AI On/Off Toggle**.

---

## 1. Honest Environment & Gap Audit

Before claiming any build or runtime metrics, this audit records what was verified in the workspace:
1. **Existing Project State:** Prior to this step, `daily-diary-ai` was in Phase 0 (Architecture specs, Brand assets, and HTML UI prototypes). No pre-existing Android Gradle codebase existed, so we created the modular Android AI scaffold under `apps/android/`.
2. **Local Toolchain Missing:** Inspection of this Windows host confirmed `java` is not installed/on PATH, and `ANDROID_HOME` / `ANDROID_SDK_ROOT` / Android Studio SDK directories are not present.
3. **Unverified Measurements (Not Fabricated):** Because the Android SDK, `.litertlm` weights binary (`~529 MB`), and a physical 4 GB RAM Android phone are not available here, **APK/AAB compilation, initialization time (ms), token latency, and real `Debug.MemoryInfo` peak PSS RAM have NOT yet been measured**.

---

## 2. Model Selection, Runtime & Format

- **Selected Model:** **Gemma 3 1B Instruct (INT4 quantized)** — `gemma3-1b-it-int4.litertlm` (`~529 MB` on disk).
- **Why Not Gemini Nano / AICore:** Per project constraint, Gemini Nano via Android AICore cannot be bundled into an APK/AAB and depends on device OEM/Play Services support. Bundling an open-weight Gemma 3 1B `.litertlm` guarantees deterministic offline capability without AICore.
- **Runtime:** **Google LiteRT-LM** (`com.google.ai.edge.litertlm:litertlm-android:0.19.1`, Kotlin `2.3.0+` metadata requirement).
- **Verified `.litertlm` Compatibility:** LiteRT-LM `Engine` / `EngineConfig` natively consumes `.litertlm` packages exported for Gemma 3 1B (`litert-community` on Hugging Face), supporting `Backend.GPU` with automatic fallback to `Backend.CPU`.

---

## 3. Licensing & Legal Redistribution Compliance

Under Google's **Gemma Terms of Use** (`https://ai.google.dev/gemma/terms`):
- Redistribution of Gemma weights inside mobile apps is permitted **provided** you:
  1. Include a copy of the **Gemma Terms of Use** inside the distributed application (`apps/android/core/ai/src/main/assets/GEMMA_TERMS_OF_USE.txt`, surfaced in `Profile -> App Settings -> Privacy Policy & Licenses`).
  2. Pass through Google's **Prohibited Use Policy** restrictions (`https://ai.google.dev/gemma/prohibited_use_policy`) to end users.
  3. Add prominent modification notices if weights are fine-tuned or converted.
- **Action Required Before Release:** Download the verbatim legal text from Google's Gemma Terms URL into `GEMMA_TERMS_OF_USE.txt` before publishing the signed release AAB/APK.

---

## 4. APK vs. AAB Model Packaging Analysis

| Packaging Option | Base Download Size | Model Limit & Behavior | Verdict |
| :--- | :--- | :--- | :--- |
| **Raw Sideloaded Universal APK** | `~550 MB+` | Works for private sideloading if `noCompress += listOf("litertlm")` is set, **but exceeds Google Play's ~200 MB APK/base module limit** and is rejected by Play Console. | Sideload/QA only |
| **AAB + Play Asset Delivery (`install-time`)** | Base AAB `< 30 MB` + `gemma_model_pack` (`~529 MB`) | Play Store allows `install-time` asset packs up to **1 GB** total; installed offline alongside the app with zero post-install download prompt. | **Recommended for Play Store** |
| **AAB + Play Asset Delivery (`on-demand`)** | Base AAB `< 30 MB` | Up to **1.5 GB** per pack; downloads only if user enables AI in Settings. Violates strict *"bundle with install"* if offline before first launch is required. | Optional future mode |

- **Avoiding Duplicate Memory Copies:**
  - `androidResources.noCompress += listOf("litertlm", "task", "bin")` ensures the model is stored uncompressed for zero-decompression streaming.
  - `LocalGemmaService.resolveBundledModelFile()` streams once with a `64 KB` buffer (`COPY_BUFFER_BYTES`) to `filesDir/litertlm_models/` atomically (`*.tmp` -> `renameTo`), never allocating a `529 MB` `ByteArray` on the Dalvik/ART heap.

---

## 5. 4 GB RAM Device Compatibility & Memory Safeguards

- **Expected Memory Profile (From Public LiteRT-LM Benchmarks):**
  - INT4 weights: `~529 MB`
  - LiteRT-LM runtime + active KV cache (`1K–2K` context): **~1.0 GB – 1.2 GB peak RAM**.
  - On a **4 GB RAM phone**, Android OS + SystemUI + background apps routinely occupy **2.0 GB – 2.5 GB**, leaving **~1.0 – 1.8 GB free**. **Therefore, a 1B model will NOT run reliably on every 4 GB device under heavy multitasking.**
- **Implemented Safeguards (`apps/android/core/ai/`):**
  1. **User AI On/Off Switch (`AiPreferences` + `LocalGemmaService.setAiEnabled`):** When turned OFF in App Settings, `LocalGemmaService` never loads the model (`0 MB` model RAM) and immediately closes any active `Engine`.
  2. **Pre-Flight Memory Check:** Queries `ActivityManager.MemoryInfo` before initialization; rejects cleanly with `AiError.InsufficientMemory` when `lowMemory == true` or `availMem < 900 MB`.
  3. **Serialized Single-Inference `Mutex`:** Prevents concurrent requests from allocating multiple KV caches.
  4. **Tight Prompt Window (`LocalJournalRetriever`):** Caps *Ask My Journal* retrieval to `<= 4` snippets / `<= 2,600` chars (`~650` tokens).
  5. **Low-Memory Eviction (`ComponentCallbacks2`):** Calls `engine?.close()` automatically on `TRIM_MEMORY_RUNNING_LOW` or `TRIM_MEMORY_BACKGROUND`.

---

## 6. Implemented Code Artifacts (`apps/android/`)

- [settings.gradle.kts](file:///C:/Users/opc/Desktop/storage/antigravity-projects/daily-diary-ai/apps/android/settings.gradle.kts) & [libs.versions.toml](file:///C:/Users/opc/Desktop/storage/antigravity-projects/daily-diary-ai/apps/android/gradle/libs.versions.toml)
- [app/build.gradle.kts](file:///C:/Users/opc/Desktop/storage/antigravity-projects/daily-diary-ai/apps/android/app/build.gradle.kts) & [gemma_model_pack/build.gradle.kts](file:///C:/Users/opc/Desktop/storage/antigravity-projects/daily-diary-ai/apps/android/gemma_model_pack/build.gradle.kts)
- [AIService.kt](file:///C:/Users/opc/Desktop/storage/antigravity-projects/daily-diary-ai/apps/android/core/ai/src/main/kotlin/com/dailydiary/ai/AIService.kt) — Decoupled interface for rewriting, daily summaries, weekly recaps, mood reflections, Ask My Journal, streaming, cancellation, and telemetry.
- [LocalGemmaService.kt](file:///C:/Users/opc/Desktop/storage/antigravity-projects/daily-diary-ai/apps/android/core/ai/src/main/kotlin/com/dailydiary/ai/LocalGemmaService.kt) — LiteRT-LM `Engine` lifecycle, GPU->CPU fallback, memory guardrails, `ComponentCallbacks2` cleanup, and PSS/latency telemetry.
- [LocalJournalRetriever.kt](file:///C:/Users/opc/Desktop/storage/antigravity-projects/daily-diary-ai/apps/android/core/ai/src/main/kotlin/com/dailydiary/ai/LocalJournalRetriever.kt) — Local keyword/entity/recency retriever.
- [AiPreferences.kt](file:///C:/Users/opc/Desktop/storage/antigravity-projects/daily-diary-ai/apps/android/core/ai/src/main/kotlin/com/dailydiary/ai/AiPreferences.kt) — User On/Off switch backing contract.
- [LocalJournalRetrieverAndSwitchTest.kt](file:///C:/Users/opc/Desktop/storage/antigravity-projects/daily-diary-ai/apps/android/core/ai/src/test/kotlin/com/dailydiary/ai/LocalJournalRetrieverAndSwitchTest.kt) — Unit tests for retrieval ranking & AI switch state.

---

## 7. Next Steps to Compile & Benchmark on Device

1. Install **JDK 17+** and **Android Studio / Android SDK (API 35)** on this workstation.
2. Download `gemma3-1b-it-int4.litertlm` from Hugging Face `litert-community` into `apps/android/gemma_model_pack/src/main/assets/gemma3-1b-it-int4.litertlm`.
3. Replace the placeholder notice in `GEMMA_TERMS_OF_USE.txt` with the verbatim Google Gemma Terms of Use.
4. Run unit tests, build AAB (`./gradlew :core:ai:test :app:bundleRelease`), and profile on a physical `4 GB RAM` `arm64-v8a` Android phone to record actual `initTimeMs`, `firstTokenMs`, `totalLatencyMs`, `peakPssMb`, and final `.aab` / `.apks` size.
