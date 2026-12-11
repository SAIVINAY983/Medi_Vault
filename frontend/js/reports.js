/**
 * Reports page controller: preview reports and export safe CSV.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const reportSelect = document.getElementById('reportTypeSelect');
  const tableBody = document.getElementById('reportTableBody');
  const summaryEl = document.getElementById('reportSummary');
  const exportBtn = document.getElementById('exportCsvBtn');

  async function loadReport() {
    const type = reportSelect.value;
    try {
      const res = await MediVaultApi.request(`/api/reports/${encodeURIComponent(type)}`);
      const items = res.items || [];
      summaryEl.innerHTML = `
        <div><strong>Report Type:</strong> ${MediVaultApi.escapeHtml(reportSelect.options[reportSelect.selectedIndex].text)}</div>
        <div><strong>Matching Records:</strong> ${items.length}</div>
      `;

      if (items.length === 0) {
        tableBody.innerHTML = '<tr><td colspan="7" class="empty-state">No records match this report.</td></tr>';
        return;
      }

      tableBody.innerHTML = items.map((m) => `
        <tr>
          <td><strong>${MediVaultApi.escapeHtml(m.name)}</strong></td>
          <td>${MediVaultApi.escapeHtml(m.category)}</td>
          <td>${MediVaultApi.escapeHtml(m.familyMemberName)}</td>
          <td>${m.quantity}</td>
          <td>${m.minThreshold}</td>
          <td>${MediVaultApi.escapeHtml(m.expiryDate)}</td>
          <td>
            ${MediVaultApi.renderExpiryBadge(m.expiryStatus, m.daysUntilExpiry)}
            ${m.lowStock ? ' <span class="badge badge-low-stock">Low Stock</span>' : ''}
          </td>
        </tr>
      `).join('');
    } catch (err) {
      tableBody.innerHTML = `<tr><td colspan="7" class="empty-state text-danger">${MediVaultApi.escapeHtml(err.message)}</td></tr>`;
    }
  }

  reportSelect.addEventListener('change', loadReport);
  exportBtn.addEventListener('click', async () => {
    const type = reportSelect.value;
    try {
      await MediVaultApi.downloadCsv(`/api/reports/export?type=${encodeURIComponent(type)}`, `medivault-${type}.csv`);
      MediVaultApi.showToast('CSV report downloaded.');
    } catch (err) {
      MediVaultApi.showToast(err.message, 'error');
    }
  });

  await loadReport();
})();
