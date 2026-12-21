# KRAS PDF

Native Android PDF reader and document workspace built with Kotlin and Jetpack Compose.

## Implemented in the foundation
- Material 3 home, files, tools, favorites and settings screens
- Import PDFs using Android Storage Access Framework
- Render PDF pages with Android PdfRenderer
- Previous/next page navigation and page counter
- GitHub Actions debug APK build workflow

## Build
Requires JDK 17 and Android SDK 36.
`gradle assembleDebug`

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Roadmap
Reader enhancements, annotations, document operations, scanner/OCR, signatures, security and AI assistant.

The first version uses Android's platform PdfRenderer. Additional PDF engines will be evaluated for technical suitability and license compatibility before integration.
