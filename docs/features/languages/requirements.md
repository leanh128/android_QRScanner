# Languages: requirements

1. The app follows the device language: English (default), German, Spanish, French, Japanese. Any other device language shows English.
2. Every user-visible string of the app is a resource in all 11 languages (English, de, es, fr, ja, pt, in = Indonesian, ru, ar = RTL, tr, ko) with the same placeholders. Strings that are not text are marked `translatable="false"`.
3. Layouts fit the longest language (German/French) on a 360 dp wide phone without cutting buttons or titles.
4. No in-app language picker (the system setting decides).
5. The library module `:barcodescanner` contains no user-visible text.

New code must not add hard-coded text.
