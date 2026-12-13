# Scanning: requirements

What the camera scan and the gallery scan must do now. Status of each point (done / needs device tuning) is in `docs/plans/roadmap.md`.

## Camera scan
1. The scan screen (`ScanActivity`, the launcher, portrait) shows the camera preview full screen, a square viewfinder, a toolbar and a footer with: create QR, gallery, flash, switch camera.
2. The camera permission is asked on first open. If denied, a message is shown and the screen closes. Nothing is scanned without it.
3. Only codes inside the viewfinder frame count: a code counts when the centre of its bounding box lies inside the frame.
4. Nothing is decoded until the phone is held still. Shaking or moving the phone while looking for or collecting a code cancels the attempt and waits for stillness again. Phones without an accelerometer, or whose accelerometer sends nothing for 1 s, skip this wait.
5. Blurry frames (scan area not sharp enough) are ignored.
6. When a frame holds a valid code, the app collects the frames of a short moment (about 0.1 s) so every code in view is read, then shows the result. Up to 20 codes per scan.
7. Invalid reads are dropped: blank or garbled text, a bare scheme like `http://`, a `WIFI:` code that is not a usable network, and 1D barcodes whose length, characters or check digit do not fit their format.
8. The same text is shown once even if seen many times; the clearest preview is kept. Order is the order first seen.
9. Supported formats: QR, Aztec, Data Matrix, PDF 417, MaxiCode, Code 39/93/128, Codabar, ITF, EAN-8/13, UPC-A/E, RSS-14/Expanded.
10. Pinch zooms; tap focuses; flash toggles (disabled when the camera has none); the camera can be switched between back and front.
11. The screen stays on while the scanner is open. Leaving the screen drops the attempt; coming back starts fresh.
12. When codes are read, the screen freezes on the last preview, the camera is released, and a thin yellow outline box (no fill) animates (about 0.2 s, from larger to the code's size) onto every code read, drawn at the code's position on screen (mirrored for the front camera). The result screen opens about 0.35 s later. Moving away from the screen in that moment drops the result. Pictures from the gallery have no boxes: their results open at once.
13. After a result, the camera is released while the result screen is shown, and scanning starts again when the user returns.

## Gallery scan
1. The user picks a picture; every code in it is read (no viewfinder filter), cleaned like camera codes, and shown as a result.
2. If the picture has no usable code, or cannot be loaded, an error message is shown and camera scanning resumes. Cancelling the picker resumes scanning. While a picture is being loaded and decoded the camera stays paused, even if the screen resumes meanwhile.

## Quality
- Scanning must not freeze the UI: frames are handled off the main thread, decoding runs at most 20 times per second.
- A scan attempt abandoned half way never produces a result later.
- Scanned content is never sent anywhere or written to release logs.
