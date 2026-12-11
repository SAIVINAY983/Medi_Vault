/**
 * Shared Fetch API client, token management, and UI helpers.
 */
const MediVaultApi = (() => {
  const TOKEN_KEY = 'medivault_token';
  const USER_KEY = 'medivault_user';

  function getBaseUrl() {
    if (!window.MEDIVAULT_CONFIG || !window.MEDIVAULT_CONFIG.API_BASE_URL) {
      throw new Error('API_BASE_URL is not configured in js/config.js.');
    }
    return window.MEDIVAULT_CONFIG.API_BASE_URL;
  }

  function getToken() {
    return localStorage.getItem(TOKEN_KEY);
  }

  function setSession(token, user) {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  }

  function clearSession() {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  }

  function getStoredUser() {
    try {
      const raw = localStorage.getItem(USER_KEY);
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  }

  async function request(path, options = {}) {
    const token = getToken();
    const headers = {
      'Content-Type': 'application/json',
      ...(options.headers || {})
    };
    if (token) {
      headers['Authorization'] = `Bearer ${token}`;
    }

    const response = await fetch(`${getBaseUrl()}${path}`, {
      ...options,
      headers
    });

    if (response.status === 401 && !options.skipAuthRedirect) {
      clearSession();
      window.location.href = 'login.html';
      throw new Error('Session expired. Please log in again.');
    }

    const contentType = response.headers.get('Content-Type') || '';
    const data = contentType.includes('application/json') ? await response.json() : await response.text();

    if (!response.ok) {
      const msg = (data && data.error) ? data.error : `Request failed (${response.status})`;
      const err = new Error(msg);
      err.status = response.status;
      err.data = data;
      throw err;
    }
    return data;
  }

  function downloadTextAsCsv(filename, textContent) {
    const blob = new Blob([textContent], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  }

  async function downloadCsv(path, fallbackFilename) {
    const token = getToken();
    const response = await fetch(`${getBaseUrl()}${path}`, {
      headers: token ? { Authorization: `Bearer ${token}` } : {}
    });

    if (response.status === 401) {
      clearSession();
      window.location.href = 'login.html';
      return;
    }
    if (!response.ok) {
      throw new Error('Failed to export CSV report.');
    }

    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = fallbackFilename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
  }

  function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function showToast(message, type = 'success') {
    const container = document.getElementById('toastContainer');
    if (!container) return;
    const toast = document.createElement('div');
    toast.className = `toast toast-${type}`;
    toast.textContent = message;
    container.appendChild(toast);
    setTimeout(() => toast.remove(), 3500);
  }

  function renderExpiryBadge(status, days) {
    if (status === 'EXPIRED') {
      return `<span class="badge badge-expired">Expired (${Math.abs(days)}d ago)</span>`;
    }
    if (status === 'EXPIRING_7') {
      const label = days === 0 ? 'Expires today' : `${days}d left`;
      return `<span class="badge badge-critical">${label}</span>`;
    }
    if (status === 'EXPIRING_30') {
      return `<span class="badge badge-warning">${days}d left</span>`;
    }
    return `<span class="badge badge-safe">${days}d left</span>`;
  }

  return {
    getBaseUrl,
    getToken,
    setSession,
    clearSession,
    getStoredUser,
    request,
    downloadCsv,
    downloadTextAsCsv,
    escapeHtml,
    showToast,
    renderExpiryBadge
  };
})();
