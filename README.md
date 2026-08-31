# Jebi Glasses

An Android MVP that recognizes registered members in a live camera feed and shows their
info next to their face in real time — a smartphone-first proof of concept built ahead of
porting the same recognition pipeline to smart glasses hardware.

## What it does

1. **Register a member** — pick a photo, enter a name/note, and the app extracts a face
   embedding on-device and syncs it to Firebase.
2. **Point the rear camera at people** — no shutter, no "take a photo" step. The camera
   stream is analyzed continuously.
3. **Registered members get an info overlay** anchored to their face, tracking them as they
   move. Unrecognized faces get **no reaction at all**.

## Why it's built this way

Every non-obvious decision here traces back to one constraint: **this has to survive being
ported to smart glasses later**, which are typically lower-powered, often run AOSP-derived
Android without full Play Services, and won't always have connectivity.

- **On-device recognition, not a server round-trip** — works offline, keeps latency low
  enough for a live overlay, and never needs to send a face photo anywhere just to check
  "who is this."
- **Bundled ML Kit, not the Play-Services-unbundled variant** — recognition keeps working on
  devices without a full Play Services install.
- **The recognition core takes a plain `Bitmap`, never a CameraX `ImageProxy`** — porting to
  a glasses vendor's camera SDK later means writing a new adapter, not rewriting the pipeline.
- **The overlay is purely data-driven** (position + text in, draw calls out) — a glasses
  display can get its own renderer without touching recognition logic.
- **The face embedding model is swappable in one file** — see [Face embedding model](#face-embedding-model).

## Architecture

```mermaid
flowchart LR
    Cam[Rear camera<br/>CameraX preview] --> Det[ML Kit<br/>face detection<br/>every frame]
    Det --> Track{New face or<br/>stale match?}
    Track -- yes --> Embed[Crop + align<br/>→ TFLite embedding]
    Embed --> Match[Cosine similarity vs.<br/>cached member embeddings]
    Match --> Cache[(Per-face match<br/>cache)]
    Track -- no --> Cache
    Cache --> Overlay[Overlay: name + info<br/>next to matched faces only]

    Reg[Registration screen] --> Embed2[Crop + align<br/>→ TFLite embedding] --> FS[(Firestore + Storage)]
    FS -- realtime listener --> Room[(Room cache,<br/>in-memory snapshot)]
    Room --> Match
```

Detection runs on every frame to keep bounding boxes smooth; the expensive embedding step
only runs when a tracked face is new or its last match is more than ~1.5s old. Firestore is
the source of truth for members; the app mirrors it into a local Room cache so per-frame
matching never touches disk or network.

## Tech stack

| Layer | Choice |
|---|---|
| Language / UI | Kotlin, Jetpack Compose |
| Camera | CameraX (rear preview + `ImageAnalysis`) |
| Face detection | ML Kit Face Detection (bundled) |
| Face embedding | TFLite, on-device — see below |
| Backend | Firebase Firestore + Storage, synced to a local Room cache |
| Distribution | Firebase App Distribution |

### Face embedding model

[`app/src/main/assets/mobilefacenet.tflite`](app/src/main/assets/mobilefacenet.tflite) is
converted from the pretrained checkpoint in
[sirius-ai/MobileFaceNet_TF](https://github.com/sirius-ai/MobileFaceNet_TF)
(**Apache-2.0**, chosen specifically so this repo — model weights included — can be public;
InsightFace's better-known "buffalo" models were evaluated first but their weights are
non-commercial-research-only). 112×112 input, 128-d output, ~99.4% on LFW. The original
TensorFlow frozen graph was converted to TFLite and verified to numerically match the
source graph (cosine similarity ~1.0) — see [`NOTICE.md`](NOTICE.md) for the full
attribution. Swapping in a different model is a one-file change in
[`FaceEmbeddingModel.kt`](app/src/main/java/com/jebi/glasses/recognition/FaceEmbeddingModel.kt).

## Project structure

```
app/src/main/java/com/jebi/glasses/
  camera/            CameraX pipeline → plain Bitmap frames
  recognition/        Detection → alignment → embedding → matching, CameraX-agnostic
  data/                Member model, Firestore source, Room cache, repository
  ui/
    recognition/       Live camera screen + overlay
    registration/       Add/edit a member
    management/         Member list
```

## Getting started

Three things need your own credentials/data before this builds and runs — see
**[SETUP.md](SETUP.md)** for the full walkthrough:

1. Open in Android Studio (generates the Gradle wrapper jar / SDK components)
2. Connect your own Firebase project (`google-services.json`)
3. (Face embedding model is already included — no separate download needed)

## Current MVP scope

Registration (create/read/update/delete), live recognition with a real-time overlay,
front/rear camera switching, and Firebase-backed sync are in. Explicitly out for now:
liveness/anti-spoofing, authentication, and an admin web dashboard — see the "why" for each
in [SETUP.md](SETUP.md).

## License

App code: no license file yet (all rights reserved by default). The bundled face embedding
model is Apache-2.0 — see [`NOTICE.md`](NOTICE.md) for its attribution and the changes made
to it.
