# 🌱 EcoTrack+ · Kotlin Multiplatform Sustainability App

A comprehensive sustainability tracking application built with Kotlin Multiplatform (KMP), Compose Multiplatform, and Clean Architecture.

## 📱 Platforms Supported

- **Android** (API 24+)
- **iOS** (iOS 15+)
- **Desktop** (JVM - Windows, macOS, Linux)
- **Web** (WasmJS - experimental)

## 🏗️ Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                    Compose Multiplatform UI                  │
│    (CarbonTrackerScreen, HabitScreen, EducationScreen,      │
│     CommunityMapScreen, ProfileScreen)                       │
├─────────────────────────────────────────────────────────────┤
│                    Presentation Layer                        │
│    (ViewModels: MVI Pattern with State + Intent)            │
├─────────────────────────────────────────────────────────────┤
│                      Domain Layer                            │
│    (Use Cases, Repository Interfaces, Models)               │
├─────────────────────────────────────────────────────────────┤
│                       Data Layer                             │
│    (Repository Implementations, SQLDelight, Ktor)           │
├─────────────────────────────────────────────────────────────┤
│                    Platform Layer                            │
│    (expect/actual: DriverFactory, NetworkMonitor)           │
└─────────────────────────────────────────────────────────────┘
```

## 🚀 Features by Phase

### Phase 1: Foundation ✅
- KMP project structure with Gradle version catalog
- Koin 4.0 Dependency Injection
- SQLDelight 2.0.2 local database
- Ktor HTTP client with JSON serialization
- Design System: EcoColors, EcoTypography, EcoCard, EcoButton
- Theme support (Light/Dark/System)

### Phase 2: Carbon Tracker ✅
- IPCC-aligned emission calculator
- Activity logging (Transport, Energy, Diet, Shopping, Waste)
- Weekly reports with charts
- Offline-first with sync support
- Category breakdown visualization

### Phase 3: Habits, Education & Community ✅
- **Habit Builder**: 13 eco-challenges, streak tracking, badges
- **Education Hub**: 12 articles across 4 SDGs, interactive quizzes
- **Community Map**: 10 eco-locations, 5 community events

## 🏃 Running the App

### Android
```bash
./gradlew :composeApp:installDebug
```

### Desktop
```bash
./gradlew :composeApp:run
```

### iOS (macOS only)
Open `iosApp/iosApp.xcodeproj` in Xcode and run.

---

# EcoTrack+ 🌍

A **Kotlin Multiplatform** sustainability app targeting **Android, iOS, Desktop (JVM)**, and **Web (WASM)** — built on Clean Architecture, MVI pattern, and a 100% free API stack.

---

## Architecture

```
composeApp/          ← Compose UI, Design System, MVI Screens, Navigation
  design/theme/      ← EcoColors, EcoTypography, EcoTheme (M3)
  design/component/  ← 12 reusable components (EcoCard, CO2DonutChart, …)
  ui/carbon/         ← CarbonTrackerScreen (State · Intent · ViewModel)
  navigation/        ← TabNavigator shell + 5 bottom-nav tabs

shared/              ← KMP business logic (Android · iOS · Desktop · WASM)
  domain/            ← Models, Repository interfaces, Use Cases, Calculator
  data/              ← RepositoryImpl (offline-first), SQLDelight, Ktor services
  di/                ← Koin modules (network · database · repository · domain)
  core/              ← NetworkMonitor expect/actual
```

**Pattern:** `Intent → ViewModel (ScreenModel) → StateFlow → Compose UI`  
**Persistence:** SQLDelight (local, write-first) → Firebase Firestore (async sync)  
**DI:** Koin 4 with Voyager `screenModel {}` scoping

---

## Free API Stack (zero ongoing cost)

| Service           | Use                 | Limit |
|-------------------|---------------------|---|
| CarbonInterface   | CO₂ estimates       | 200 req/month |
| OpenWeatherMap    | Weather context     | 60 req/min |
| Google Gemini     | AI eco tips         | 60 req/min |
| OSM / MapLibre GL | Map tiles           | Unlimited |
| Nominatim         | Geocoding           | 1 req/s |
| Overpass API      | POI search          | Fair use |
| Firebase Spark    | Auth + Firestore    | Free tier |
| Google Drive API  | Image/Video Storage | Free tier |

---

## Quick Start

### 1 — Prerequisites
- Android Studio Ladybug or newer
- JDK 17+
- Xcode 15+ (iOS only)

### 2 — API keys
```bash
cp local.properties.template local.properties
# Edit local.properties and fill in:
#   CARBON_API_KEY   → https://www.carboninterface.com
#   WEATHER_API_KEY  → https://openweathermap.org/api
#   GEMINI_API_KEY   → https://aistudio.google.com
```

### 3 — Firebase
1. Create a project at https://console.firebase.google.com
2. Add an Android app with package `com.mmk.ecotrackplus`
3. Download `google-services.json` → place in `composeApp/src/androidMain/`
4. Enable **Authentication → Anonymous** sign-in
5. Enable **Firestore** and deploy rules:
   ```bash
   firebase deploy --only firestore:rules,storage
   ```

### 4 — Run

```bash
# Verify all 26 unit tests pass
./gradlew :shared:desktopTest

# Android
./gradlew :composeApp:assembleDebug

# Desktop JVM
./gradlew :composeApp:run

# Web (WASM)
./gradlew :composeApp:wasmJsBrowserRun
```

---

## Unit Tests (26 total)

| File | Tests | What |
|---|---|---|
| `CarbonCalculatorTest` | 11 | IPCC AR6 factors, edge cases, derived fields |
| `StreakEngineTest` | 9 | Streak calc, badge tier thresholds |
| `CarbonTrackerViewModelTest` | 6 | MVI intents, Turbine Flow assertions |

---

## Roadmap

| Phase | Weeks | Status |
|---|---|---|
| 1 — Foundation | 1–3 | ✅ **Done** — scaffold, CI/CD, design system, Carbon Tracker |
| 2 — Auth + Carbon | 4–7 | 🔜 Firebase Auth, Dashboard, Impact Report |
| 3 — Habits + Map | 8–11 | 🔜 Streaks, badges, MapLibre OSM community map |
| 4 — AI + Market | 12–15 | 🔜 Gemini tips, TFLite, Green Marketplace |
| 5 — Release | 16–18 | 🔜 Play Store, App Store, Desktop, Web deploy |

---

## Design Tokens

| Role | Value |
|---|---|
| Primary | Forest Green `#22C55E` |
| Secondary | Ocean Blue `#0EA5E9` |
| Accent | Teal `#2DD4BF` |
| AI / Gemini | Purple `#C084FC` |
| Streak / Badge | Amber `#FBBF24` |
| CO₂ Low (<5 kg) | Green |
| CO₂ Mid (<10 kg) | Amber |
| CO₂ High (>10 kg) | Red |

## Used Libraries

| Name              |
|-------------------|
| AndroidX - Android Jetpack libraries          |
| Compose - Jetpack Compose Multiplatform        |
| Firebase - Firebase services          |
| Google APIs - Google API clients and authentication       |
| Koin - Dependency injection    |
| Kotlin - Kotlin standard libraries, coroutines, serialization   |
| Ktor - HTTP client  |
| MapLibre - Maps SDK |
| SQLDelight - Database |
| Testing - Testing frameworks |
| Voyager - Navigation |