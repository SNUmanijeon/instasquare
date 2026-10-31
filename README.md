# InstaSquare

A simple native Android app that creates Instagram-style square copies of selected photos.

## Features

- Select one or more images from the Android document picker.
- Apply one of three square output modes:
  - **Black**: original image centered on a black 1:1 background.
  - **White**: original image centered on a white 1:1 background.
  - **Blur**: original image centered over a magnified, cropped, blurred copy of itself.
- Save processed JPEG copies to `Pictures/InstaSquare`.

The app preserves the whole selected image in the foreground. Large source images are decoded with a maximum side of 4096 pixels to keep memory usage reasonable on mobile devices.

## Build

Open this folder in Android Studio, let it sync the Gradle project, then run the `app` configuration on an Android 10+ device or emulator.

The shell environment used to create this project did not have an Android SDK installed, so APK build verification needs to happen in Android Studio or another machine with the Android SDK.

## PC Version

Open `instasquare.html` in a modern browser to use the same converter on a computer. It runs locally in the browser, supports multiple selected images, can scale the centered photo, can adjust blur strength, can add an optional PNG signature with adjustable size, X/Y offsets, and transparency, and can download JPGs one by one or as a ZIP containing all converted images.

Signature controls:

- **Size** adjusts the signature width while preserving its aspect ratio.
- **X offset** moves the signature left (negative) or right (positive) from its default bottom-center position.
- **Y offset** moves the signature up (negative) or down (positive).
- Offsets are percentages of the square output size, and the signature stays within the output edges.
- **Transparency** runs from 0% (fully opaque) to 100% (invisible), preserving the PNG's existing transparency.
- Values update while dragging; previews and downloads update when a slider adjustment is committed, like the existing size control.

Current HTML version: `v1.1.0`.

## GitHub Pages

This repository is ready for GitHub Pages. Serve it from the repository root on the `main` branch. The root `index.html` forwards visitors to `instasquare.html`, so the site can be opened from the repository Pages URL.
