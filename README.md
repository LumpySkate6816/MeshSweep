# MeshSweep

A fast, offline-first **subnet & Access Point BSSID scanner** for Android built with pure Kotlin, Jetpack Compose, Material 3, and standard Java/Android networking APIs — zero proprietary dependencies, zero analytics, and zero cloud calls.

> **Current Version:** `v1.0.0`
> **Package:** `com.lumpyskate.meshsweep`

---

## Features

### Subnet Scanner & Device Discovery
- **Parallel CIDR Sweeping:** Scans `/24` and larger subnets using Kotlin Coroutines (`Dispatchers.IO`) with configurable `Semaphore` concurrency, ICMP reachability, quick TCP probes (`22, 53, 80, 443, 445, 554, 8080, 62078`), reverse DNS, and a large-subnet confirmation prompt (`> 512` hosts).
- **Prominent AP & Gateway Cards:** Dedicated tappable cards for both the **Matched Access Point** and the **Default Gateway** — tap the gateway to launch its admin page directly (`https://` when port `443`/`8443` is open, otherwise `http://`).
- **Offline Device Categorization:** Best-effort classification (`Router / AP`, `Gateway`, `Web Server`, `Server / NAS`, `PC / Workstation`, `Phone / Tablet`, `Camera / Media`, `Printer`, `IoT / Smart`, `This Device`, or `Unknown` when unsure), updated automatically after extended port scans.
- **Search & Quick Filters:** Filter responding hosts and search instantly by IP, hostname, MAC address, or vendor.

### Smart BSSID-to-AP Matching
- **Three-Layer Matcher:** Compares responding LAN hosts against your connected Wi-Fi **BSSID** using **Exact MAC Match**, **Near-MAC / Same-AP Radio Match** (handles `+0x02` locally-administered bit flips and last-octet shifts across 2.4 / 5 / 6 GHz radios), and a non-root **Heuristic AP Fallback** using DNS/HTTP ports, banners, and vendor OUIs.
- **Multi-Source Neighbor Resolution:** Warms multicast caches and probes NetBIOS (`UDP 137`), SSDP, and HTTP banners for leaked MACs when kernel ARP access is restricted.

### Device Detail Sheet & Extended Port Scan
- **Inspector Bottom Sheet:** View copyable IP and MAC addresses, MAC resolution source, response time, BSSID match rationale, and HTTP/SSDP banner readout.
- **Extended Port Probe:** Run deeper on-demand scans (`23, 1400, 1883, 3000, 5000, 5001, 6053, 8443, 9100`) and open the host's Admin Web UI in one tap.

### Offline OUI Database, History & Export
- **Embedded IEEE OUI Table:** 64 built-in vendor prefixes for instant offline manufacturer lookups with zero network requests.
- **Persistent Scan History & Diffs:** Saves the last 15 scans on-device (`SharedPreferences` + `org.json`) and tracks joined/departed hosts plus AP/BSSID changes.
- **Survey Report Export:** Export scan results as **CSV** or **JSON** via the Android Share Sheet.

### Settings, Languages & Motion
- **Full-Screen Settings Page:** Accessible from the gear icon in the top bar, grouping **Language**, **Appearance & Style**, and an **About MeshSweep** card (version badge, license summary, and direct **Open GitHub Repository** button).
- **Multi-Language Support (i18n):** Auto-detects the device's system language by default (`Locale.getDefault()`) with instant live switching — no restart required:
  - **5 supported languages:** Magyar (Hungarian, primary), English, Deutsch (German), Español (Spanish), and Français (French).
- **Customizable Material 3 Style:** Light/Dark mode, 4 tonal presets (`Slate Teal`, `Cobalt Indigo`, `Pine Emerald`, `Copper Amber`), a **Custom RGB color selector** (sliders + hex code), and `Comfortable` / `Compact` list density persisted locally.
- **Android Predictive Back Navigation:** Swiping back from either edge smoothly scales down Settings, rounds its corners, shifts with your finger, and reveals the dimmed Scanner screen underneath — springing back if cancelled or completing cleanly on release while preserving scroll position.

### Android 10–16 Limitations & Accuracy
- **Blocked `/proc/net/arp` & `ip neigh`:** On non-root Android 11–16, SELinux blocks kernel ARP reads. MeshSweep relies on multicast cache warming, NetBIOS, SSDP, and HTTP banners, then falls back to heuristic AP matching when no MAC is exposed.
- **Wide Network Accuracy:** On home or small mesh networks, AP pinpointing is generally accurate. On wide enterprise or hotel networks with many identical APs, non-root Android cannot reliably distinguish the exact AP unless it leaks its MAC over NetBIOS, HTTP, or UPnP.
- **Redacted BSSID (`02:00:00:00:00:00`):** Android requires `ACCESS_FINE_LOCATION`, `NEARBY_WIFI_DEVICES` (without `neverForLocation`), and **system Location Services enabled** to expose the real SSID and BSSID.

---

## Requirements & Tech Stack

- **Android:** `minSdk = 29` (Android 10+) / `compileSdk = 35` / `targetSdk = 35`
- **Build Tools:** Android Studio Ladybug (or newer), JDK 17
- **Language / UI:** Kotlin, Jetpack Compose (`compose-bom:2025.02.00`), Material 3, Material Icons Extended
- **Concurrency:** Kotlin Coroutines (`kotlinx-coroutines-android:1.9.0`)
- **Networking:** Pure Java / Android networking APIs (`ConnectivityManager`, `NetworkCallback`, `Socket`, `DatagramSocket`, `MulticastLock`)
- **Persistence:** On-device `SharedPreferences` + `org.json` (scan history, theme, and language preferences)
- **Hardware Note:** Use a physical Android 10–16 device connected to Wi-Fi — emulators don't expose real LAN neighbor tables.

---

## Project Setup

### 1. Source Files
The Android app lives under `app/src/main/java/com/lumpyskate/meshsweep/`:

| File | Purpose |
| --- | --- |
| `MainActivity.kt` | Compose entry point, runtime permissions & lifecycle |
| `data/Models.kt` | Network, host, port, match & device category models |
| `data/AppStrings.kt` | System-detected i18n strings (HU, EN, DE, ES, FR) |
| `data/ThemePrefs.kt` | `SharedPreferences` store for theme & language |
| `data/ScanHistoryStore.kt` | On-device snapshot history & diff calculation |
| `net/WifiContextProvider.kt` | `NetworkCallback` with `FLAG_INCLUDE_LOCATION_INFO` |
| `net/NeighborResolver.kt` | `ip neigh`, NetBIOS, SSDP & HTTP banner probing |
| `net/BssidMatcher.kt` | Exact, Near-MAC radio & heuristic AP matcher |
| `net/DeviceClassifier.kt` | Offline heuristic device category classifier |
| `net/OuiLookup.kt` | Embedded offline IEEE OUI vendor prefix table |
| `net/SubnetScannerEngine.kt` | Parallel Coroutines + `Semaphore` subnet scanner |
| `net/ReportExporter.kt` | CSV / JSON report builder & Share Sheet launcher |
| `ui/theme/Theme.kt` | Dynamic Material 3 theme & RGB contrast blending |
| `ui/ScannerViewModel.kt` | `StateFlow` coordination, filters & extended scans |
| `ui/DeviceDetailSheet.kt` | Host inspector & extended port scan bottom sheet |
| `ui/MeshSweepApp.kt` | Scanner dashboard, predictive-back Settings & History |

### 2. Multi-Architecture APK Splits (`app/build.gradle.kts`)
ABI splits are pre-configured so Gradle outputs smaller per-architecture APKs plus a universal fallback (with automatic per-ABI `versionCode` suffixes):

```kotlin
android {
    splits {
        abi {
            isEnable = true
            reset()
            include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            isUniversalApk = true
        }
    }
}
```

| File | Device |
| --- | --- |
| `app-arm64-v8a-release.apk` | Most modern Android phones (64-bit ARM) — **recommended** |
| `app-armeabi-v7a-release.apk` | Older 32-bit ARM Android devices |
| `app-x86_64-release.apk` | 64-bit emulators & ChromeOS |
| `app-x86-release.apk` | Legacy 32-bit emulators |
| `app-universal-release.apk` | Works on any CPU architecture |

### 3. `AndroidManifest.xml` Permissions & Back Navigation
| Permission | Purpose |
| --- | --- |
| `INTERNET` / `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | Subnet sweeping, TCP probes, and Wi-Fi link metadata |
| `CHANGE_WIFI_MULTICAST_STATE` | SSDP / mDNS cache warming |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Required by Android to read SSID and BSSID |
| `NEARBY_WIFI_DEVICES` | Android 13+ Wi-Fi info access (intentionally omits `neverForLocation`) |

The `<application>` tag enables predictive back and preserves launcher icons:

```xml
<application
    android:allowBackup="false"
    android:enableOnBackInvokedCallback="true"
    android:icon="@mipmap/ic_launcher"
    android:roundIcon="@mipmap/ic_launcher_round"
    android:label="MeshSweep"
    android:supportsRtl="true"
    android:theme="@android:style/Theme.Material.NoActionBar">
```

### 4. Build Commands
```bash
# Debug APKs (one per ABI + universal)
./gradlew assembleDebug

# Release APKs (configure signing in Android Studio first)
./gradlew assembleRelease
```

Output APKs appear in `app/build/outputs/apk/debug/` or `app/build/outputs/apk/release/`.

---

## Usage Quick Start

1. **Grant Location & Wi-Fi Permissions:** Allow Wi-Fi/Location permissions and keep system Location Services on so Android exposes the real SSID and BSSID.
2. **Sweep Your Subnet:** Adjust concurrency if desired and tap **Scan Subnet** to discover online hosts, open ports, and your active Access Point.
3. **Inspect or Open Admin UI:** Tap the **Default Gateway** card to open its web interface, or tap any host/AP card to inspect details, run an **Extended Port Scan**, or copy IP/MAC info.
4. **Customize, Translate & Export:** Open **History** to compare or export CSV/JSON reports, **OUI Lookup** for offline vendor checks, or **Settings** (gear icon) to change language, theme, RGB accent, or density.

---

## Exported Defaults

This archive was exported with **Copper Amber**, **dark** mode, **comfortable** list density, and **System Default (auto-detect)** language. All of these can be changed live inside **Settings** with no restart required.

---

## Changelog Highlights

- **Language & Settings Update**
  - Multi-language localization with **automatic system language detection** and instant live switching in **Settings**
  - **5 supported languages:** Magyar (primary), English, Deutsch, Español, and Français
  - Translated device categories, scan statuses, MAC source labels, vendor placeholders, and BSSID match explanations
  - Dedicated full-screen **Settings** page replacing the old palette popup, with a new **About MeshSweep** card (version badge, license summary, GitHub link)
  - Native **Android predictive back** transition (`PredictiveBackHandler` + `enableOnBackInvokedCallback="true"`) with preserved scroll position and rotation state
  - Preserved `@mipmap/ic_launcher` and `@mipmap/ic_launcher_round` manifest attributes
- **v1.0.0 — Initial Android Release**
  - Parallel CIDR subnet scanner, three-layer BSSID-to-AP matcher, tappable Gateway & AP cards, offline device categorization, extended port scan, OUI vendor lookup, scan history/diffs, CSV/JSON export, and customizable Material 3 styling with RGB color picker
  - Multi-ABI Gradle splits (`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`, plus universal APK)

---

## License

MeshSweep is released under the **MIT License** — see [LICENSE](LICENSE). Third-party open-source dependencies (AndroidX, Jetpack Compose, Material 3, Kotlin, Coroutines) are licensed under the **Apache License 2.0** — see [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).

---

## Repository

https://github.com/LumpySkate6816/MeshSweep
