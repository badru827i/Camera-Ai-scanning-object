# AI Object Scanner — Mobile Sci-Fi Vision System

Android-first object scanner with three focused systems:

1. **AI Radar / Locate** — live radar-style projection of detected objects in the camera frame. Markers show relative image position only; no GPS coordinates or real-world distance are claimed.
2. **AI Intelligence Panel** — selected object label, category, detector confidence and a lightweight offline question/answer helper.
3. **Object Analysis** — image-space geometry summary and cautious interpretation. Material is explicitly marked unverified rather than fabricated.

## Technology
- Kotlin, Android SDK 35, min SDK 26
- CameraX live preview and frame analysis
- Google ML Kit on-device Object Detection (stream mode, multiple objects, classification)
- No server or account required for core detection

## Build
Open in Android Studio or run:
```bash
gradle assembleDebug
gradle testDebugUnitTest
```

GitHub Actions builds and uploads a debug APK.

## Current limitations
- Radar is a 2D relative-position visualization derived from camera detections, not a physical radar or GPS locator.
- The standard ML Kit detector returns generic object classes; it is not a custom-trained inventory recognizer.
- The intelligence Q&A is a lightweight offline helper, not a generative language model.
- Shape/frame-size observations are image-space estimates. Material and physical dimensions are not verified.
- Camera preview and on-device object detection are implemented; pixel-level color/texture analysis and custom model support remain follow-up work.
