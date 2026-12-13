# ROUTIX Android

ROUTIX is a native Android companion for compatible home routers, beginning with local-network discovery and capability checks.

## Product rules

- Do not fabricate router status, client lists, traffic, signal quality, or diagnostic results.
- Only expose controls confirmed to be supported by the connected router and firmware.
- Keep router credentials on-device. Never commit passwords, tokens, or private router details.
- Prefer documented local interfaces and least-privilege access.
- Build and verify each milestone before expanding functionality.

## Stack

- Kotlin
- Android Jetpack Compose / Material 3
- Gradle Kotlin DSL
- JDK 17, Android SDK 35, minimum Android API 26

## Current milestone: live read-only router companion

- Native Android dashboard with dark ROUTIX styling.
- Read-only detection of the active Wi-Fi network, IPv4 gateway, phone IPv4 address, and interface name. Mobile-network gateways are never labelled as router gateways.
- Validated private gateway navigation and read-only TCP reachability checks for common admin ports (80, 443, 8080, 8443).
- In-app router WebView stays restricted to the detected private router host. The user signs in manually; credentials remain in the WebView session and are not read or stored by ROUTIX.
- Connected-device list can be copied from the currently visible authenticated router table into the native dashboard (host name, IP, MAC, SSID).
- Live signal reader samples visible router status text every five seconds and updates the native dashboard while the authenticated router WebView remains alive.
- Signal metric cards parse available RSRP, RSRQ, SINR, RSSI, RSCP, Ec/Io, network type, band, cell ID, PCI, EARFCN, and operator values. Missing values are not fabricated.
- Signal quality labels and the combined radio-health summary are based only on available numeric radio metrics; they are not a speed test or a guarantee of throughput.
- A rolling 60-sample (approximately five-minute) history chart tracks available RSRP and SINR readings.
- Router compatibility investigation remains in `docs/ROUTER_COMPATIBILITY.md`. The observed SLT-Mobitel firmware is `S20_1.13.4`; exact hardware model and stable API contracts are not yet independently verified.
- The admin UI exposes DHCP, PIN management, static IP/routing, DDNS, cell locking, backup data, internet/statistics, Wi-Fi, firewall, and system menus. These are observed menu capabilities only; ROUTIX does not change router settings.
- The router's Data Management control was observed disabled and warns that usage is approximate. ROUTIX has not enabled or modified it.
- No router credentials, session tokens, IMEI, IMSI, MAC addresses, or WAN identifiers are committed to the repository.

## Build

The GitHub Actions workflow builds the debug APK with Gradle 8.11.1 and JDK 17. You can also open the project in Android Studio, install the Android SDK 35 platform, sync Gradle, and run the `app` debug variant.

## Next engineering milestones

1. Improve compatibility handling and clear unsupported/unknown states for the observed firmware.
2. Verify any additional read-only router data against the authenticated UI before exposing it.
3. Only add settings controls after the exact request format, confirmation flow, and safe rollback behavior are verified for the target hardware and firmware.

Router features depend on the exact model, firmware, local admin interface/API, and network permissions. A feature remains unavailable until support is verified; ROUTIX must not guess API commands or expose unverified controls.


## Quality checks

- Unit tests cover Wi-Fi gateway detection, missing gateways, non-Wi-Fi connections, unavailable values, and IPv4 router-page URL validation.
- The CI workflow is configured to run unit tests before assembling the debug APK.
- The pure Kotlin network and URL-validation logic was manually compiled and checked locally; the Android Gradle unit tests and debug APK build have also passed in GitHub Actions.

Run the focused unit tests locally with:

```bash
gradle --no-daemon :app:testDebugUnitTest
```


## Google Play release candidate

- App version: 1.0.0 (versionCode 3).
- compileSdk and targetSdk: Android API 36.
- Release validation runs unit tests, release lint, debug APK build, minified release APK build, and release Android App Bundle build.
- Public privacy policy: `docs/PRIVACY_POLICY.md`.
- Store listing and submission checklist: `docs/PLAY_STORE_RELEASE.md`.
- The Play Store upload must use a signed AAB and Play App Signing. Keep the upload keystore and password private and separate from the public source repository.
