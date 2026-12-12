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
- A validated RFC 1918 private IPv4 gateway can be opened in the phone's browser; public, malformed, unavailable, and mobile-network gateways are rejected. ROUTIX does not collect or store router credentials.
- Explicit disconnected/unknown states; no simulated router data.
- GitHub Actions workflow configured to run unit tests and upload a debug APK.
- Router login/API compatibility and model-specific integration are not verified yet.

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
- The pure Kotlin network and URL-validation logic was manually compiled and checked locally; a current full Android/Gradle CI run is still pending.

Run the focused unit tests locally with:

```bash
gradle --no-daemon :app:testDebugUnitTest
```
