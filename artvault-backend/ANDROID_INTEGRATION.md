# Native Android API integration

The native Android client uses the existing session-based API and the same MySQL database as the ArtVault website.

## Likes
- `GET /api/likes/{drawingId}` returns `count` and whether the current signed-in user has liked the drawing.
- `POST /api/likes/{drawingId}` toggles the current user's like and returns the updated `count` and `liked` state.
- Likes are unique per user and drawing in `artvault_drawing_likes`.

The entity is created through the existing Hibernate schema-update setting. Deploy this backend branch together with the native Android PR before enabling production likes.

## Payment boundary
No Google Play Billing integration or in-app external checkout is introduced by the native Android client. Existing website membership registration/payment remains separate and must be reviewed against the distribution channel's payment rules before Play distribution.
