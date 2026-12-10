# Results: requirements

What the user sees and can do after a scan (`ScanResultActivity`).

1. One result: the code's text, its preview crop (when there is one), a back arrow in the toolbar.
2. The main action depends on the text:
   - **Link** (`Patterns.WEB_URL` match, with or without `http(s)://`): the button reads "Open link" and opens it in the browser; a link without a scheme is opened as `https://`.
   - **Anything else**: the button is the system "search" label and searches the web for the text.
   Tapping the result text does the same as the button. Empty text does nothing.
3. A link is never opened automatically: only when the user taps.
4. Back returns to the scanner, which scans again.
5. A banner ad is shown at the bottom (see feature `ads`).
6. Scanned content is not logged or sent anywhere by the app.
