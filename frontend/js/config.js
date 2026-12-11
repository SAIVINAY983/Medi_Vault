/**
 * Centralized API Configuration for MediVault Frontend.
 *
 * Development: http://localhost:8080
 * Production:  Replace the Render URL placeholder after deploying the Java backend to Render.
 */
window.MEDIVAULT_CONFIG = {
  API_BASE_URL:
    window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1'
      ? 'http://localhost:8080'
      : 'https://YOUR-RENDER-BACKEND.onrender.com'
};
