/**
 * Protected app shell: verifies authentication, renders sidebar, topbar, global search,
 * live alert notification badge, and profile dropdown menu.
 */
const MediVaultLayout = (() => {
  const NAV_ITEMS = [
    { href: 'dashboard.html', label: 'Overview', icon: '<rect x="3" y="3" width="7" height="7"/><rect x="14" y="3" width="7" height="7"/><rect x="14" y="14" width="7" height="7"/><rect x="3" y="14" width="7" height="7"/>' },
    { href: 'medicines.html', label: 'Medicine Vault', icon: '<path d="M19 14c1.49-1.46 3-3.21 3-5.5A5.5 5.5 0 0 0 16.5 3c-1.76 0-3 .5-4.5 2-1.5-1.5-2.74-2-4.5-2A5.5 5.5 0 0 0 2 8.5c0 2.3 1.5 4.05 3 5.5l7 7Z"/>' },
    { href: 'add-medicine.html', label: 'Add Medicine', icon: '<circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="16"/><line x1="8" y1="12" x2="16" y2="12"/>' },
    { href: 'alerts.html', label: 'Expiry Alerts', icon: '<path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/>' },
    { href: 'purchases.html', label: 'Refill Tracker', icon: '<path d="M6 2L3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4z"/><line x1="3" y1="6" x2="21" y2="6"/><path d="M16 10a4 4 0 0 1-8 0"/>' },
    { href: 'family.html', label: 'Family Members', icon: '<path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 0 0-3-3.87"/><path d="M16 3.13a4 4 0 0 1 0 7.75"/>' },
    { href: 'activity.html', label: 'Activity History', icon: '<polyline points="12 8 12 12 14 14"/><path d="M3.05 11a9 9 0 1 1 .5 4m-.5 5v-5h5"/>' },
    { href: 'analytics.html', label: 'Analytics', icon: '<line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/>' },
    { href: 'reports.html', label: 'Reports', icon: '<path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/>' },
    { href: 'archived.html', label: 'Archive', icon: '<polyline points="21 8 21 21 3 21 3 8"/><rect x="1" y="3" width="22" height="5"/><line x1="10" y1="12" x2="14" y2="12"/>' },
    { href: 'settings.html', label: 'Settings', icon: '<circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 0 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 0 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 0 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 0 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/>' }
  ];

  const PAGE_TITLES = {
    'dashboard.html': 'Overview',
    'medicines.html': 'Medicine Vault',
    'add-medicine.html': 'Add Medicine',
    'alerts.html': 'Expiry Alerts',
    'alert-settings.html': 'Alert Settings',
    'purchases.html': 'Refill Tracker',
    'family.html': 'Family Members',
    'activity.html': 'Activity History',
    'analytics.html': 'Analytics',
    'reports.html': 'Reports',
    'archived.html': 'Archive',
    'settings.html': 'Settings'
  };

  async function init() {
    if (!MediVaultApi.getToken()) {
      window.location.href = 'login.html';
      return null;
    }

    const currentPage = window.location.pathname.split('/').pop() || 'dashboard.html';
    let user = MediVaultApi.getStoredUser();
    try {
      const me = await MediVaultApi.request('/api/auth/me');
      user = me.user;
      localStorage.setItem('medivault_user', JSON.stringify(user));
    } catch {
      return null;
    }

    renderSidebar(currentPage, user);
    renderTopbar(PAGE_TITLES[currentPage] || 'MediVault', user);
    loadNotificationBadge();
    return user;
  }

  function getInitials(name) {
    return (name || 'U')
      .split(' ')
      .filter(Boolean)
      .map((p) => p[0])
      .join('')
      .slice(0, 2)
      .toUpperCase();
  }

  function renderSidebar(currentPage, user) {
    const sidebar = document.getElementById('sidebar');
    if (!sidebar) return;

    const effectivePage = currentPage === 'alert-settings.html' ? 'settings.html' : currentPage;
    const linksHtml = NAV_ITEMS.map((item) => {
      const active = effectivePage === item.href ? 'active' : '';
      return `
        <a href="${item.href}" class="sidebar-link ${active}">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${item.icon}</svg>
          <span>${item.label}</span>
        </a>
      `;
    }).join('');

    const initials = getInitials(user && user.fullName);
    sidebar.innerHTML = `
      <a href="dashboard.html" class="sidebar-brand">
        <img src="assets/logo.svg" alt="MediVault" width="30" height="30" />
        <span>MediVault</span>
      </a>
      <nav class="sidebar-nav">${linksHtml}</nav>
      <div class="sidebar-footer">
        <div class="sidebar-user">
          <span class="user-avatar">${MediVaultApi.escapeHtml(initials)}</span>
          <div class="sidebar-user-meta">
            <div class="sidebar-user-name">${MediVaultApi.escapeHtml(user ? user.fullName : 'Account')}</div>
            <div class="sidebar-user-role">${MediVaultApi.escapeHtml(user ? (user.householdName || user.email) : '')}</div>
          </div>
        </div>
        <button id="sidebarLogoutBtn" class="sidebar-link" style="width: 100%; border: none; background: transparent; cursor: pointer; text-align: left;">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4"/><polyline points="16 17 21 12 16 7"/><line x1="21" y1="12" x2="9" y2="12"/></svg>
          <span>Logout</span>
        </button>
      </div>
    `;

    let backdrop = document.getElementById('sidebarBackdrop');
    if (!backdrop) {
      backdrop = document.createElement('div');
      backdrop.id = 'sidebarBackdrop';
      backdrop.className = 'sidebar-backdrop hidden';
      document.body.appendChild(backdrop);
      backdrop.addEventListener('click', () => {
        sidebar.classList.remove('open');
        backdrop.classList.add('hidden');
      });
    }

    document.getElementById('sidebarLogoutBtn').addEventListener('click', logout);
  }

  function renderTopbar(title, user) {
    const topbar = document.getElementById('topbar');
    if (!topbar) return;
    const initials = getInitials(user && user.fullName);

    topbar.innerHTML = `
      <div class="topbar-left">
        <button class="mobile-menu-btn" id="mobileMenuBtn" aria-label="Toggle Menu">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><line x1="3" y1="12" x2="21" y2="12"/><line x1="3" y1="6" x2="21" y2="6"/><line x1="3" y1="18" x2="21" y2="18"/></svg>
        </button>
        <div>
          <div class="breadcrumb">MediVault / ${MediVaultApi.escapeHtml(title)}</div>
          <h1 class="page-title">${MediVaultApi.escapeHtml(title)}</h1>
        </div>
      </div>
      <div class="topbar-right">
        <div class="global-search-wrap">
          <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
          <input type="text" id="globalMedicineSearch" class="global-search-input" placeholder="Search medicines..." aria-label="Global medicine search" />
        </div>
        <a href="alerts.html" class="icon-btn" data-tooltip="Expiry & Stock Alerts" aria-label="Alerts">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
          <span class="notif-dot hidden" id="topbarNotifCount">0</span>
        </a>
        <div class="profile-menu-wrap">
          <button type="button" class="user-chip" id="profileMenuBtn" aria-expanded="false">
            <span class="user-avatar">${MediVaultApi.escapeHtml(initials)}</span>
            <span>${MediVaultApi.escapeHtml(user ? user.fullName : 'Account')}</span>
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polyline points="6 9 12 15 18 9"/></svg>
          </button>
          <div class="dropdown-menu hidden" id="profileDropdown">
            <a href="settings.html" class="dropdown-item">Account &amp; Backup</a>
            <a href="alert-settings.html" class="dropdown-item">Alert Preferences</a>
            <button type="button" class="dropdown-item danger" id="dropdownLogoutBtn">Logout</button>
          </div>
        </div>
      </div>
    `;

    document.getElementById('mobileMenuBtn').addEventListener('click', () => {
      const sb = document.getElementById('sidebar');
      const bd = document.getElementById('sidebarBackdrop');
      sb.classList.toggle('open');
      if (bd) bd.classList.toggle('hidden', !sb.classList.contains('open'));
    });

    const globalSearch = document.getElementById('globalMedicineSearch');
    globalSearch.addEventListener('keydown', (e) => {
      if (e.key === 'Enter' && globalSearch.value.trim()) {
        window.location.href = `medicines.html?search=${encodeURIComponent(globalSearch.value.trim())}`;
      }
    });

    const menuBtn = document.getElementById('profileMenuBtn');
    const dropdown = document.getElementById('profileDropdown');
    menuBtn.addEventListener('click', (e) => {
      e.stopPropagation();
      dropdown.classList.toggle('hidden');
      menuBtn.setAttribute('aria-expanded', String(!dropdown.classList.contains('hidden')));
    });
    document.addEventListener('click', () => dropdown.classList.add('hidden'));
    document.getElementById('dropdownLogoutBtn').addEventListener('click', logout);
  }

  async function loadNotificationBadge() {
    const dot = document.getElementById('topbarNotifCount');
    if (!dot) return;
    try {
      const data = await MediVaultApi.request('/api/dashboard');
      const s = data.summary || {};
      const total = (s.expiredMedicines || 0) + (s.expiringWithin30Days || 0) + (s.lowStockMedicines || 0);
      if (total > 0) {
        dot.textContent = total > 99 ? '99+' : String(total);
        dot.classList.remove('hidden');
      }
    } catch {
      // ignore
    }
  }

  async function logout() {
    try {
      await MediVaultApi.request('/api/auth/logout', { method: 'POST', skipAuthRedirect: true });
    } catch {
      // ignore network error on logout
    }
    MediVaultApi.clearSession();
    window.location.href = 'login.html';
  }

  return { init, logout, getInitials };
})();
