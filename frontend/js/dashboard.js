/**
 * Dashboard page controller: loads real KPIs and lists from /api/dashboard.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const alertBox = document.getElementById('dashboardAlert');

  try {
    const data = await MediVaultApi.request('/api/dashboard');
    const summary = data.summary || {};

    document.getElementById('kpiTotal').textContent = summary.totalMedicines ?? 0;
    document.getElementById('kpiExpiring30').textContent = summary.expiringWithin30Days ?? 0;
    document.getElementById('kpiExpired').textContent = summary.expiredMedicines ?? 0;
    document.getElementById('kpiLowStock').textContent = summary.lowStockMedicines ?? 0;

    renderUpcomingList(data.upcomingExpiry || []);
    renderLowStockList(data.lowStockAlerts || []);
    renderRecentList(data.recentlyAdded || []);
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
      container.innerHTML = '<div class="empty-state"><h3>No medicines added yet</h3><p>Click "+ Add Medicine" to start tracking your household vault.</p></div>';
      return;
    }
    container.innerHTML = `
      <div class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>Medicine</th>
              <th>Category</th>
              <th>Family Member</th>
              <th>Quantity</th>
              <th>Expiry Date</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            ${items.map((m) => `
              <tr>
                <td><strong>${MediVaultApi.escapeHtml(m.name)}</strong></td>
                <td>${MediVaultApi.escapeHtml(m.category)}</td>
                <td>${MediVaultApi.escapeHtml(m.familyMemberName)}</td>
                <td>${m.quantity} ${m.lowStock ? '<span class="badge badge-low-stock">Low</span>' : ''}</td>
                <td>${MediVaultApi.escapeHtml(m.expiryDate)}</td>
                <td>${MediVaultApi.renderExpiryBadge(m.expiryStatus, m.daysUntilExpiry)}</td>
              </tr>
            `).join('')}
          </tbody>
        </table>
      </div>
    `;
  }
})();
