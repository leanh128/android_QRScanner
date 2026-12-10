# Languages: solution

Skill: `.claude/skills/localization/SKILL.md`.

- Files: `app/src/main/res/values/strings.xml` (default, English) and `values-de`, `values-es`, `values-fr`, `values-ja`. The four translations have the same 16 translatable keys as the default file (checked: no missing or extra keys, placeholders match); the default file has one more, `result_page_indicator` (`translatable="false"`, "n / total").
- Keys: app/title/button/hint strings for the scanner, result and generator screens, plus the Wi-Fi texts (`button_connect_wifi`, `button_turn_on_wifi`, `button_connecting`, `toast_wifi_*`).
- Text still hard-coded: layout `activity_scan.xml` ("Gallery", "Create QR"), `ScanActivity` toasts ("Camera permission is required", "No QR code found in the image", "Failed to load image"), `QRGeneratorActivity` ("IO Error", chooser title "Sharing QR code") (backlog B3). The text-result search button uses `@android:string/search_go`, localised by Android.
- Library resources: `barcodescanner/src/main/res/values*/` hold viewfinder numbers and colors only, no user text.
- Android resolves the language from the device locale; `supportsRtl="true"` is set for future RTL languages.
- Format arguments use positional placeholders (`%1$s`, `%1$d`) so word order can change per language.
- No script checks parity: compare key counts with `grep -c "<string "` per file (see the skill).

## Why it is built this way
- Plain Android resources and the system language: no picker, no runtime locale handling, no extra dependency.
