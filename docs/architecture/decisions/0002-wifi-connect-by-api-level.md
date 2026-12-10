# 0002: Wi-Fi connect by Android version

Status: implemented; the API 28 and 29 paths are unit-tested only for validation and result parsing, not on devices (see `docs/plans/roadmap.md`).

## Context
A `WIFI:` QR code should let the user join the network. Android changed the allowed ways to do that: legacy `WifiManager.addNetwork` works only up to API 28, `WifiNetworkSpecifier` (API 29+) gives an app-scoped connection,
and API 30+ has a system dialog that saves networks (`ACTION_WIFI_ADD_NETWORKS`). The app has minSdk 28 and targetSdk 37.

## Decision
| API | Mechanism (`WifiUtil`) | Permission asked on tap |
|---|---|---|
| 30+ | `createSaveNetworkIntent`: system dialog saves the network, Android connects by itself; result parsed by `parseSaveNetworkResult` | none |
| 29 | `connectModern`: `WifiNetworkSpecifier` + `requestNetwork` (30 s timeout, no internet capability). The link exists only for this app while the callback lives | fine location |
| 28 | `connectLegacy`: `addNetwork`/`updateNetwork` + `enableNetwork`, then wait until the phone is on the SSID (`registerNetworkCallback`, 30 s timeout) | fine location |

- Decisions (turn Wi-Fi on, ask permission, which path) are in `WifiResultViewModel`, which only sees the `WifiGateway` interface, so each API branch is unit-tested by faking `sdkInt`.
- `validate` rejects blank SSIDs and WPA passwords outside 8-63 characters; WEP is rejected on 29+. WPA3-only networks cannot be told apart in the QR payload, so WPA uses `setWpa2Passphrase`.
- The app never watches Wi-Fi after starting a connection; the fragment only listens for Wi-Fi on/off while visible, to update the button.
- Results are reported with in-app toasts (`WifiConnectResult` -> string), never with the password.

## Consequences
- (+) No location permission is needed on 30+, which is where most devices are.
- (-) On API 29 the "connected" result means an app-scoped link, not that the phone joined the network system-wide; the toast wording may mislead (backlog B10). `WifiUtil.disconnect` exists but nothing calls it.
- (-) `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` and `NEARBY_WIFI_DEVICES` are declared for all API levels although only 28-29 request location (backlog B2).
- `connectLegacy` lists saved networks only if location permission is held (`findConfiguredNetworkId`); otherwise it cannot update an existing entry and fails if `addNetwork` is refused.
- Changing any branch needs a device (or emulator) of that API level: unit tests cannot cover `WifiManager` behaviour.
