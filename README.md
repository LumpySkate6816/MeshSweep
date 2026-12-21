# MeshSweep

An offline-first **Material 3 Android subnet & Access Point BSSID scanner** built with pure Kotlin, Jetpack Compose, and standard Java/Android networking APIs — inspired by Angry IP Scanner and Nmap, with zero proprietary dependencies.

## Why MeshSweep?

On home mesh networks, repeaters, and hotel or enterprise Wi-Fi, the Access Point you're connected to often has a different IP from the `.1` default gateway. MeshSweep sweeps your active Wi-Fi subnet, classifies responding devices, links your **Default Gateway** directly to its admin page, and compares responding hosts against your connected **BSSID** to pinpoint the active Access Point.

## Features

- **High-Speed Parallel Subnet Scanner** — Sweeps `/24` and larger CIDR ranges using Kotlin Coroutines (`Dispatchers.IO`) with configurable `Semaphore` concurrency, ICMP reachability, quick TCP probes (`22, 53, 80, 443, 445, 554, 8080, 62078`), reverse DNS, and a large-subnet confirmation prompt (`> 512` hosts).
- **Smart BSSID-to-AP Matching** — Three-layer matcher checking **Exact MAC Match**, **Near-MAC / Same-AP Radio Match** (handles `+0x02` locally-administered bit flips and last-octet shifts across 2.4 / 5 / 6 GHz radios), and a non-root **Heuristic AP Fallback** using DNS/HTTP ports, banners, and vendor OUIs.
- **Prominent Gateway & Admin Launcher** — Dedicated tappable cards for both the **Matched Access Point** and the **Default Gateway** (opens `https://` when port `443`/`8443` is open, otherwise `http://`).
- **Offline Device Categorization** — Best-effort classification (`Router / AP`, `Gateway`, `Web Server`, `Server / NAS`, `PC / Workstation`, `Phone / Tablet`, `Camera / Media`, `Printer`, `IoT / Smart`, `This Device`, or `Unknown` when unsure), updated automatically after extended port scans.
- **Device Detail Sheet & Extended Port Scan** — Copyable IP/MAC, MAC resolution source, BSSID match rationale, HTTP/SSDP banner readout, extended port probe (`23, 1400, 1883, 3000, 5000, 5001, 6053, 8443, 9100`), and Admin Web UI launcher.
- **Offline IEEE OUI Vendor Database** — 64 built-in vendor prefixes with zero network requests.
- **Scan History, Change Diffs & Survey Export** — Saves the last 15 scans on-device (`SharedPreferences` + `org.json`), tracks joined/departed hosts and AP/BSSID shifts, and exports **CSV** / **JSON** reports via the Android Share Sheet.
- **Customizable Material 3 Style** — Live Light/Dark mode, 4 tonal presets (`Slate Teal`, `Cobalt Indigo`, `Pine Emerald`, `Copper Amber`), **Custom RGB color selector** (sliders + hex code), and `Comfortable` / `Compact` density persisted locally.

## Android 10–16 Limitations & Accuracy

- **Blocked `/proc/net/arp` & `ip neigh`**: On non-root Android 11–16, kernel ARP reads are blocked by SELinux. MeshSweep warms multicast caches and checks NetBIOS (`UDP 137`), SSDP, and HTTP banners for leaked MACs, then falls back to heuristic AP matching when no MAC is exposed.
- **Accuracy on wide networks**: On a home or small mesh network with one AP and one gateway, the heuristic accurately identifies the AP. On a wide enterprise or hotel network with many identical APs from the same vendor, non-root Android cannot reliably distinguish which exact AP you're connected to unless that AP leaks its MAC over NetBIOS, HTTP, or UPnP.
- **Redacted BSSID (`02:00:00:00:00:00`)**: Android requires `ACCESS_FINE_LOCATION`, `NEARBY_WIFI_DEVICES` (without `neverForLocation`), and **system Location Services enabled** to expose your real SSID and BSSID.

## Permissions

| Permission | Purpose |
| --- | --- |
| `INTERNET` / `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | Subnet sweeping, TCP probes, and Wi-Fi link metadata |
| `CHANGE_WIFI_MULTICAST_STATE` | SSDP / mDNS cache warming |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Required by Android to read SSID and BSSID |
| `NEARBY_WIFI_DEVICES` | Android 13+ Wi-Fi info access (intentionally omits `neverForLocation`) |

All scanning runs locally on your device. No analytics, cloud APIs, or telemetry are included.

## Project Structure

```
app/src/main/java/com/lumpyskate/meshsweep/
├── MainActivity.kt               # Compose entry point, permissions & lifecycle
├── data/
│   ├── Models.kt                 # Network, host, port, match & category models
│   ├── ThemePrefs.kt             # SharedPreferences store for presets & RGB theme
│   └── ScanHistoryStore.kt       # On-device snapshot history & diff calculation
├── net/
│   ├── WifiContextProvider.kt    # NetworkCallback with FLAG_INCLUDE_LOCATION_INFO
│   ├── NeighborResolver.kt       # ip neigh, NetBIOS, SSDP & HTTP banner probing
│   ├── BssidMatcher.kt           # Exact, Near-MAC radio & heuristic AP matcher
│   ├── DeviceClassifier.kt       # Offline heuristic device category classifier
│   ├── OuiLookup.kt              # Embedded offline OUI vendor prefix table
│   ├── SubnetScannerEngine.kt    # Parallel Coroutines + Semaphore scanner
│   └── ReportExporter.kt         # CSV / JSON builder & Share Sheet launcher
└── ui/
    ├── theme/Theme.kt            # Dynamic Material 3 theme & RGB contrast blending
    ├── ScannerViewModel.kt       # StateFlow coordination, filters & extended scans
    ├── DeviceDetailSheet.kt      # Host inspector & port scanner modal sheet
    └── MeshSweepApp.kt           # Main dashboard, Style sheet & History sheet
```

## Building Multi-Architecture APKs

`app/build.gradle.kts` is pre-configured with ABI splits so Gradle builds separate smaller APKs per CPU architecture plus a universal fallback:

- `app-arm64-v8a-release.apk` — Modern 64-bit Android phones *(recommended)*
- `app-armeabi-v7a-release.apk` — Older 32-bit Android devices
- `app-x86_64-release.apk` — 64-bit emulators & ChromeOS
- `app-x86-release.apk` — Legacy 32-bit emulators
- `app-universal-release.apk` — Works on any architecture

### Requirements
- Android Studio Ladybug (or newer) with JDK 17
- Physical Android 10–16 device connected to Wi-Fi (emulators don't expose real LAN neighbor tables)

### Commands
```bash
# Debug APKs (one per ABI + universal)
./gradlew assembleDebug

# Release APKs (configure signing in Android Studio first)
./gradlew assembleRelease
```

Output APKs appear in `app/build/outputs/apk/debug/` or `app/build/outputs/apk/release/`.

## Exported Theme Defaults
This archive was exported with **Copper Amber**, **dark** mode, and **comfortable** list density. You can change any of these live inside the app via the Palette button.
