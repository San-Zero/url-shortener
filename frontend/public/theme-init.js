// Runs before the page is drawn, so a dark theme never flashes white first. A file rather than an
// inline script: a Content-Security-Policy with script-src 'self' allows it as it is.
// Keep in step with src/features/shared/theme.ts (same storage key, same values).
(function () {
  var stored = null;
  try {
    stored = localStorage.getItem("theme");
  } catch {
    // Storage can be blocked (privacy settings): follow the system then.
  }
  var dark =
    stored === "dark" ||
    (stored !== "light" && window.matchMedia("(prefers-color-scheme: dark)").matches);
  document.documentElement.classList.toggle("dark", dark);
})();
