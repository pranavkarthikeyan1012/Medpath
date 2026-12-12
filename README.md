# SUKAM (சுகம்)

**Unified Digital Healthcare Platform**  
*Your Health. Your History. Your Next Step.*

SUKAM is an Android healthcare application built with Kotlin and Jetpack Compose, designed initially for the citizens of Tamil Nadu. It unifies personal medical records, chronological health timelines, medication management, OCR document scanning, AI-assisted care navigation, clinician-prescribed diet plans, and live GPS-based discovery of nearby public/private hospitals, pharmacies, and diagnostic labs within a single accessible interface.

---

## Key Features

### 1. Unique Patient Identity & Pre-Login Access Control
- **SUKAM Patient ID:** Automatically generates a structured patient identifier (e.g., `SUK-TN-000001`) via `PatientIdGenerator` upon registration and links it to the user's clinical profile.
- **National ID Integration Interface:** Includes an extensible `NationalIdentityVerificationProvider` interface for future government-authorized verification (e.g., ABHA / Aadhaar) without fabricating live verification.
- **Pre-Login Access & Consent Gate:** Prompts users to review and grant necessary permissions and data-access consent before signing in, alongside a clearly badged **Demo Mode** for exploring sample patient records.

### 2. Home Dashboard & Patient Medical Timeline
- **Unified Clinical Overview:** Displays the patient's active health summary, upcoming medication doses, latest lab/clinical insights, nearest emergency hospital & pharmacy (with meter-level accuracy under 1 km), and quick clinical shortcuts.
- **Longitudinal Medical Timeline:** Tracks diagnoses, lab results, prescriptions, procedures, consultations, and hospitalizations chronologically with search, category filters, add/edit/delete workflows, and **PDF Medical Summary Export**.

### 3. My Health Hub, Medications & OCR Records
- **Medication Tracker & Alarms:** Manage active prescriptions, log daily doses, view prescription explanations, and receive scheduled dose reminders via `MedicationReminderReceiver` (with mark-taken and snooze actions).
- **Previous Treating Doctors:** Preserves clinician history, specialties, facilities, consultation notes, and quick call actions.
- **Medical Document OCR & Upload:** Uses on-device **Google ML Kit Text Recognition** (`MedicalOcrPipeline`) and file uploads to extract structured findings from prescriptions, lab reports, and discharge summaries directly into the patient's timeline.
- **Clinician-Prescribed Dietary Care:** Displays nutrition plans tied to clinical conditions while clearly enforcing a clinician-prescribed care boundary.

### 4. Live Nearby Hospitals, Pharmacies & Emergency Care
- **Two-Tier Proximity Discovery:** Uses `FusedLocationProviderClient` (with `LocationManager` fallback) and OpenStreetMap Overpass queries (with mirror failover) to locate nearby **government/public and private hospitals & clinics** (3.5 km tight scan + 12 km regional scan) and **nearby pharmacies** (2.5 km tight scan expanding to 8 km, classifying Jan Aushadhi Kendras and 24/7 stores).
- **Sub-Kilometer Distance Formatting:** Displays distances under 1 km in meters (e.g., `800 m`) and filters out distant fallback entries when live nearby results are available.
- **Offline Tamil Nadu Fallback:** Automatically falls back to a built-in Tamil Nadu district directory (Chennai, Coimbatore, Madurai, Tiruchirappalli, Salem, etc.) when offline or before GPS access is granted.
- **Emergency Hospitals & Helplines:** Quick dial access to **108 Ambulance** and **104 TN Health Helpline**, trauma center details, patient emergency triage context (blood group, allergies, chronic conditions), and ER pre-alert workflows.

### 5. AI Care Assistant & Clinical Navigation
- **AI Health Assistant & Symptom Triage:** Context-aware conversational assistant and structured symptom checker backed by configurable LLM provider abstractions (`Firebase AI / Gemini` and `Groq Cloud` via `AiProviderAbstractions`).
- **Care Navigator & Clinical Context:** Guides step-by-step follow-ups, diagnostic lab bookings, appointment checklists, and clinician-ready patient snapshots.

### 6. Privacy, Consents & Accessibility
- **Consent Management:** Granular control over clinician/hospital data-sharing requests with pending, approved, and revoked states.
- **Permissions & Privacy Hub:** Centralized view of runtime permissions (Location, Camera, Notifications, Microphone) and manual Tamil Nadu district selection.
- **Accessibility:** Built-in dynamic font scaling and a high-contrast theme mode accessible from the top bar across screens.

---

## Navigation Structure

SUKAM uses a 5-tab bottom navigation bar built with Navigation Compose:

| Tab | Primary Route | Purpose |
| :--- | :--- | :--- |
| **Home** | `dashboard` | Patient summary, next medication, medical timeline preview, nearest hospital/pharmacy, clinical tools |
| **My Health** | `my_health` | Medications, full timeline, previous doctors, OCR scanner, record uploads, dietary plans, PDF export |
| **AI Assistant** | `ai_chat` | Context-aware clinical Q&A and symptom triage |
| **Healthcare** | `healthcare` | Emergency hospitals, nearby public/private hospitals, pharmacies, diagnostic labs, appointments, care path |
| **Profile** | `profile` | SUKAM Patient ID, demographics, emergency contacts, consents, permissions & privacy, about SUKAM |

---

## Tech Stack

- **Language:** Kotlin (`2.2.10`), Java 11 target
- **UI Framework:** Jetpack Compose (Material Design 3), Navigation Compose (`2.8.9`), Coil (`2.7.0`)
- **Local Storage:** Room Database (`2.7.0` with KSP) + Jetpack DataStore Preferences (`1.1.7`)
- **AI & ML:** Firebase AI Logic (`firebase-ai`), Groq Cloud API (Retrofit + OkHttp + Moshi), Google ML Kit Text Recognition (`19.0.1`)
- **Location & Maps Data:** Google Play Services Location (`21.3.0`) + OpenStreetMap Overpass API
- **Testing:** JUnit 4, Kotlin Coroutines Test, Robolectric (`4.16.1`), Compose UI Test, Roborazzi (`1.59.0`)

---

## Project Structure

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge Compose entry point
├── ai/                              # AI provider abstractions, Gemini & Groq integrations
├── auth/                            # Authentication & registration services
├── data/
│   ├── db/                          # Room database, DAOs, entities, repositories
│   ├── HealthDataManager.kt         # Central reactive StateFlow store & location/facility orchestration
│   ├── ConsentRepository.kt         # Patient consent management
│   ├── DietaryRepository.kt         # Clinician-prescribed diet plans
│   ├── TamilNaduDirectory.kt        # Regional fallback hubs for Tamil Nadu districts
│   ├── SessionPreferencesStore.kt   # DataStore user/session preferences
│   ├── Models.kt                    # Core clinical domain models & distance formatting
│   └── MockData.kt                  # Demo-mode sample clinical dataset
├── identity/                        # SUKAM Patient ID generator & national ID provider interface
├── location/                        # GPS acquisition & OpenStreetMap Overpass hospital/pharmacy finder
├── notifications/                   # BroadcastReceiver & alarm scheduling for medication reminders
├── ocr/                             # On-device ML Kit text extraction & clinical field parser
├── security/                        # Hashing & security utilities
├── ui/
│   ├── components/                  # Reusable wordmark, badges, avatars, accessibility dialogs
│   ├── navigation/                  # NavGraph & 5-tab SukamBottomNavigation
│   ├── screens/                     # 23 Jetpack Compose screens
│   └── theme/                       # SUKAM green/mint palette, sharp-edged geometric shapes, typography
└── utils/                           # PDF summary exporter, permission helpers, profile photo manager
```

---

## Requirements & Setup

### Prerequisites
- **Android SDK:** `compileSdk 36`, `targetSdk 36`, `minSdk 24`
- **JDK:** Java 11 or higher
- **Gradle:** Uses the project Gradle wrapper (`./gradlew`)

### Environment Variables & API Keys
Secrets are loaded via the **Secrets Gradle Plugin** into `BuildConfig` from `.env` (using `.env.example` as defaults). Never hardcode API keys in source files.

1. Copy `.env.example` to `.env` (or configure secrets in your build environment / Secrets panel):
   ```properties
   GEMINI_API_KEY=your_gemini_api_key
   GROQ_API_KEY=your_groq_api_key
   ```
2. *(Optional)* If using Firebase AI Logic / App Check with your own Firebase project, place your `google-services.json` inside `app/`.

---

## Building & Running Tests

### Build Debug APK
```bash
./gradlew assembleDebug
```

### Run Unit & Robolectric Compose UI Tests
All unit and Compose UI smoke tests run locally on the JVM using Robolectric (no physical device or emulator required):
```bash
./gradlew :app:testDebugUnitTest
```

Included test suites (`app/src/test/java/com/example/`):
- `AuthAndIdentityTest.kt` — Registration, authentication, and `SUK-TN-XXXXXX` ID generation
- `DatabaseMigrationAndRepositoriesTest.kt` — Room database persistence and repositories
- `GroqAiAndContextTest.kt` — AI provider request/response handling and clinical context assembly
- `MedicalOcrPipelineTest.kt` — Clinical document OCR text parsing
- `NearbyHospitalFinderTest.kt` — Overpass hospital & pharmacy JSON parsing, meter formatting, and distant fallback filtering
- `SukamUiSmokeTest.kt` — End-to-end Compose UI smoke tests (Landing, Bottom Nav, Home Timeline, My Health, Login Access Gate, Facility Explorer, Dietary Care, Privacy Hub)

---

## Permissions Used

Declared in `app/src/main/AndroidManifest.xml`:
- `INTERNET`, `ACCESS_NETWORK_STATE` — OpenStreetMap Overpass queries and AI provider requests
- `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` — Discovering nearby hospitals, clinics, and pharmacies
- `CAMERA` — Scanning prescriptions and lab reports with OCR
- `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `VIBRATE` — Medication dose reminders
- `RECORD_AUDIO` — Voice input support in clinical interactions

---

## Clinical & Data Disclaimer

- **Demo vs. Live Data:** Demo accounts are explicitly labeled with a **Demo Data** badge and use illustrative patient records. Live nearby facility results come from OpenStreetMap Overpass and do not claim live hospital bed telemetry unless connected to an authorized hospital feed.
- **Medical Advice:** AI-assisted summaries, symptom triage, and nutrition guidance in SUKAM are informational tools intended to support care navigation and do not replace licensed medical diagnosis or emergency services. In a life-threatening emergency, call **108** immediately.
