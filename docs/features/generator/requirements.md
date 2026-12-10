# Generator: requirements

The QR generator screen (`QRGeneratorActivity`), opened from the scan screen's "create QR" button.

1. The user types or pastes text and taps Generate; a QR code of that text appears below and the view scrolls to it. Scanning the code gives back exactly that text, in any language (Vietnamese, Japanese...). The code stays on screen after rotation.
2. Empty input shows a message and generates nothing. Generating the same text again only closes the keyboard.
3. A clear button empties the field; tapping outside the field closes the keyboard.
4. After generating, a share button sends the QR code as an image through the system share sheet.
5. The screen stays awake while it is open after a code was generated, and goes back to normal when it stops.
6. A banner ad is shown (see feature `ads`).
7. The entered text is not stored, logged or sent anywhere. Only the latest generated image is kept in the app's private files, replaced on every generation.
8. Texts are in all supported languages (see feature `languages`; the error toast and chooser title are translated).
