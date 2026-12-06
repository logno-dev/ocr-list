# OCR List

A minimalist, native Android app that turns photos of written lists into editable checklists. Built with Kotlin and Material Components, with **OpenAI API photo recognition** and Google's **bundled ML Kit** offline scanner.

## What it does

- Take a photo using your camera app, or choose an image with Android's photo picker.
- Choose OpenAI for handwriting, or on-device recognition for offline use.
- Keep the original image in private app storage. Where a reliable line reference exists, see a cropped photo in the editor and highlight it in the zoomable original. Otherwise, open the full photo directly from the editor.
- Edit names and quantities, add or delete items, rename or delete lists, and reset checkmarks for reuse.
- Normalize explicit quantities such as `2x milk` or `milk x2` into `milk × 2`. Leave ambiguous text such as `12 eggs` and `2% milk` intact.
- Keep checked items in their original positions.
- Automatically save lists locally, with light and dark themes following the device.
- Flag uncertain OpenAI transcriptions for review. Saving a correction marks the item reviewed.
- Keep photos when recognition fails. **List options → Scan photo again** retries with the selected recognizer, creating a new list and preserving existing edits.

## Set up OpenAI

1. Open **Recognition: on-device** on the home screen.
2. Create an API key at [OpenAI Platform](https://platform.openai.com/api-keys). Enable API billing for its project and allow model listing and Responses requests.
3. Tap **Add API key**, paste your key, and tap **Save**. The app validates access by loading models before replacing any saved key.
4. In recognition settings, check the selected model. **Choose model** and **Refresh available models** use your API project's catalog. Since the API catalog has no input-modality metadata, the app offers known image-capable GPT-4o, GPT-4.1, and GPT-5 text model families, excluding specialized variants.
5. The default is `gpt-4.1-mini` when available, otherwise the first supported model.
6. Scan a photo. A resized, orientation-corrected copy is sent to OpenAI; the untouched original remains on your device. Review the result before relying on it.

Requests use the public OpenAI API at `https://api.openai.com/v1`. No OAuth, browser callback, or ChatGPT session is used.

**API usage is billed separately from ChatGPT subscriptions.** Check your OpenAI API billing and project limits before scanning. If access or quota is unavailable, the app reports the problem and retains the photo; it does not silently switch recognizers.

The API key and model settings are encrypted with an Android Keystore-backed AES-GCM key in no-backup storage. The password field is never prefilled and is excluded from saved view state and autofill. **Replace API key** validates a replacement before saving it. **Remove API key** removes it locally and selects offline recognition; revoke the key on OpenAI Platform to disable it everywhere. Switching to offline mode keeps the saved key for later.

Upgrading from the OAuth version clears old local registrations and tokens and selects offline recognition. Lists and photos are kept. Add an API key to re-enable cloud scanning; revoke any previous OCR List authorization in your ChatGPT settings if needed.

### Recognition and privacy

On-device mode needs no account or model download and does not upload photos. Its ML Kit Latin-script model works best on printed text; handwriting accuracy is limited. OpenAI mode needs internet access and sends photos under your API account's applicable terms. Neither mode guarantees a perfect transcription.

OpenAI is asked to preserve wording and flag uncertain text. Requests set `store: false`. Per-item crops are attached only when the item matches a unique normalized ML Kit line; the app never trusts model-generated coordinates or fuzzy matches. Unmatched items retain access to the full original photo. Every detected line—including headings—is editable. A scan with no recognized text still saves its photo.

Android backup and device-transfer backup are disabled. Uninstalling removes local lists, photos, and connections. Your chosen camera/photo provider is a separate app with its own settings.

### If connecting fails

Connection errors name model loading or photo recognition, the server, and a safe diagnostic category such as DNS, TLS, or timeout. They do not include API keys or raw server responses. Report that full message when troubleshooting.

Network address fallback is enabled, but photo POST bodies are marked one-shot and are not automatically replayed after they may have been sent. Certificate verification remains enabled.

Android can report a DNS error when it blocks a background app's network access. Error diagnostics include whether the app was foreground/background at request start and failure, whether Android exposes an active validated network to it, and the Data Saver restriction status. These use fixed labels, never SSIDs, IP addresses, or account information. The normal `ACCESS_NETWORK_STATE` permission provides those diagnostics; there is no new runtime permission prompt.

For rejected keys, replace the key and check its project permissions. For quota errors, check API billing and project limits; a ChatGPT subscription is not API credit. For DNS/connection problems, try Wi-Fi versus mobile data and check Private DNS, VPN, or per-app network restrictions. For TLS errors, also check the device clock.

## Build from the command line

Requires **JDK 17**, Android SDK command-line tools, and Android SDK platform 35. The Gradle wrapper is included; Android Studio is optional. Minimum device version: **Android 9 (API 28)**.

```sh
export ANDROID_HOME="$HOME/Library/Android/sdk" # macOS; use your SDK path
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
sdkmanager 'platforms;android-35' 'build-tools;35.0.0' 'platform-tools'
sdkmanager --licenses
./gradlew testDebugUnitTest lintDebug assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

Alternatively, set `sdk.dir=/absolute/path/to/Android/sdk` in an untracked `local.properties` file. First builds need internet access to download dependencies. Offline recognition works without internet after installation.

With an emulator or device connected:

```sh
./gradlew connectedDebugAndroidTest
```

Unit tests cover list parsing, API-key validation, model catalog filtering, safe address fallback, request replay prevention, image request construction, streamed success/quota/error handling, and conservative photo references. Device tests cover Android Keystore encryption/tamper detection, recognition settings, failed-cloud photo retention, checklist editing/recreation, persistence, and real ML Kit recognition of a generated image.

Device tests reset the installed test app's lists and API settings. Use an emulator or a dedicated test installation. Automated tests do not use a real API key or incur API charges; live API access, model availability, and handwritten accuracy need to be checked with your own key and photos.

## Release builds

GitHub Actions publishes exactly one installable **`OCR-List.apk`**. It tests, lints, builds a non-debuggable release, verifies the APK's signature, and uploads it on branch pushes, pull requests, manual runs, `v*` tags, and published releases. Tag builds create a GitHub release when needed and attach the APK. Rebuilding an existing release removes the old `OCR-List-debug.apk` and `OCR-List-unsigned.apk` assets after uploading the replacement.

```sh
git tag v1.0.0
git push origin v1.0.0
```

Use `vMAJOR.MINOR.PATCH` tags; the workflow derives a stable, increasing Android version code from that version. Keep minor and patch components below 1000.

### Obtainium and automatic signing

Add this repository's GitHub URL in Obtainium. New releases have just one APK asset, `OCR-List.apk`, so no debug/unsigned selection is needed. If you previously configured an APK filename filter, update it to `^OCR-List\.apk$`.

Android **cannot install a truly unsigned APK**. Builds are automatically signed using the same intentionally public development key in [`.github/ocr-list-development.keystore`](.github/ocr-list-development.keystore). No signing secrets, certificate setup, or Play Store registration is required. The public development password is `android`; it is not an account credential. Debug builds use the same identity for local testing.

Keep this file unchanged across releases so Obtainium updates can install in place. The signature is a development identity, not proof of publisher authenticity: use only your trusted repository's releases. See [development signing](.github/DEVELOPMENT-SIGNING.md).

**One-time migration:** earlier CI debug APKs used a different runner-generated key. Android may reject the first update with a signature mismatch. Preserve your existing lists/photos before uninstalling that old build, since uninstalling erases app data. After installing this version, subsequent tagged builds use the same key and update normally. There is no Android-supported way to replace an existing signature without the old key.

## Project map

- `MainActivity.kt`: list library, checklist, capture/import, and correction UI.
- `ListViewModel.kt`: scan lifecycle and state updates.
- `ListStore.kt`: explicit JSON serialization and atomic local saves.
- `ListModels.kt`: immutable list models and quantity parsing.
- `PhotoLoader.kt` / `PhotoView.kt`: orientation-aware decoding and zoomable references.
- `PhotoReferences.kt`: attaches only unique exact normalized line references.
- `chatgpt/`: encrypted API-key storage, API model catalog, safe networking, and streamed photo transcription.
- `.github/workflows/build.yml`: CLI build and release automation.

The original requirements are preserved in [`plan.md`](plan.md).
