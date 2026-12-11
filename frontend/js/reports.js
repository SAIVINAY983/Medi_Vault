/**
 * Reports page controller: preview reports and export safe CSV.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const reportSelect = document.getElementById('reportTypeSelect');
  const tableHead = document.getElementById('reportTableHead');
  const tableBody = document.getElementById('reportTableBody');
  const summaryEl = document.getElementById('reportSummary');
  const exportBtn = document.getElementById('exportCsvBtn');
  const printBtn = document.getElementById('printReportBtn');
  const printMeta = document.getElementById('printMeta');

  async function loadReport() {
    const type = reportSelect.value;
    const label = reportSelect.options[reportSelect.selectedIndex].text;
    const generatedAt = new Date().toLocaleString();
    exportBtn.classList.toggle('hidden', type === 'purchases');

    try {
      const res = await MediVaultApi.request(`/api/reports/${encodeURIComponent(type)}`);
      const items = res.items || [];

      printMeta.textContent = `${label} • Household: ${user.householdName || user.fullName} • Generated: ${generatedAt}`;
      summaryEl.innerHTML = `
        <div><strong>Report Type:</strong> ${MediVaultApi.escapeHtml(label)}</div>
        <div><strong>Matching Records:</strong> ${items.length}</div>
        <div><strong>Generated:</strong> ${MediVaultApi.escapeHtml(generatedAt)}</div>
      `;

      if (type === 'purchases') {
        tableHead.innerHTML = `
          <tr>
            <th>Medicine</th>
            <th>Type</th>
            <th>Qty Purchased</th>
            <th>Stock Change</th>
            <th>Purchase Date</th>
            <th>Refill Date</th>
            <th>Supplier</th>
            <th>Price</th>
          </tr>
        `;
        if (items.length === 0) {
          tableBody.innerHTML = '<tr><td colspan="8" class="empty-state">No purchase or refill records found.</td></tr>';
          return;
        }
        tableBody.innerHTML = items.map((p) => `
          <tr>
            <td><strong>${MediVaultApi.escapeHtml(p.medicineName)}</strong></td>
            <td>${MediVaultApi.escapeHtml(p.recordType || 'REFILL')}</td>
            <td>${p.addedUnits >= 0 ? `+${p.addedUnits}` : p.addedUnits}</td>
            <td>${p.previousQuantity} &rarr; ${p.newQuantity}</td>
            <td>${MediVaultApi.escapeHtml(p.purchaseDate || '—')}</td>
            <td>${MediVaultApi.escapeHtml(p.refillDate || '—')}</td>
            <td>${MediVaultApi.escapeHtml(p.supplier || '—')}</td>
            <td>${p.price ? MediVaultApi.escapeHtml(p.price) : '—'}</td>
          </tr>
        `).join('');
        return;
      }

      tableHead.innerHTML = `
        <tr>
          <th>Medicine</th>
          <th>Category</th>
          <th>Family Member</th>
          <th>Quantity</th>
          <th>Min Threshold</th>
          <th>Expiry Date</th>
          <th>Status</th>
        </tr>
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
  printBtn.addEventListener('click', () => window.print());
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
