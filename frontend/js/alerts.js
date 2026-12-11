/**
 * Alerts page controller: Expired, Expiring <= 7 days, Expiring <= 30 days, Low Stock.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  try {
    const [expiryData, lowStockData] = await Promise.all([
      MediVaultApi.request('/api/alerts/expiry'),
      MediVaultApi.request('/api/alerts/low-stock')
    ]);

    const expired = expiryData.expired || [];
    const expiring7 = expiryData.expiring7Days || [];
    const expiring30 = expiryData.expiring30Days || [];
    const safe = expiryData.safe || [];
    const lowStock = lowStockData.lowStock || [];

    document.getElementById('countExpired').textContent = expired.length;
    document.getElementById('count7Days').textContent = expiring7.length;
    document.getElementById('count30Days').textContent = expiring30.length;
    document.getElementById('countSafe').textContent = safe.length;
    document.getElementById('countLowStock').textContent = lowStock.length;

    renderAlertList('expiredList', expired, 'No expired medicines in your vault.');
    renderAlertList('expiring7List', expiring7, 'No medicines expiring within 7 days.');
    renderAlertList('expiring30List', expiring30, 'No medicines expiring within 8 to 30 days.');
    renderAlertList('safeList', safe, 'No safe (> 30 days) medicines recorded yet.');
    renderLowStockList('lowStockAlertsList', lowStock);
  } catch (err) {
    MediVaultApi.showToast(err.message, 'error');
  }

  function renderAlertList(elementId, items, emptyMsg) {
    const el = document.getElementById(elementId);
    if (items.length === 0) {
      el.innerHTML = `<div class="empty-state"><p>${emptyMsg}</p></div>`;
      return;
    }
    el.innerHTML = items.map((m) => `
      <div class="preview-row" style="margin-bottom: 8px;">
        <div>
          <strong>${MediVaultApi.escapeHtml(m.name)}</strong>
          <div class="text-muted" style="font-size: 0.78rem;">
            ${MediVaultApi.escapeHtml(m.familyMemberName)} &bull; Qty: ${m.quantity} &bull; Exp: ${MediVaultApi.escapeHtml(m.expiryDate)}
          </div>
        </div>
        <div style="display: flex; align-items: center; gap: 8px;">
          ${MediVaultApi.renderExpiryBadge(m.expiryStatus, m.daysUntilExpiry)}
          <a href="add-medicine.html?id=${encodeURIComponent(m.id)}" class="btn btn-outline btn-sm">Edit</a>
        </div>
      </div>
    `).join('');
  }

  function renderLowStockList(elementId, items) {
    const el = document.getElementById(elementId);
    if (items.length === 0) {
      el.innerHTML = '<div class="empty-state"><p>No low-stock medicines detected.</p></div>';
      return;
    }
    el.innerHTML = items.map((m) => `
      <div class="preview-row" style="margin-bottom: 8px;">
        <div>
          <strong>${MediVaultApi.escapeHtml(m.name)}</strong>
          <div class="text-muted" style="font-size: 0.78rem;">
            ${MediVaultApi.escapeHtml(m.familyMemberName)} &bull; Available: ${m.quantity} / Min: ${m.minThreshold}
          </div>
        </div>
        <div style="display: flex; align-items: center; gap: 8px;">
          <span class="badge badge-low-stock">Low Stock</span>
          <a href="medicines.html" class="btn btn-outline btn-sm">Refill</a>
        </div>
      </div>
    `).join('');
  }
})();
