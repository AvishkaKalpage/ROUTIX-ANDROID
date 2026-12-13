# ROUTIX Privacy Policy

**Effective date: 13 December 2026**

ROUTIX is an independent Android companion for checking a phone's local Wi-Fi connection and viewing information that a compatible router already displays in its administration page.

## Summary

ROUTIX does not create user accounts, show advertisements, include analytics or send dashboard information to a ROUTIX-operated server. Network and router information displayed by the app is processed locally on the device.

## Information accessed by the app

When you use the relevant features, ROUTIX may access and display:

- The active network type, private router gateway IPv4 address, phone's local IPv4 address and network interface name, provided by Android.
- Radio/network status values visibly rendered by the router, such as RSRP, RSRQ, SINR, RSSI, network type, band, cell ID and operator, when available.
- Rows from the router's visible Connected Devices table. These may include device/host names, local IP addresses, MAC addresses and SSID values.

The app only displays values that the connected router page makes available. Missing values are not invented. The signal history is a rolling in-memory view of up to 60 samples and is not uploaded to a server.

## Router login and credentials

You enter router credentials directly into the router's own administration page inside the app. ROUTIX does not inspect or export password field values, authorization headers, CSRF values, authentication tokens or session identifiers. Android WebView temporarily manages the router session cookies and storage so the router page can operate. When the router screen is destroyed, ROUTIX clears the WebView cookies and web storage.

The router itself may process credentials and keep its own logs according to its manufacturer's and network operator's practices. ROUTIX does not control those practices.

## How information is used and shared

Information accessed by ROUTIX is used only to display local network status, router-visible information and signal trends to you. ROUTIX does not sell, share or transmit this dashboard information to the developer, advertisers, analytics providers or other third parties.

The app communicates with the private router address you select or that Android reports as the Wi-Fi gateway. Some router administration pages support only local HTTP rather than HTTPS. Use the in-app router page only while connected to a trusted Wi-Fi network that you control.

## Permissions

- **Internet:** to connect to the router's local administration page and perform local TCP reachability checks.
- **Access network state:** to identify the active network and its gateway.
- **Access Wi-Fi state:** to identify whether the active connection is Wi-Fi.

ROUTIX does not request location, contacts, microphone, camera, SMS or phone permissions.

## Retention and deletion

The dashboard's live signal history and parsed router information are held in app memory. They are cleared when the app process ends. The in-app router WebView cookies and web storage are cleared when the router activity is destroyed. You can also clear ROUTIX's app storage or uninstall the app through Android settings.

ROUTIX does not maintain a cloud account or server-side profile for you, so there is no ROUTIX account to delete.

## Children

ROUTIX is a general-purpose network utility and is not designed specifically for children.

## Changes to this policy

This policy may be updated when app functionality changes. The effective date above will be revised when material changes are made.

## Contact

For privacy questions or to report a concern, please use the public project support page:
https://github.com/AvishkaKalpage/ROUTIX-ANDROID/issues

ROUTIX is an independent project and is not affiliated with or endorsed by SLT-Mobitel or any router manufacturer.
