# Auto QRCode Scanner – Requirements

## Goal
Mobile app that continuously scans QR code images shown on a laptop, decodes ordered file parts, skips duplicates, and writes recovered content to text files on the device. No session naming: the app always works on the current batch.

## Key User Flows
- Operator opens app and starts scanning immediately.
- Phone camera points at the laptop screen; the app decodes each QR frame and appends new payloads in order.
- If the same frame is shown again, the app ignores it and waits for the next image.
- After a batch is done, operator can clear all stored parts/texts and start a fresh batch.

## Functional Requirements
- QR scan loop using rear camera preview with minimal latency.
- Deduplication: maintain last N decoded payload hashes and ignore repeats.
- Ordering: each QR payload provides sequence number and data string.
- Persistence: write outputs to app-private storage as UTF-8 `.txt` files; allow export/share after completion.
- Error handling: surface unreadable/invalid payloads and retry without stopping the loop.
- Ability to delete all stored text files/parts between batches.
- After a successful scan, show a success prompt and pause scanning for a configurable delay (default 1s) before accepting the next image.
- Provide an explicit Start/Stop scanning control; when stopped, ignore camera decodes.
- On each successful scan, show a popup with a green tick confirming the current image was processed.
- Provide an “Open folder” button to launch the system file browser at the storage location.
- When scanning is stopped, the camera box should appear black (not active preview).

## Non-Functional Requirements
- Responsive preview at 30fps target; scanning loop should not block UI.
- Handle low-light/glare conditions; show visual guidance box and torch toggle.
- Works offline; no network dependency during scanning.
- Min-SDK target: 24+; primary language: Kotlin; UI: Jetpack Compose + CameraX.
- Use ML Kit over ZXing, because ZXing is out of support, and ML Kit is fast and good.

## Data Format
```text
1:data-string
```
- Fixed format. `1` = part sequence number (integer, 1-based). `data-string` = chunk text.
- Part storage: use `parts/###.txt` per chunk (padded numbers).
- Provide a function to delete all text files between batches.
