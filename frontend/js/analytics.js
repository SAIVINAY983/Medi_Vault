/**
 * Dedicated Inventory Analytics page controller using pure CSS/JS charts from /api/analytics.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const alertBox = document.getElementById('analyticsAlert');

  try {
    const analytics = await MediVaultApi.request('/api/analytics');
    const byCategory = analytics.byCategory || [];
    const byFamily = analytics.byFamilyMember || [];
    const stock = analytics.lowStockSummary || {};
    const exp = analytics.expiryBreakdown || {};

    document.getElementById('anTotalActive').textContent = analytics.totalActiveMedicines ?? 0;
    document.getElementById('anCategoriesCount').textContent = byCategory.length;
    document.getElementById('anHealthyStock').textContent = stock.healthyCount ?? 0;
    document.getElementById('anLowStock').textContent = stock.lowStockCount ?? 0;

    renderBarList('analyticsCategoryChart', byCategory, 'category', false);
    renderBarList('analyticsFamilyChart', byFamily, 'familyMemberName', true);
    renderTrends(analytics.monthlyAdditions || [], analytics.monthlyRefills || []);
    renderHealthBreakdown(exp);
  } catch (err) {
    alertBox.textContent = err.message;
    alertBox.classList.remove('hidden');
  }

  function renderBarList(elId, items, labelKey, navy) {
    const el = document.getElementById(elId);
    if (!items.length) {
      el.innerHTML = '<div class="empty-state"><p>No active inventory data yet.</p></div>';
      return;
    }
    const maxCount = Math.max(...items.map((i) => i.count), 1);
    el.innerHTML = items.map((i) => {
      const pct = Math.round((i.count / maxCount) * 100);
      return `
        <div class="chart-row">
          <div class="chart-row-header">
            <span><strong>${MediVaultApi.escapeHtml(i[labelKey])}</strong></span>
            <span class="text-muted">${i.count} item(s) &bull; ${i.totalQuantity} units</span>
          </div>
          <div class="chart-bar-track">
            <div class="chart-bar-fill ${navy ? 'navy' : ''}" style="width: ${pct}%;"></div>
          </div>
        </div>
      `;
    }).join('');
  }

  function renderTrends(additions, refills) {
    const el = document.getElementById('analyticsTrendsChart');
    if (!additions.length) {
      el.innerHTML = '<div class="empty-state"><p>No monthly data available.</p></div>';
      return;
    }
    const maxVal = Math.max(
      ...additions.map((a) => a.count),
      ...refills.map((r) => r.count),
      1
    );
    el.innerHTML = additions.map((a, idx) => {
      const r = refills[idx] || { count: 0 };
      const hAdd = Math.max(Math.round((a.count / maxVal) * 90), a.count > 0 ? 8 : 4);
      const hRef = Math.max(Math.round((r.count / maxVal) * 90), r.count > 0 ? 8 : 4);
      return `
        <div class="trend-col" data-tooltip="${a.month}: ${a.count} added, ${r.count} refilled">
          <div class="trend-bars-pair">
            <div class="trend-bar" style="height: ${hAdd}px;"></div>
            <div class="trend-bar refill" style="height: ${hRef}px;"></div>
          </div>
          <div class="trend-label">${MediVaultApi.escapeHtml(a.month.slice(5))}</div>
        </div>
      `;
    }).join('');
  }

  function renderHealthBreakdown(exp) {
    const el = document.getElementById('analyticsHealthBreakdown');
    const total = (exp.expired || 0) + (exp.expiring7Days || 0) + (exp.expiring15Days || 0) + (exp.expiring30Days || 0) + (exp.safe || 0);
    const rows = [
      { label: 'Expired', val: exp.expired ?? 0, color: 'var(--danger-text)' },
      { label: 'Expiring ≤ 7 Days', val: exp.expiring7Days ?? 0, color: 'var(--orange-text)' },
      { label: 'Expiring 8–15 Days', val: exp.expiring15Days ?? 0, color: 'var(--warning-text)' },
      { label: 'Expiring 16–30 Days', val: exp.expiring30Days ?? 0, color: 'var(--warning-text)' },
      { label: 'Safe (> 30 Days)', val: exp.safe ?? 0, color: 'var(--success-text)' }
    ];
    el.innerHTML = rows.map((r) => {
      const pct = total > 0 ? Math.round((r.val / total) * 100) : 0;
      return `
        <div class="chart-row">
          <div class="chart-row-header">
            <span>${r.label}</span>
            <strong style="color: ${r.color};">${r.val} (${pct}%)</strong>
          </div>
          <div class="chart-bar-track">
            <div class="chart-bar-fill" style="width: ${pct}%; background: ${r.color};"></div>
          </div>
        </div>
      `;
    }).join('');
  }
})();
