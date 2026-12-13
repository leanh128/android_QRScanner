---
name: localization
description: Add or change user-visible text in QR Scanner (strings.xml in English, German, Spanish, French, Japanese). Use whenever a label, toast, hint, title, content description or error message is added, changed or removed.
---

# Localization

Feature docs: `docs/features/languages/`.

Languages: default English `app/src/main/res/values/strings.xml`, plus `values-de`, `values-es`, `values-fr`, `values-ja`, `values-pt`, `values-in` (Indonesian), `values-ru`, `values-ar` (RTL), `values-tr`, `values-ko` (24 translatable keys each). The library module has its own `barcodescanner/src/main/res/values*/` files (viewfinder sizes/colors, not user text).

## Rules
1. No literal user-visible text in Kotlin or layouts (`android:text="..."`, `Toast.makeText(ctx, "...")`, chooser titles, `contentDescription`). Use `R.string.*` / `getString`.
   Exceptions: debug logs (`ScanLog`, `Log.*`), `tools:text`, and values that are not text (`1 / 3` is `translatable="false"`).
2. A new key goes into **all 11** files in the same change, same name, same placeholders (`%1$s`, `%1$d`; keep positional numbering). Mark non-text keys `translatable="false"` (and then only in the default file).
3. Key naming: `button_*`, `title_*`, `toast_*`, `hint_*`; a toast says what happened and what to do, in one sentence, with no scanned content except the SSID the user already sees.
4. Escape apostrophes (`\'`) and `&` (`&amp;`); use an ellipsis character `…` like the existing strings.
5. Short labels: buttons and toolbar titles must fit one line on a 360 dp wide phone in German and French (the longest); check on a device or in the layout preview.
6. Translate in plain, friendly UI language; keep brand and technical terms (QR, Wi-Fi/WLAN) consistent with the existing file for that language.
7. Removing a key: remove it from all 11 files.

## Check (no script yet)
```
grep -c "<string " app/src/main/res/values*/strings.xml        # translatable counts should match across the 11 files (default has one extra translatable="false")
```
Also grep Kotlin/layouts for new literals: `Grep` `Toast.makeText\(.*"` and `android:text="[^@]`. Known leftovers are listed in `docs/plans/backlog.md`: fix them when you touch the file.
