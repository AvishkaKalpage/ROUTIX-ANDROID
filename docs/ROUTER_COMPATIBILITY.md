# Router compatibility investigation

## Target observed in the user's home network

- Admin gateway: private IPv4 gateway discovered by Android.
- Admin UI branding: SLT-Mobitel 4G LTE.
- Firmware string shown in the UI: `S20_1.13.4`.
- The signed-in UI exposes Home, Quick Settings, Device Settings, Firewall, and System Settings.
- Device Settings visibly includes Connected Devices, DHCP, PIN Management, Static IP, Static Routing, DDNS, Cell Locking, Backup Data, Internet Settings, Statistics Settings, and Wi-Fi Settings.
- Wi-Fi Settings visibly includes Wi-Fi Switch, SSID Settings, WPS Settings, MAC Filter, and Advanced Settings.
- The router's connected-device page displayed Wi-Fi clients with hostname, IP address, and MAC address. These were only visually observed in the user's browser; ROUTIX has not retrieved them.
- The Data Management page warned that usage is approximate and should be checked with the network operator.

## External documentation comparison

A public 4G router user guide for the PROception BLA4GROUTER has a highly similar administration layout and documents SSID/password setup, connected devices, MAC filtering, DHCP, cell locking, firewall options, and ping/trace. The guide itself warns that features and screenshots may vary by model, software version, location, and provider.

Reference: [PROception BLA4GROUTER user guide](https://www.kdelectronics.ie/sites/admin/plugins/elfinder/files/kdtrade/ExtraDocs/37047/Blake-Instructions-LTE_Products-BLA4GROUTER.pdf)

This is evidence of a related interface/product family, not proof that the user's SLT-Mobitel unit is exactly that retail model or that every documented feature is enabled in firmware S20_1.13.4.

## API research and compatibility caution

A public reverse-engineering project documents a ZLT/ZTE `reqproc` JSON API, including read and write routes and a nonce/CSRF-based login flow. Its protocol notes explicitly say it was live-verified on an MTN ZLT T10D MAX / ZTE NV8645 CPE and that field names, session behavior, and firmware details can differ across devices.

Reference: [ZLT/ZTE reqproc protocol notes](https://gh.poscat.moe/exbyte-dev/zltrouter/blob/master/docs/protocol.md)

ROUTIX must not copy that protocol into the app as if it were confirmed for this router. The next safe investigation is to inspect the target router's own served HTML/JavaScript on the local network, identify its actual read-only endpoints and authentication/session scheme, and verify responses on this firmware before implementing an API client.

## Implementation gates

1. Confirm the exact hardware model if available from a non-sensitive System Information page or device label; do not infer it solely from the firmware string.
2. Inspect only the router's own served frontend assets to discover endpoint names and request formats.
3. Implement read-only status and client-list retrieval first, with bounded timeouts and strict private-gateway validation.
4. Verify returned values against the router's own admin UI.
5. Add configuration changes only after endpoint semantics, authentication, CSRF protections, and recovery behavior are verified.
6. Never commit admin credentials, session cookies, CSRF tokens, IMEI, IMSI, MAC addresses, WAN IPs, or other unique router identifiers.

## Current ROUTIX status

ROUTIX currently discovers the Android Wi-Fi gateway and opens the admin page in the external browser. It does not yet authenticate to the router, read router API data, or change router settings.
