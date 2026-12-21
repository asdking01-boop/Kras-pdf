# KRAS PDF

**KRAS PDF** is a native Android PDF reader and document workspace built with Kotlin, Jetpack Compose, Room, and Apache PDFBox-Android.

## Current foundation

- Material 3 interface with KRAS branding and Arabic/English resources.
- Home dashboard, document manager, favorites, tools, and settings.
- Local document indexing, folders, favorites, rename, duplicate, move, and delete flows.
- PDF rendering through Android PdfRenderer with an in-memory page cache.
- PDF inspection, metadata, password handling, text extraction and search.
- PDF creation, image-to-PDF, merge, split/extract, page rotation and page deletion.
- Bookmarks, reading preferences, dark/light theme, and share/print integration.
- GitHub Actions workflow for building and uploading a debug APK.

## Build

Requirements:
- JDK 17
- Android SDK 37
- Gradle 9.3.1

Build the debug APK:

```bash
gradle assembleDebug
```

Output:

`app/build/outputs/apk/debug/app-debug.apk`

GitHub Actions runs the same build on pushes to `main` and pull requests.

## Roadmap

- Phase 2: PDF annotation and editing tools.
- Phase 3: compression and advanced document security.
- Phase 4: camera scanner, OCR, and signature workflows.
- Phase 5: optional AI document assistant with explicit user consent before cloud processing.

## PDF engine and licensing

The project uses Android PdfRenderer for page rendering and Apache PDFBox-Android for PDF operations. PDFBox-Android is distributed under Apache License 2.0. Any additional engine must undergo a technical and license review before integration.

KRAS PDF is an independent product and does not use Adobe trademarks or proprietary assets.
