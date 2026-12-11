/**
 * Dashboard Overview controller: loads real KPIs, alerts, recent medicines, and recent activity.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const alertBox = document.getElementById('dashboardAlert');

  try {
    const [data, actRes] = await Promise.all([
      MediVaultApi.request('/api/dashboard'),
      MediVaultApi.request('/api/activities')
    ]);
    const summary = data.summary || {};

    document.getElementById('kpiTotal').textContent = summary.totalMedicines ?? 0;
    document.getElementById('kpiExpiring30').textContent = summary.expiringWithin30Days ?? 0;
    document.getElementById('kpiExpired').textContent = summary.expiredMedicines ?? 0;
    document.getElementById('kpiLowStock').textContent = summary.lowStockMedicines ?? 0;

    renderUpcomingList(data.upcomingExpiry || []);
    renderLowStockList(data.lowStockAlerts || []);
    renderRecentList(data.recentlyAdded || []);
    renderRecentActivity((actRes.activities || []).slice(0, 5));
  } catch (err) {
    alertBox.textContent = err.message;
    alertBox.classList.remove('hidden');
  }

  function renderUpcomingList(items) {
    const container = document.getElementById('upcomingExpiryList');
    if (items.length === 0) {
      container.innerHTML = '<div class="empty-state"><p>No expired or expiring medicines within 30 days.</p></div>';
      return;
    }
    container.innerHTML = items.map((m) => `
      <div class="preview-row" style="margin-bottom: 8px;">
        <div>
          <strong>${MediVaultApi.escapeHtml(m.name)}</strong>
          <div class="text-muted" style="font-size: 0.78rem;">
            ${MediVaultApi.escapeHtml(m.familyMemberName)} &bull; Exp: ${MediVaultApi.escapeHtml(m.expiryDate)}
          </div>
        </div>
        ${MediVaultApi.renderExpiryBadge(m.expiryStatus, m.daysUntilExpiry)}
      </div>
    `).join('');
  }

  function renderLowStockList(items) {
    const container = document.getElementById('lowStockList');
    if (items.length === 0) {
      container.innerHTML = '<div class="empty-state"><p>All medicines are above their minimum stock thresholds.</p></div>';
      return;
    }
    container.innerHTML = items.map((m) => `
      <div class="preview-row" style="margin-bottom: 8px;">
        <div>
          <strong>${MediVaultApi.escapeHtml(m.name)}</strong>
          <div class="text-muted" style="font-size: 0.78rem;">
            ${MediVaultApi.escapeHtml(m.familyMemberName)} &bull; Min: ${m.minThreshold}
          </div>
        </div>
        <span class="badge badge-low-stock">Qty: ${m.quantity}</span>
      </div>
    `).join('');
  }

  function renderRecentList(items) {
    const container = document.getElementById('recentMedicinesList');
    if (items.length === 0) {
      container.innerHTML = '<div class="empty-state"><p>No medicines added yet.</p></div>';
      return;
    }
    container.innerHTML = items.map((m) => `
      <div class="preview-row" style="margin-bottom: 8px;">
        <div>
          <strong>${MediVaultApi.escapeHtml(m.name)}</strong>
          <div class="text-muted" style="font-size: 0.78rem;">
            ${MediVaultApi.escapeHtml(m.category)} &bull; ${MediVaultApi.escapeHtml(m.familyMemberName)}
          </div>
        </div>
        <div style="display: flex; align-items: center; gap: 8px;">
          <span class="badge badge-neutral">Qty: ${m.quantity}</span>
          ${MediVaultApi.renderExpiryBadge(m.expiryStatus, m.daysUntilExpiry)}
        </div>
      </div>
    `).join('');
  }

  function renderRecentActivity(items) {
    const container = document.getElementById('recentActivityList');
    if (items.length === 0) {
      container.innerHTML = '<div class="empty-state"><p>No recent activity recorded.</p></div>';
      return;
    }
    container.innerHTML = items.map((a) => `
      <div class="preview-row" style="margin-bottom: 8px;">
        <div>
          <strong>${MediVaultApi.escapeHtml(a.description)}</strong>
          <div class="text-muted" style="font-size: 0.76rem;">
            ${MediVaultApi.escapeHtml(new Date(a.timestamp).toLocaleString())}
          </div>
        </div>
        <span class="badge badge-neutral">${MediVaultApi.escapeHtml(a.activityType.replace('_', ' '))}</span>
      </div>
    `).join('');
  }
})();
