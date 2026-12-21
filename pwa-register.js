/* Register the minimal ArtVault service worker required for PWA/TWA support. */
if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("/service-worker.js", { scope: "/" })
      .catch((error) => {
        console.error("ArtVault service worker registration failed:", error);
      });
  });
}
