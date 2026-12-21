# KRAS PDF

**KRAS PDF** is a fast, lightweight native Android PDF reader and document studio built with Kotlin, Jetpack Compose, Room, Android `PdfRenderer` / `PdfDocument`, and Apache PDFBox-Android (Apache 2.0).

## Features

- **Fast, Lightweight Reader**
  - Pooled native `PdfRenderer` session with dynamic LRU bitmap caching, adjacent-page prefetching, and memory-trim hooks (`onTrimMemory`).
  - Smooth non-blocking pinch-to-zoom, bounded panning, double-tap zoom, and discrete zoom render tiers with zero white flicker.
  - Eye-comfort reading modes: **Normal**, **Sepia**, and **Night Mode** (GPU color matrix inversion).
  - Continuous vertical scroll & Single-Page horizontal pager with synced page position.
  - Quick Page Navigator with direct Go-to-Page (Arabic & English numerals), visual page thumbnail grid, and in-reader bookmarks.
  - Fast cached in-document text search, page text extraction, reading progress persistence, and Keep Screen On support.
- **On-Device PDF Toolkit (100% Local, Zero Cloud Uploads)**
  - **Create Text / Blank PDF** with full Arabic RTL & English Unicode support via Android native `PdfDocument` + HarfBuzz shaping.
  - **Images to PDF** with automatic EXIF camera orientation correction and PNG alpha flattening.
  - **PDF to Images** (export selected pages as crisp JPEG images and share).
  - **Compress PDF** with Light / Balanced / Maximum image optimization presets.
  - **Protect PDF** (128-bit password encryption) & **Unlock / Remove Password**.
  - **Watermark & Page Numbers** (supports Arabic & English watermarks with custom opacity + automatic `1 / N` numbering).
  - **Merge**, **Split / Extract Pages**, **Reorder / Reverse Pages**, **Rotate Pages**, **Delete Pages**, and **Extract Text**.
- **Document Workspace**
  - Bilingual English & Arabic RTL interface with full layout mirroring.
  - Import via SAF, open via `ACTION_VIEW`, or share directly into KRAS PDF via `ACTION_SEND`.
  - Save copies directly to device storage (`CreateDocument` SAF), share, print, organize with folders, favorites, and multi-select batch actions.

## Build & Test

Requirements:
- JDK 17+
- Android SDK 37
- Gradle 9.3.1

Run unit tests and build the debug APK:

```bash
./gradlew testDebugUnitTest assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`
