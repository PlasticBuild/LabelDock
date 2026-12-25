# LabelDock

Design small labels and print shipping PDFs from one Android app. LabelDock connects directly to the Phomemo D30 and the PeriPage PB40 over Bluetooth. Only the **PB40** appears in Android’s print menu.

**[Download LabelDock.apk](https://github.com/PlasticBuild/LabelDock/releases/latest/download/LabelDock.apk)** · [Release notes](https://github.com/PlasticBuild/LabelDock/releases) · [Report a problem](https://github.com/PlasticBuild/LabelDock/issues)

**Printing duplicates** · Tap **Copies** beside **Print**, choose 1–99 and tap **Set**. Check the count on the Print button before printing. For a new design, try one physical label first.

Android 12+ · 203 dpi · Independent project · Hardware testing pending

<p>
  <img src="docs/home.png" width="31%" alt="Choose a printer and paper in LabelDock">
  <img src="docs/pb40.png" width="31%" alt="PB40 label editor with a 4 by 6 inch label">
  <img src="docs/pdf.png" width="31%" alt="Review a shipping PDF before sending it">
</p>

## Choose your printer

| | Phomemo D30 | PeriPage PB40 |
|---|---|---|
| Connection | Bluetooth Low Energy | Paired Classic Bluetooth |
| Design and print in LabelDock | Yes | Yes |
| Paper | Adjustable length and printable height, initially 40 × 12 mm | 4 × 6 in, 100 × 150 mm, 4 × 4 in, 3 × 2 in, 2 × 1 in |
| Shipping PDF review | — | Smart crop, manual crop, full page, auto rotation and quarter turns |
| Android print service | — | Optional |

**D30.** Turn on the printer and disconnect other printing apps. Choose **Design a D30 label** and allow Nearby devices. On first use, keep only the desired D30 powered on. Tap the connection status to reconnect or forget the printer. The D30 confirms the transfer only. Check the first physical label before printing multiple copies.

**PB40.** Pair the Classic Bluetooth device whose name starts with `PPG_PB40_` in Android settings. Skip the device ending in `-LE`. Choose the loaded paper size on the home screen. Design a label or open a PDF. Confirm the printer when sending. Direct printing works with the Android print service disabled.

## Shipping PDFs

Tap **Open shipping PDF**, or use **Share** or **Open with** from another app. Use an unlocked PDF up to 100 MB. Smart crop removes blank margins and auto rotation chooses a fit. Android 15 and newer can also use embedded PDF text to help orient the label. For a label next to instructions or a receipt, choose **Manual crop** and draw or adjust the rectangle. Review all pages before sending. Direct printing sends every page once. Untouched pages in manual mode print in full.

To print from another app’s **Print** command, open **PB40 print service** and enable **LabelDock · PB40 Print Service** in Android Printing. Select the PB40 and matching paper. Use **More options** for crop and rotation. Allow notifications to reopen waiting jobs or return to the service screen. If the standalone PB40 service is also enabled, disable one to avoid duplicate printer entries.

## Editor

Both printers use the same tools. Drag the preview to move content. Tap the paper size for stock. Swipe the tool rows for additional controls.

- Text, alignment, fonts, wrapping, curves, icons, date and time, frames, lines and shapes
- QR codes, QR with text, Code 128, EAN-13, pictures, captions and simple tables
- CSV or XLSX cell insertion, scanning from a picture, dictation and PNG export
- Saved projects shared between printers, separate formatting defaults and selectable editor themes

Opening a saved project on the other printer adapts it to the current paper. Review the fit before printing or saving changes.

## Android print queue

After the PB40 acknowledges every page and copy, the service records the Android job ID. If Android returns the same job, the service finishes the queue entry without reconnecting or printing again. It keeps the last 128 receipts locally. These contain job identifiers and timestamps only.

If a label already came out and an old error notification remains, tap **Cancel**. Use **Restart** only after checking the roll. To intentionally print another copy, submit a new job. If you use LabelDock and the standalone service on the same phone, enable just one PB40 print service in Android settings.

## Appearance

Tap the gear on the home screen or in either editor. Choose **System**, **Dark**, **Light** or **AMOLED black**. Standard dark uses charcoal surfaces. AMOLED uses pure black for the background and cards. The preview paper stays white in every mode.

Choose **Accent color** for nine presets or enter a six-digit hex value. LabelDock adjusts brightness to maintain contrast. Your selection applies across both printers, shipping PDF review and print service settings.

<p>
  <img src="docs/dark.png" width="31%" alt="Standard dark home screen">
  <img src="docs/amoled.png" width="31%" alt="AMOLED home screen with an orange accent">
  <img src="docs/pb40-black.png" width="31%" alt="AMOLED shipping label editor with white paper">
</p>

## Installation and updates

**Upgrading from 0.1.0?** Install the latest APK over the existing app once. Starting with 0.2.0, LabelDock checks the latest stable GitHub release when you open the home screen, at most once per day. The home-screen gear includes **Check for updates** and **Daily GitHub checks**.

LabelDock asks before downloading. The app verifies the release URL, file size, SHA-256 digest, package name, newer build number, version and signing certificate. Android may ask you to allow installation from this source and always handles confirmation. Save your work before updating.

## Privacy

LabelDock installs separately as `dev.plasticbuild.labeldock`. Existing standalone projects and preferences stay in their original apps. The updater contacts GitHub for release information and approved downloads. GitHub receives the request and your network address. LabelDock sends no label content or printer identifiers to GitHub. Dictation uses the phone’s speech service. Projects are stored locally. Imported PDFs use private temporary files that are removed on return from review. Old abandoned copies are pruned on later launches.

## Build and test

Use JDK 17, Android SDK 35 and Gradle 8.9. Open the project in Android Studio or run the following from the project root with the SDK configured.

```sh
gradle testDebugUnitTest assembleDebug
```

For future updates, publish a stable release tagged `vX.Y.Z` with a matching version name, a higher version code and a signed `LabelDock.apk` release asset. Keep the same signing key.

The debug APK is under `build/outputs/apk/debug/`. The optional two-page PDF integration test uses Poppler’s `pdftoppm` on the test host because Robolectric lacks Android’s native PDF decoder. The app itself uses Android PdfRenderer. Test device pairing, a single label on each printer, barcode readability, and Android system printing before relying on a production label. Release signing material is kept outside the repository.

Based on PlasticBuild’s Phomemo D30 Label Printer 0.3.0 and PB40 Print Service 0.3.2. Barcode support uses ZXing Core 3.5.3 under the [Apache 2.0 license](src/assets/ZXing-License.txt).

## License

The [PlasticBuild Source-Available License 1.0](LICENSE) permits free personal and internal business use. You may share original or modified versions for free with corresponding source, attribution and the same license. Selling either version, including in a paid bundle, requires separate written permission. Third-party materials retain their own terms.
