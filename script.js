[object Object]

// Register the service worker so ArtVault can be installed as a PWA and used by TWA.
if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("/sw.js", { scope: "/" })
      .catch((error) => console.error("ArtVault service worker registration failed:", error));
  });
}
