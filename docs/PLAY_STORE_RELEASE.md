# ROUTIX — Google Play release information

## Store listing draft

**App name:** ROUTIX

**Short description:**
Monitor your local router, connected devices and live signal metrics.

**Full description:**
ROUTIX is a local-network companion that helps you inspect your Wi-Fi router connection and view information already shown by a compatible router.

**What you can do**
- Detect your current Wi-Fi router gateway and your phone's local network details.
- Open the router administration page in a host-restricted in-app browser and sign in manually.
- View the connected-device table exposed by the router.
- Monitor available radio metrics such as RSRP, RSRQ, SINR and RSSI.
- See conservative signal-quality guidance and a short rolling signal history.
- Run read-only reachability checks on common router administration ports.

**Privacy by design**
ROUTIX processes dashboard information on your device. It does not include advertising, analytics, user accounts or a ROUTIX cloud service. Router credentials are entered directly into the router page and are not read or stored by ROUTIX.

**Compatibility**
Router features depend on the router model, firmware and administration page. Live signal and connected-device reading require a compatible page and a manual router sign-in. The initial compatibility work was performed against an SLT-Mobitel 4G LTE router displaying firmware S20_1.13.4; the exact hardware model and a stable direct API have not been independently confirmed. Do not advertise universal router compatibility.

ROUTIX is an independent project and is not affiliated with SLT-Mobitel or any router manufacturer.

## Privacy policy URL

https://github.com/AvishkaKalpage/ROUTIX-ANDROID/blob/main/docs/PRIVACY_POLICY.md

## Data Safety form — engineering guidance only

Based on the current code and intended operation:
- No ROUTIX account creation.
- No advertising or analytics SDK.
- No developer-operated backend.
- Router/network details are processed locally and are not sent to the developer.
- The app accesses local network state and communicates with the user's private router.

Review every Data Safety answer against the exact Play Console questions and final release build before submission. The developer remains responsible for declarations.

## Release checklist

- Upload the signed Android App Bundle (AAB) produced for version 1.0.0, not only an APK.
- Enroll in Play App Signing and protect the upload key and its password separately.
- Provide a public privacy-policy URL in Play Console and keep the in-app Privacy & Safety entry.
- Complete the Data Safety form and content rating questionnaire.
- Prepare a 512 × 512 store icon, a 1024 × 500 feature graphic and real-device screenshots.
- Test installation and router workflows on supported devices/firmware.
- Complete any closed-testing requirement shown for the developer account.
- Confirm app title, screenshots, feature claims and support contact before production rollout.

The CI workflow can compile and test the release bundle, but it cannot submit the app to Play Console or guarantee Google approval.
