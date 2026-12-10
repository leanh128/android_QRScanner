# Languages: solution

Skill: `.claude/skills/localization/SKILL.md`.

- Files: `app/src/main/res/values/strings.xml` (default, English) and `values-de`, `values-es`, `values-fr`, `values-ja`. All five have the same 10 keys (`app_name`, `title_result`, `button_search`, `back`, `button_open_link`, `title_scan`, `generate`, `title_qr_generator`, `toast_empty_content`, `hint_qr_code_generate_hint`). `button_search`, `back` and `title_scan` have no users in code or layouts today.
- Text still hard-coded: layout `activity_scan.xml` ("Gallery", "Create QR"), `ScanActivity` and `QRGeneratorActivity` toasts and chooser title (see backlog B1). The result search button uses `android.R.string.search_go`, localised by Android.
- Library resources: `barcodescanner/src/main/res/values*/` hold viewfinder numbers and colors only, no user text.
- Android resolves the language from the device locale; `supportsRtl="true"` is set for future RTL languages.
- Format arguments use positional placeholders (`%1$s`, `%1$d`) so word order can change per language.
- No script checks parity: compare key counts with `grep -c "<string "` per file (see the skill).

## Why it is built this way
- Plain Android resources and the system language: no picker, no runtime locale handling, no extra dependency.
