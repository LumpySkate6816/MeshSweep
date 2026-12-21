# Third-Party Open-Source Licenses

MeshSweep includes zero proprietary SDKs. All third-party runtime libraries listed below are open source and declared in `app/build.gradle.kts`.

## Runtime Libraries (Apache License 2.0)

| Dependency | Maintainer | License |
| --- | --- | --- |
| `androidx.compose:compose-bom` (Material 3, UI, Icons) | Google / Android Open Source Project | Apache License 2.0 |
| `androidx.core:core-ktx` | Google / Android Open Source Project | Apache License 2.0 |
| `androidx.activity:activity-compose` | Google / Android Open Source Project | Apache License 2.0 |
| `androidx.lifecycle:lifecycle-runtime-ktx` | Google / Android Open Source Project | Apache License 2.0 |
| `androidx.lifecycle:lifecycle-viewmodel-compose` | Google / Android Open Source Project | Apache License 2.0 |
| `org.jetbrains.kotlinx:kotlinx-coroutines-android` | JetBrains s.r.o. | Apache License 2.0 |
| Kotlin Standard Library | JetBrains s.r.o. | Apache License 2.0 |

Full text of the Apache License 2.0: https://www.apache.org/licenses/LICENSE-2.0

## Data Notes
- **OUI Vendor Prefix Table (`OuiLookup.kt`)**: Contains a compact curated mapping of public IEEE 3-byte OUI prefixes to manufacturer names. If you later bundle the full downloadable IEEE Registration Authority MA-L (`oui.csv`) registry, retain IEEE attribution and review IEEE's public listing terms.
- **Note on License Choice**: If you prefer a license with an explicit patent grant (matching AndroidX and Kotlin) or copyleft terms, you can swap `LICENSE` to **Apache-2.0** or **GPL-3.0** before publishing your repository.
