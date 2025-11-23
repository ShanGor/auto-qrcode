# Auto QRCode Scanner – Requirements

## Goal
Mobile app that continuously scans QR code images shown on a laptop, decodes ordered file parts, skips duplicates, and writes recovered content to text files on the device.

## Key User Flows
- Operator opens app, selects/create an output session (target directory + base filename), then starts scanning.
- Phone camera points at the laptop screen; the app decodes each QR frame and appends new payloads in order.
- If the same frame is shown again, the app ignores it and waits for the next image.
- On completion or manual stop, the app saves the assembled text file and shows a brief summary (counts, errors, last chunk).

## Functional Requirements
- QR scan loop using rear camera preview with minimal latency.
- Deduplication: maintain last N decoded payload hashes and ignore repeats.
- Ordering: each QR payload must encode sequence metadata (`sessionId`, `partIndex`, `totalParts`); store parts accordingly.
- Persistence: write outputs to app-private storage as UTF-8 `.txt` files; allow export/share after completion.
- Error handling: surface unreadable/invalid payloads and retry without stopping the loop.
- Session resume: reopen app and continue a session if not completed (cached parts).
- Basic settings: toggle sound/vibration on success, choose output folder/name pattern.

## Non-Functional Requirements
- Responsive preview at 30fps target; scanning loop should not block UI.
- Handle low-light/glare conditions; show visual guidance box and torch toggle.
- Works offline; no network dependency during scanning.
- Min-SDK target: 24+; primary language: Kotlin; UI: Jetpack Compose + CameraX.

## Data Format (initial proposal)
```json
{
  "sessionId": "file-abc123",
  "partIndex": 5,
  "totalParts": 120,
  "payload": "…encoded text chunk…",
  "checksum": "sha256-of-payload"
}
```
- Accept both JSON payload and raw text with a prefix header: `aqr:<sessionId>:<partIndex>/<totalParts>:<checksum>:<data>`.
- Part storage: use `sessionId/parts/###.txt` per chunk; assembled file named `<sessionId>.txt`.

## Open Questions / Next Iterations
- Choose QR decoder: ML Kit vs ZXing; need to validate offline support and license.
- Maximum payload size per QR; may need compression/base64 rules.
- Whether to auto-delete chunk files after assembly.
