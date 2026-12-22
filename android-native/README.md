# ArtVault Native Android

This is the native Kotlin + Jetpack Compose Android client for ArtVault.

- Application ID: `com.artvault.app`
- Website/backend: existing ArtVault deployment and Spring Boot API
- Build: `gradle assembleDebug` from this directory
- Workflow: `.github/workflows/build-native-android.yml`

## Current implementation

- Existing ArtVault username/email + password login using the backend session API
- Explore Art and My Gallery
- Artwork upload using Android's system photo picker
- Artwork detail and comments
- Admin-only user overview
- Manga Studio sketch canvas prototype
- Cached artwork list for essential offline viewing

The app does not embed Google Play Billing or an external payment checkout. The existing ₹20 membership process remains separate from this Android client pending a distribution-policy decision.

## Backend compatibility notes

The existing API currently supports sessions, drawings, comments, user administration and payment requests. It does not yet expose a likes API or a manga-project storage API. The heart icon is therefore a visual placeholder, not a working like counter. Manga sketches currently remain local to the open app session and are not synced to MySQL.

The server currently creates browser-style `JSESSIONID` sessions. The native client keeps the session cookie for the current process; persistent encrypted session storage and explicit session-renewal handling remain release-hardening tasks.

## Release

The CI workflow creates a debug APK for device testing. A production release still needs a securely managed signing key, privacy/data-safety review, and real-device testing.
