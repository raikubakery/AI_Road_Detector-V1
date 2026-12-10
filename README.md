# AI Road Detector (Android)

Real-time road object detection on an Android phone with **YOLOv8** and **YOLO11**.
Kotlin, Jetpack Compose (Material 3), CameraX, ONNX Runtime Mobile. Everything runs on-device;
no video is uploaded.

## Screens (modelled on the reference app)
- **Dash** - dark cyan HUD, AUTO/DARK/LIGHT theme chip, DIM HUD, live camera card with boxes, tracking ID and
  estimated distance, Malay warning banner ("Amaran, kenderaan dikesan di hadapan"), GPS speed / heading / max
  speed, GPS lock, street name (best effort, needs internet), coordinates, trip distance and time.
- **Live AI** - full-screen camera, model header (YOLO11n / YOLOv8n), FPS / OBJECTS / LATENCY chips,
  per-class counters, Start / Stop, Rear-Front, Capture, Gallery, settings (model, confidence, IoU, NNAPI).
- **ANPR** - scan Malaysian plates from the live camera, search (plate, prefix or state), All / Uncertain filter,
  edit and delete, thumbnails with time and GPS. Low-confidence reads are flagged "UNCERTAIN - VERIFY".
- **Videos** - pick a recorded video, detect + track one frame every 0.5 s, see counts, CSV saved to the app folder.

## Honest limitations
- Plate reading uses on-device ML Kit OCR on the vehicle crop (no dedicated plate detector). The confidence number
  is a heuristic from repeated agreeing reads, not an OCR probability. Expect misses/misreads; always verify.
- Distance is a rough estimate from box height (assumes ~66 degree camera FOV and typical vehicle heights).
- Speed comes from GPS. Street name uses the phone's geocoder and needs internet; everything else is offline.
- Only COCO road classes unless you add a custom model (see below).
- Plates + GPS are personal data: they stay on the phone; use "Delete all" in ANPR to wipe them.
- NNAPI is optional and may be slower or less accurate on some phones. Check FPS on your own device.
- Not done yet: Room/CSV export of live detections, virtual counting lines, YOLO11 vs YOLOv8 metrics dashboard.

## Get the APK without Android Studio (easiest, works from a phone)
1. Create an empty GitHub repo and push this project (see below).
2. Open the repo -> **Actions** -> **Build APK** (it runs on every push; or press *Run workflow*).
   It exports the YOLO models to ONNX and builds the app. Takes about 10-15 minutes.
3. Open the finished run -> **Artifacts** -> download `AIRoadDetector-debug-apk`, unzip,
   open `app-debug.apk` on your phone and allow "install unknown apps".

## Push to GitHub
```bash
cd AIRoadDetector
git init -b main
git add .
git commit -m "AI Road Detector: phases 1-4"
git remote add origin https://github.com/<your-user>/AIRoadDetector.git
git push -u origin main
```

## Build locally with Android Studio
```bash
pip install ultralytics onnx onnxslim
python scripts/export_models.py n        # creates app/src/main/assets/yolov8n.onnx and yolo11n.onnx
```
Open the folder in Android Studio (Ladybug or newer, JDK 17), let Gradle sync, run on a device.
Command line: `gradle assembleDebug` (Gradle 8.9) -> `app/build/outputs/apk/debug/app-debug.apk`.

## Custom road classes (potholes, signs, ambulances ...)
Train in the Colab notebook, export with `imgsz=640, opset=12`, copy the `.onnx` into
`app/src/main/assets/` and add `<same name>.txt` listing class names, one per line, in class order.
Custom models show all their classes.

## Notes
- Models are exported at a fixed 640x640 input (the app reads the size from the model).
  For 320/416/960, export with that `imgsz`.
- Use `python scripts/export_models.py n s` to also bundle the small models.
