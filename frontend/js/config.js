/**
 * Centralized API Configuration for MediVault Frontend.
 *
 * - If served directly by the Java server on localhost/127.0.0.1 (e.g. :8080 or :8081), uses same-origin.
 * - If served by a separate static server on localhost (e.g. :5500), points to http://localhost:8080.
 * - Production (Vercel): Replace the Render URL placeholder after deploying the Java backend to Render.
 */
window.MEDIVAULT_CONFIG = {
  API_BASE_URL:
    window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1'
      ? (window.location.port === '5500' ? 'http://localhost:8080' : window.location.origin)
      : 'https://medivault-backend-shik.onrender.com'
};
