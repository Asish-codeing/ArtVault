# ArtVault Android app (Trusted Web Activity)

## Confirmed Android application ID

`com.artvault.app`

## Website

`https://artvault.sripathiasish.workers.dev/`

## Current preparation

- `manifest.json` declares ArtVault as a standalone web app.
- `service-worker.js` installs and activates a minimal service worker.
- `pwa-register.js` registers the service worker.
- The homepage links the manifest and includes mobile app metadata.

The service worker deliberately does not cache authenticated pages, API responses, gallery content, or uploads.

## Remaining setup

1. Create proper square PNG launcher icons at 192x192 and 512x512 (and a maskable icon).
2. Generate the Android TWA project with Bubblewrap using application ID `com.artvault.app`.
3. Generate and securely retain the signing key. Never commit the keystore or its passwords to this repository.
4. Obtain the SHA-256 fingerprint for the signing certificate used for the Play Store release.
5. Publish `/.well-known/assetlinks.json` on the website with the exact package ID and certificate fingerprint.
6. Verify the Cloudflare Worker serves the manifest, service worker, icons, and Digital Asset Links file from the expected paths.
7. Build and test the APK, then build the signed Android App Bundle (AAB) for Google Play.

## Important

Do not publish a placeholder Digital Asset Links file. It must contain the real signing certificate fingerprint. For Play App Signing, use the Play App Signing certificate fingerprint for the production association (and add the upload certificate only if a separate testing workflow needs it).

No backend, database, authentication, Cloudinary, or Railway configuration is changed by this preparation.
