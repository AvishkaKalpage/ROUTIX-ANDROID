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

## Current milestone: project foundation

- Native Android application module and initial dark dashboard.
- Explicit disconnected/unknown states; no simulated router data.
- GitHub Actions workflow to build and upload a debug APK.
- Router discovery and model-specific integration are not implemented yet.

## Build

The GitHub Actions workflow builds the debug APK with Gradle 8.11.1 and JDK 17. You can also open the project in Android Studio, install the Android SDK 35 platform, sync Gradle, and run the `app` debug variant.

## Next engineering milestones

1. Verify the CI build and resolve any build errors.
2. Detect the active Wi-Fi/network and determine the local gateway without requesting unnecessary permissions.
3. Identify the router's reachable management interface and supported capabilities.
4. Add read-only integration for a confirmed router model before implementing settings changes.

Router features depend on the exact model, firmware, local admin interface/API, and network permissions. A feature will remain unavailable until support is verified.


## Quality checks

- Network status unit tests cover Wi-Fi gateway detection, missing gateway, non-Wi-Fi connections, and unavailable values.
- CI runs unit tests before assembling the debug APK.

Run the focused unit tests locally with:

```bash
gradle --no-daemon :app:testDebugUnitTest
```
