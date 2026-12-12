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

## Current milestone: local network discovery

- Native Android application module and dark dashboard.
- Read-only detection of the active network, IPv4 default gateway, phone IPv4 address, and interface name.
- Mobile-network gateways are never labelled as router gateways.
- A validated gateway can be opened in the phone's browser; ROUTIX does not collect or store router credentials.
- A read-only TCP reachability check probes common router admin ports (80, 443, 8080, 8443) on the validated private gateway from an IO thread. It reports port reachability only and does not authenticate or modify router settings.
- Explicit disconnected/unknown states; no simulated router data.
- GitHub Actions workflow configured to run unit tests and upload a debug APK.
- On-device testing confirmed the SLT-Mobitel 4G LTE admin page is reachable at the detected private gateway after the user signs in through the external browser.
- Observed admin UI reports firmware `S20_1.13.4` and exposes Home, Quick Settings, Device Settings, Firewall, and System Settings sections. The exact hardware model and API endpoints are not yet independently verified.
- The Device Settings UI exposes connected Wi-Fi devices, DHCP, PIN management, static IP/routing, DDNS, cell locking, backup data, internet/statistics, and Wi-Fi settings. The Static Routing Table was observed empty in the user's current router session. These are observed menu capabilities only; ROUTIX does not yet read or change them.
- The Statistics Settings page is labelled Data Management; its control was observed Disabled and the page warns that usage is approximate and actual usage should be checked with the network operator. ROUTIX has not enabled or modified this setting.
- The Wi-Fi Settings page exposes a Wi-Fi Switch (observed Enabled), SSID Settings, WPS Settings, MAC Filter, and Advanced Settings. The screenshot confirms menu availability only; ROUTIX has not changed any wireless setting.
- A separate router compatibility investigation records the observed SLT admin UI, related public documentation, API research caveats, and the next safe verification gates (`docs/ROUTER_COMPATIBILITY.md`).
- No router credentials, session tokens, IMEI, IMSI, MAC addresses, or WAN identifiers are stored in the repository.

## Build

The GitHub Actions workflow builds the debug APK with Gradle 8.11.1 and JDK 17. You can also open the project in Android Studio, install the Android SDK 35 platform, sync Gradle, and run the `app` debug variant.

## Next engineering milestones

1. Verify the latest Android build and unit tests in GitHub Actions.
2. Test gateway detection on the target SLT Wi-Fi connection.
3. Identify the router's reachable management interface and supported capabilities.
4. Add read-only integration for a confirmed router model before implementing settings changes.

Router features depend on the exact model, firmware, local admin interface/API, and network permissions. A feature will remain unavailable until support is verified.


## Quality checks

- Unit tests cover Wi-Fi gateway detection, missing gateways, non-Wi-Fi connections, unavailable values, and IPv4 router-page URL validation.
- The CI workflow is configured to run unit tests before assembling the debug APK.
- The pure Kotlin network and URL-validation logic was manually compiled and checked locally; the Android Gradle unit tests and debug APK build have also passed in GitHub Actions.

Run the focused unit tests locally with:

```bash
gradle --no-daemon :app:testDebugUnitTest
```
