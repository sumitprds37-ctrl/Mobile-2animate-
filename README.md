# Future Animate Studio 2.0 — Android source

## Included in this starter build
- Finger and stylus drawing input (Android MotionEvent)
- Brush size and basic color presets
- Pencil / brush / eraser modes
- Undo and clear current frame
- Multiple layers and frame selection
- Add, duplicate and delete frames
- Onion-skin preview of previous frame
- FPS selection
- Basic in-between path interpolation for matching strokes (experimental tween foundation)
- Symbol capture and symbol library reuse
- Save/open editable JSON project
- Import custom brush image selection (texture stamping is not implemented yet)

## Important feature status
This is a functional starter/editor foundation, not feature parity with Adobe Animate.
Classic Tween and Motion Tween currently use a simple path-coordinate interpolation prototype.
Shape Tween also uses matching-point interpolation and requires compatible stroke structures.
The custom brush picker currently selects an image but does not yet apply texture stamping.
MovieClip/Button symbol timelines, playback/export, audio, camera, pressure curves, and a full
vector symbol editor remain future modules.

## Build on Windows
1. Install Android Studio and Android SDK 35.
2. Extract this ZIP.
3. Android Studio > Open > choose this folder.
4. Wait for Gradle Sync.
5. Build > Build Bundle(s) / APK(s) > Build APK(s).
6. APK output: app/build/outputs/apk/debug/app-debug.apk

The project is Kotlin-based and targets Android 6.0+ (minSdk 23).
