/* ArtVault service worker.
 * Intentionally does not cache pages or API requests, so authentication,
 * gallery data and uploads always use the live website/backend.
 */
self.addEventListener("install", () => {
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(self.clients.claim());
});
