# ArtVault Android (TWA)

## Current build
GitHub Actions builds a debug APK and a release Android App Bundle (AAB) from this project. The debug APK is for testing only. The current release AAB is not yet signed with a private upload key and is not ready for Google Play upload.

- Android application ID: `com.artvault.app`
- Website entry: `https://artvault.sripathiasish.workers.dev/android.html?source=android`
- Build workflow: `.github/workflows/build-android.yml`

## Domain verification
Publish the repository's `.well-known/assetlinks.json` at this exact website path:

`https://artvault.sripathiasish.workers.dev/.well-known/assetlinks.json`

The current fingerprint in that file is the GitHub Actions debug certificate. It only verifies debug builds signed with that certificate. Before production release, add the production certificate fingerprint (normally the Google Play App Signing certificate fingerprint shown in Play Console) to the same JSON array. Do not replace the debug entry until debug testing is no longer needed.

## Build artifact
Open GitHub Actions → latest successful “Build ArtVault Android app” run → ArtVault-Android-builds artifact. It contains:
- `app-debug.apk` — installable test build
- `app-release.aab` — unsigned release bundle output; not yet Play-ready
- `debug-signing-certificate.txt` — debug signing certificate details

## Remaining release requirements
1. Publish `.well-known/assetlinks.json` on the live Cloudflare-hosted website and verify it returns HTTP 200 with the exact JSON.
2. Restore the ArtVault backend/database hosting and verify login, registration, uploads, comments, and membership status. The Android wrapper uses the existing website/backend; it does not migrate the database.
3. Create and securely store a production upload keystore. Keep its private key and passwords out of Git.
4. Create a Play Console account, configure Play App Signing, and add the Play signing SHA-256 fingerprint to Digital Asset Links.
5. Review Google Play billing requirements for the ₹20 membership before enabling any purchase flow in the Android app.
6. Test the signed release build on real Android devices and complete Play Console policy, privacy, data safety, and store listing requirements.
