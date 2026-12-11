/**
 * Archived Medicines page controller: view, restore, or permanently delete.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const tableBody = document.getElementById('archivedTableBody');
  let archivedList = [];

  async function loadArchived() {
    try {
      const res = await MediVaultApi.request('/api/medicines/archived');
      archivedList = res.archived || [];
      renderTable(archivedList);
    } catch (err) {
      tableBody.innerHTML = `<tr><td colspan="7" class="empty-state text-danger">${MediVaultApi.escapeHtml(err.message)}</td></tr>`;
    }
  }

  function renderTable(list) {
    if (list.length === 0) {
      tableBody.innerHTML = `
        <tr>
          <td colspan="7" class="empty-state">
            <h3>No archived medicines</h3>
            <p>Medicines you archive from the Medicine Vault will appear here for safe recovery.</p>
          </td>
        </tr>
      `;
      return;
    }

    tableBody.innerHTML = list.map((m) => `
      <tr>
        <td><strong>${MediVaultApi.escapeHtml(m.name)}</strong></td>
        <td>${MediVaultApi.escapeHtml(m.category)}</td>
        <td>${MediVaultApi.escapeHtml(m.familyMemberName)}</td>
        <td>${m.quantity}</td>
        <td>${MediVaultApi.escapeHtml(m.expiryDate)}</td>
        <td class="text-muted">${MediVaultApi.escapeHtml((m.archivedAt || '').split('T')[0] || '—')}</td>
        <td>
          <div class="table-actions">
            <button class="btn btn-primary btn-sm" data-restore="${m.id}">Restore</button>
            <button class="btn btn-danger btn-sm" data-delete="${m.id}">Delete Permanently</button>
          </div>
        </td>
      </tr>
    `).join('');

    tableBody.querySelectorAll('[data-restore]').forEach((btn) => {
      btn.addEventListener('click', () => handleRestore(btn.dataset.restore));
    });
    tableBody.querySelectorAll('[data-delete]').forEach((btn) => {
      btn.addEventListener('click', () => handlePermanentDelete(btn.dataset.delete));
    });
  }

  async function handleRestore(id) {
    try {
      await MediVaultApi.request(`/api/medicines/${encodeURIComponent(id)}/restore`, { method: 'POST' });
      MediVaultApi.showToast('Medicine restored to active vault.');
      await loadArchived();
    } catch (err) {
      MediVaultApi.showToast(err.message, 'error');
    }
  }

  async function handlePermanentDelete(id) {
    const med = archivedList.find((m) => m.id === id);
    if (!med) return;
    if (!window.confirm(`Permanently delete "${med.name}"? This cannot be undone.`)) return;

    try {
      await MediVaultApi.request(`/api/medicines/${encodeURIComponent(id)}`, { method: 'DELETE' });
      MediVaultApi.showToast('Medicine permanently deleted.');
      await loadArchived();
    } catch (err) {
      MediVaultApi.showToast(err.message, 'error');
    }
  }

  await loadArchived();
})();
