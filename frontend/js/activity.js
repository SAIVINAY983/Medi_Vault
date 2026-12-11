/**
 * Activity History page controller: timeline, search, type filter, date range filter.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const searchInput = document.getElementById('activitySearch');
  const typeSelect = document.getElementById('activityTypeFilter');
  const fromInput = document.getElementById('activityFromDate');
  const toInput = document.getElementById('activityToDate');
  const clearBtn = document.getElementById('clearFiltersBtn');
  const timeline = document.getElementById('activityTimeline');
  const countBadge = document.getElementById('activityCountBadge');

  const TYPE_LABELS = {
    MEDICINE_ADDED: { label: 'Added', cls: 'badge-safe' },
    MEDICINE_EDITED: { label: 'Edited', cls: 'badge-neutral' },
    MEDICINE_DELETED: { label: 'Deleted', cls: 'badge-expired' },
    QUANTITY_UPDATED: { label: 'Qty Updated', cls: 'badge-warning' },
    MEDICINE_REFILLED: { label: 'Refilled', cls: 'badge-low-stock' },
    FAMILY_ADDED: { label: 'Family Added', cls: 'badge-safe' },
    FAMILY_DELETED: { label: 'Family Deleted', cls: 'badge-critical' },
    BACKUP_RESTORED: { label: 'Backup Restored', cls: 'badge-low-stock' }
  };

  async function loadActivities() {
    const params = new URLSearchParams();
    if (searchInput.value.trim()) params.set('search', searchInput.value.trim());
    if (typeSelect.value) params.set('type', typeSelect.value);
    if (fromInput.value) params.set('from', fromInput.value);
    if (toInput.value) params.set('to', toInput.value);

    try {
      const res = await MediVaultApi.request(`/api/activities?${params.toString()}`);
      const items = res.activities || [];
      countBadge.textContent = `${items.length} event${items.length === 1 ? '' : 's'}`;
      renderTimeline(items);
    } catch (err) {
      timeline.innerHTML = `<div class="empty-state text-danger">${MediVaultApi.escapeHtml(err.message)}</div>`;
    }
  }

  function renderTimeline(items) {
    if (items.length === 0) {
      timeline.innerHTML = `
        <div class="empty-state">
          <h3>No activity recorded</h3>
          <p>Changes to your medicines, refills, and family members will appear here.</p>
        </div>
      `;
      return;
    }

    timeline.innerHTML = `<div class="timeline">${items.map((item) => {
      const meta = TYPE_LABELS[item.activityType] || { label: item.activityType, cls: 'badge-neutral' };
      const formattedTime = formatTimestamp(item.timestamp);
      const valueDiff = (item.previousValue || item.newValue)
        ? `<div class="text-muted" style="font-size: 0.78rem; margin-top: 4px;">
             ${item.previousValue ? `Previous: ${MediVaultApi.escapeHtml(item.previousValue)}` : ''}
             ${(item.previousValue && item.newValue) ? ' &rarr; ' : ''}
             ${item.newValue ? `New: ${MediVaultApi.escapeHtml(item.newValue)}` : ''}
           </div>`
        : '';

      return `
        <div class="timeline-item">
          <span class="timeline-dot"></span>
          <div>
            <div style="display: flex; align-items: center; gap: 8px; flex-wrap: wrap;">
              <span class="badge ${meta.cls}">${MediVaultApi.escapeHtml(meta.label)}</span>
              ${item.medicineName ? `<strong>${MediVaultApi.escapeHtml(item.medicineName)}</strong>` : ''}
            </div>
            <div style="margin-top: 4px; font-size: 0.9rem;">${MediVaultApi.escapeHtml(item.description)}</div>
            ${valueDiff}
          </div>
          <div class="text-muted" style="font-size: 0.78rem; white-space: nowrap;">
            ${MediVaultApi.escapeHtml(formattedTime)}
          </div>
        </div>
      `;
    }).join('')}</div>`;
  }

  function formatTimestamp(iso) {
    if (!iso) return '';
    try {
      return new Date(iso).toLocaleString();
    } catch {
      return iso;
    }
  }

  let debounceTimer;
  searchInput.addEventListener('input', () => {
    clearTimeout(debounceTimer);
    debounceTimer = setTimeout(loadActivities, 220);
  });
  typeSelect.addEventListener('change', loadActivities);
  fromInput.addEventListener('change', loadActivities);
  toInput.addEventListener('change', loadActivities);

  clearBtn.addEventListener('click', () => {
    searchInput.value = '';
    typeSelect.value = '';
    fromInput.value = '';
    toInput.value = '';
    loadActivities();
  });

  await loadActivities();
})();
