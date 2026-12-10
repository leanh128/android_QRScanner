# 0001: Gated, multi-frame scan pipeline

Status: implemented, not yet tuned on devices (see `docs/plans/roadmap.md`).

## Context
The released scanner (v3.1) decoded every frame it could and showed the first code it found. That gave half-read and phantom results (especially from ZXing on texture), could not read several codes in view,
and wasted CPU on blurry or moving frames.

## Decision
1. **Stability gate:** nothing is decoded until the accelerometer shows the phone is still (`MotionStabilityDetector`, hysteresis: still <= 0.3, moving > 0.8 m/s² smoothed, 80 ms).
2. **Blur gate:** a frame is used only if the Laplacian variance of the scan area is >= `MIN_SHARPNESS` (`CameraFrame.sharpness`, cheap sampled grid), checked before the expensive NV21 copy.
3. **Collect window:** once a frame holds a valid code, the next frames are stored for 100 ms and then all decoded in parallel, so every code in view is found. `ScanCollector` keeps one entry per text (best preview), max 20.
4. **Cleaning:** `ScanCleaner` drops invalid reads (garbled text, scheme-only, unusable `WIFI:`, 1D barcodes failing length/charset/check digit) and duplicates.
5. **Sessions:** `startOver` bumps a `session` counter and cancels jobs; any async result from an older session is dropped. A decode that is nearly done is skipped, not cancelled, when the next frame arrives.
6. **ML Kit only on live frames** (ZXing stays for gallery pictures): ZXing invents short barcodes from background texture and is slow. A code counts when its box centre is in the viewfinder frame.
7. **One lock** (`ScanViewModel.lock`) guards all scan state; frames, sensor samples, pause/resume and coroutines all meet there.

## Consequences
- (+) Fewer wrong results; several codes per scan; low CPU while the phone moves.
- (-) A user who holds the phone in a moving vehicle or a shaky hand waits longer: thresholds matter and are not tuned on devices (`MIN_SHARPNESS`, motion numbers).
- A sensor that delivers no samples for 1 s is treated like no sensor (`MotionStabilityDetector.isSilent`), so decoding is never blocked for ever.
- (-) `ScanViewModel` is large and hard to unit test without a seam for the decoder and the clock (backlog B8).
- Decoding stays in `:barcodescanner` (`BarcodeDecoder`), so the library has no knowledge of the app screens.
