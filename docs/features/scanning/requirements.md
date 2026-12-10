# Scanning: requirements

What the camera scan and the gallery scan must do now.

## Camera scan
1. The scan screen (`ScanActivity`, the launcher, portrait) shows the camera preview full screen, a square viewfinder, a toolbar and a footer with: create QR, gallery, flash, switch camera.
2. The camera permission is asked on first open. If denied, a message is shown and the screen closes. Nothing is scanned without it.
3. Only a code inside the viewfinder frame counts.
4. The first code read is the result: the camera stops and the result screen opens (one code per scan).
5. Decoding runs about 20 times per second at most and never blocks the UI.
6. Supported formats: QR, Aztec, Data Matrix, PDF 417, MaxiCode, Code 39/93/128, Codabar, ITF, EAN-8/13, UPC-A/E, RSS-14/Expanded.
7. Pinch zooms; tap focuses; flash toggles (disabled when the camera has none); the camera can be switched between back and front.
8. The screen stays on while the scanner is open. Coming back from the result screen scans again.

## Gallery scan
1. The user picks a picture; the first code found in it is the result (the whole picture is searched, no viewfinder filter).
2. If the picture has no code, or cannot be loaded, an error message is shown and camera scanning resumes. Cancelling the picker resumes scanning.

## Quality
- Scanned content is never sent anywhere or logged.
- The result screen shows a preview crop of the code when one could be made.
