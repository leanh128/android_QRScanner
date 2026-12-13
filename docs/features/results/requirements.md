# Results: requirements

What the user sees and can do after a scan (`ScanResultActivity`).

1. One page per scanned code, swipeable. With more than one code a page indicator is shown on top: an "n of total" pill and a segmented bar (current segment solid and wider, seen ones tinted, upcoming faint; theme colours, readable in dark mode). One code: no indicator. Up to 20 pages.
2. Each page shows the code's text, its preview crop (when there is one) and one main action, chosen by the code type:
   - **Link** (`Patterns.WEB_URL` match, with or without `http(s)://`): button "Open link" opens it in the browser. Tapping the result text does the same.
   - **Wi-Fi** (`WIFI:S:...;T:...;P:...;H:...;;`): button connects. If Wi-Fi is off, the button reads "Turn on Wi-Fi to connect" and opens the Wi-Fi panel/settings. While connecting the button shows "Connecting…".
   - **Text** (anything else): the main action (system "search" label) searches the web for the text.
3. Links are never opened automatically: only on the user's tap.
4. Wi-Fi connect by Android version:
   - 30+: the system "save network" dialog; no runtime permission; success = saved ("your phone will connect shortly"); cancel is not an error.
   - 29: in-app connection through a network request (a link for this app only, see ADR 0002); asks for location permission first.
   - 28: legacy in-app connection (adds the network, waits until the phone is on it); asks for location permission first.
   - Denied permission -> a message, nothing connects. WEP is unsupported on 29+; invalid payloads (blank SSID, WPA password not 8-63 characters) show a clear message. Each outcome is reported with the network name (SSID).
5. The Wi-Fi button state follows the real Wi-Fi state when the screen is visible.
6. Result screens survive rotation, process death and the back button; back returns to the scanner, which scans again.
7. A banner ad is shown at the bottom (see feature `ads`).
8. Wi-Fi outcomes (connected, saved, failed, invalid code, unsupported security, permission denied) are shown as in-app toasts (queued, one at a time, identical consecutive toasts dropped).
9. Wi-Fi passwords and scanned content are never logged.
