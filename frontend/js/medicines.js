/**
 * Medicine Vault page: search, filter, sort, refill modal, edit, delete.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const searchInput = document.getElementById('searchInput');
  const categoryFilter = document.getElementById('categoryFilter');
  const familyFilter = document.getElementById('familyFilter');
  const statusFilter = document.getElementById('statusFilter');
  const sortSelect = document.getElementById('sortSelect');
  const tableBody = document.getElementById('medicinesTableBody');
  const mobileCards = document.getElementById('medicinesMobileCards');
  const paginationBar = document.getElementById('vaultPagination');
  const pageInfo = document.getElementById('vaultPageInfo');
  const prevBtn = document.getElementById('vaultPrevBtn');
  const nextBtn = document.getElementById('vaultNextBtn');

  const refillModal = document.getElementById('refillModal');
  const refillForm = document.getElementById('refillForm');
  let currentMedicines = [];
  let currentPage = 1;
  const PAGE_SIZE = 10;

  const urlParams = new URLSearchParams(window.location.search);
  const initialFamily = urlParams.get('familyMemberId') || '';
  const initialSearch = urlParams.get('search') || '';
  if (initialSearch) {
    searchInput.value = initialSearch;
  }

  async function loadFamilyOptions() {
    try {
      const res = await MediVaultApi.request('/api/family');
      const members = res.familyMembers || [];
      familyFilter.innerHTML = '<option value="">All Family Members</option><option value="general">General Household</option>';
      members.forEach((fm) => {
        const opt = document.createElement('option');
        opt.value = fm.id;
        opt.textContent = fm.name;
        familyFilter.appendChild(opt);
      });
      if (initialFamily) {
        familyFilter.value = initialFamily;
      }
    } catch {
      // ignore
    }
  }

  async function loadMedicines() {
    const params = new URLSearchParams();
    if (searchInput.value.trim()) params.set('search', searchInput.value.trim());
    if (categoryFilter.value) params.set('category', categoryFilter.value);
    if (familyFilter.value) params.set('familyMemberId', familyFilter.value);
    if (sortSelect.value) params.set('sort', sortSelect.value);

    try {
      const res = await MediVaultApi.request(`/api/medicines?${params.toString()}`);
      let list = res.medicines || [];
      const statusVal = statusFilter.value;
      if (statusVal === 'LOW_STOCK') {
        list = list.filter((m) => m.lowStock);
      } else if (statusVal) {
        list = list.filter((m) => m.expiryStatus === statusVal);
      }
      currentMedicines = list;
      currentPage = 1;
      renderTable(currentMedicines);
    } catch (err) {
      tableBody.innerHTML = `<tr><td colspan="7" class="empty-state text-danger">${MediVaultApi.escapeHtml(err.message)}</td></tr>`;
    }
  }

  function renderTable(list) {
    if (list.length === 0) {
      tableBody.innerHTML = `
        <tr>
          <td colspan="7" class="empty-state">
            <h3>No medicines found</h3>
            <p>Try adjusting your filters or add a new medicine to your vault.</p>
          </td>
        </tr>
      `;
      mobileCards.innerHTML = `
        <div class="card empty-state">
          <h3>No medicines found</h3>
          <p>Try adjusting your filters or add a new medicine to your vault.</p>
        </div>
      `;
      paginationBar.classList.add('hidden');
      return;
    }

    const totalPages = Math.max(1, Math.ceil(list.length / PAGE_SIZE));
    if (currentPage > totalPages) currentPage = totalPages;
    const start = (currentPage - 1) * PAGE_SIZE;
    const paged = list.slice(start, start + PAGE_SIZE);

    if (list.length > PAGE_SIZE) {
      paginationBar.classList.remove('hidden');
      pageInfo.textContent = `Showing ${start + 1}–${Math.min(start + PAGE_SIZE, list.length)} of ${list.length}`;
      prevBtn.disabled = currentPage <= 1;
      nextBtn.disabled = currentPage >= totalPages;
    } else {
      paginationBar.classList.add('hidden');
    }

    tableBody.innerHTML = paged.map((m) => `
      <tr>
        <td>
          <strong>${MediVaultApi.escapeHtml(m.name)}</strong>
          ${m.batchNumber ? `<div class="text-muted" style="font-size: 0.76rem;">Batch: ${MediVaultApi.escapeHtml(m.batchNumber)}</div>` : ''}
        </td>
        <td>${MediVaultApi.escapeHtml(m.category)}</td>
        <td>${MediVaultApi.escapeHtml(m.familyMemberName)}</td>
        <td>
          <strong>${m.quantity}</strong>
          <span class="text-muted" style="font-size: 0.76rem;">/ min ${m.minThreshold}</span>
          ${m.lowStock ? '<div><span class="badge badge-low-stock">Low Stock</span></div>' : ''}
        </td>
        <td>${MediVaultApi.escapeHtml(m.expiryDate)}</td>
        <td>${MediVaultApi.renderExpiryBadge(m.expiryStatus, m.daysUntilExpiry)}</td>
        <td>
          <div class="table-actions">
            <button class="btn btn-outline btn-sm" data-refill="${m.id}">Refill</button>
            <a href="add-medicine.html?id=${encodeURIComponent(m.id)}" class="btn btn-outline btn-sm">Edit</a>
            <button class="btn btn-danger btn-sm" data-archive="${m.id}">Archive</button>
          </div>
        </td>
      </tr>
    `).join('');

    mobileCards.innerHTML = paged.map((m) => `
      <div class="card" style="padding: 16px;">
        <div style="display: flex; justify-content: space-between; align-items: flex-start; gap: 8px; margin-bottom: 8px;">
          <div>
            <strong>${MediVaultApi.escapeHtml(m.name)}</strong>
            <div class="text-muted" style="font-size: 0.78rem;">${MediVaultApi.escapeHtml(m.category)} &bull; ${MediVaultApi.escapeHtml(m.familyMemberName)}</div>
          </div>
          ${MediVaultApi.renderExpiryBadge(m.expiryStatus, m.daysUntilExpiry)}
        </div>
        <div style="display: flex; justify-content: space-between; font-size: 0.84rem; margin-bottom: 12px;">
          <span>Qty: <strong>${m.quantity}</strong> / min ${m.minThreshold} ${m.lowStock ? '<span class="badge badge-low-stock">Low</span>' : ''}</span>
          <span class="text-muted">Exp: ${MediVaultApi.escapeHtml(m.expiryDate)}</span>
        </div>
        <div class="table-actions">
          <button class="btn btn-outline btn-sm" data-refill="${m.id}">Refill</button>
          <a href="add-medicine.html?id=${encodeURIComponent(m.id)}" class="btn btn-outline btn-sm">Edit</a>
          <button class="btn btn-danger btn-sm" data-archive="${m.id}">Archive</button>
        </div>
      </div>
    `).join('');

    document.querySelectorAll('[data-refill]').forEach((btn) => {
      btn.addEventListener('click', () => openRefillModal(btn.dataset.refill));
    });
    document.querySelectorAll('[data-archive]').forEach((btn) => {
      btn.addEventListener('click', () => handleArchive(btn.dataset.archive));
    });
  }

  prevBtn.addEventListener('click', () => {
    if (currentPage > 1) {
      currentPage--;
      renderTable(currentMedicines);
    }
  });
  nextBtn.addEventListener('click', () => {
    const totalPages = Math.ceil(currentMedicines.length / PAGE_SIZE);
    if (currentPage < totalPages) {
      currentPage++;
      renderTable(currentMedicines);
    }
  });

  function openRefillModal(id) {
    const med = currentMedicines.find((m) => m.id === id);
    if (!med) return;
    document.getElementById('refillMedicineId').value = med.id;
    document.getElementById('refillMedicineLabel').textContent = `${med.name} — Current quantity: ${med.quantity}`;
    document.getElementById('refillQty').value = '';
    document.getElementById('refillDate').value = new Date().toISOString().split('T')[0];
    document.getElementById('refillNotes').value = '';
    refillModal.classList.remove('hidden');
  }

  function closeRefillModal() {
    refillModal.classList.add('hidden');
  }

  document.getElementById('closeRefillModal').addEventListener('click', closeRefillModal);
  document.getElementById('cancelRefillBtn').addEventListener('click', closeRefillModal);

  refillForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    const id = document.getElementById('refillMedicineId').value;
    const med = currentMedicines.find((m) => m.id === id);
    if (!med) return;

    const mode = document.getElementById('refillMode').value;
    const units = parseInt(document.getElementById('refillQty').value, 10);
    if (Number.isNaN(units) || units < 0) {
      MediVaultApi.showToast('Please enter a valid non-negative number.', 'error');
      return;
    }

    const newQuantity = mode === 'add' ? med.quantity + units : units;
    const refillDate = document.getElementById('refillDate').value;
    const refillNotes = document.getElementById('refillNotes').value.trim();

    try {
      await MediVaultApi.request(`/api/medicines/${encodeURIComponent(id)}`, {
        method: 'PUT',
        body: JSON.stringify({
          quantity: newQuantity,
          refillDate,
          refillNotes: refillNotes || (mode === 'add' ? `Added ${units} units` : `Updated quantity to ${units}`)
        })
      });
      closeRefillModal();
      MediVaultApi.showToast('Stock updated successfully.');
      await loadMedicines();
    } catch (err) {
      MediVaultApi.showToast(err.message, 'error');
    }
  });

  async function handleArchive(id) {
    const med = currentMedicines.find((m) => m.id === id);
    if (!med) return;
    if (!window.confirm(`Archive "${med.name}"? You can restore it later from Archived Medicines.`)) return;

    try {
      await MediVaultApi.request(`/api/medicines/${encodeURIComponent(id)}/archive`, { method: 'POST' });
      MediVaultApi.showToast('Medicine archived.');
      await loadMedicines();
    } catch (err) {
      MediVaultApi.showToast(err.message, 'error');
    }
  }

  let debounceTimer;
  searchInput.addEventListener('input', () => {
    clearTimeout(debounceTimer);
    debounceTimer = setTimeout(loadMedicines, 220);
  });
  categoryFilter.addEventListener('change', loadMedicines);
  familyFilter.addEventListener('change', loadMedicines);
  statusFilter.addEventListener('change', loadMedicines);
  sortSelect.addEventListener('change', loadMedicines);

  await loadFamilyOptions();
  await loadMedicines();

  // ==================== BULK CSV IMPORT ====================
  const importModal = document.getElementById('importModal');
  const importAlert = document.getElementById('importAlert');
  const importFileInput = document.getElementById('importFileInput');
  const importFileName = document.getElementById('importFileName');
  const importPreviewSection = document.getElementById('importPreviewSection');
  const importSummaryBar = document.getElementById('importSummaryBar');
  const importPreviewBody = document.getElementById('importPreviewBody');
  const importDuplicateOption = document.getElementById('importDuplicateOption');
  const importAllowDuplicates = document.getElementById('importAllowDuplicates');
  const confirmImportBtn = document.getElementById('confirmImportBtn');
  const downloadRejectedBtn = document.getElementById('downloadRejectedBtn');
  const importResultSection = document.getElementById('importResultSection');
  const importResultBanner = document.getElementById('importResultBanner');
  const downloadRejectedAfterBtn = document.getElementById('downloadRejectedAfterBtn');

  let currentImportCsv = '';
  let currentRejectedCsv = '';

  function openImportModal() {
    importAlert.classList.add('hidden');
    importPreviewSection.classList.add('hidden');
    importResultSection.classList.add('hidden');
    importFileInput.value = '';
    importFileName.textContent = 'No file selected';
    currentImportCsv = '';
    currentRejectedCsv = '';
    importAllowDuplicates.checked = false;
    importModal.classList.remove('hidden');
  }

  function closeImportModal() {
    importModal.classList.add('hidden');
  }

  document.getElementById('openImportModalBtn').addEventListener('click', openImportModal);
  document.getElementById('closeImportModal').addEventListener('click', closeImportModal);
  document.getElementById('cancelImportBtn').addEventListener('click', closeImportModal);
  document.getElementById('finishImportBtn').addEventListener('click', async () => {
    closeImportModal();
    await loadMedicines();
  });

  document.getElementById('downloadTemplateBtn').addEventListener('click', async () => {
    try {
      await MediVaultApi.downloadCsv('/api/medicines/import/template', 'medivault-import-template.csv');
      MediVaultApi.showToast('Sample CSV template downloaded.');
    } catch (err) {
      MediVaultApi.showToast(err.message, 'error');
    }
  });

  importFileInput.addEventListener('change', async (e) => {
    const file = e.target.files[0];
    if (!file) return;
    importAlert.classList.add('hidden');
    importResultSection.classList.add('hidden');
    importFileName.textContent = file.name;

    try {
      currentImportCsv = await file.text();
      const preview = await MediVaultApi.request('/api/medicines/import/preview', {
        method: 'POST',
        body: JSON.stringify({ csvContent: currentImportCsv })
      });
      renderImportPreview(preview);
    } catch (err) {
      importPreviewSection.classList.add('hidden');
      importAlert.textContent = err.message;
      importAlert.classList.remove('hidden');
    }
  });

  function renderImportPreview(preview) {
    currentRejectedCsv = preview.rejectedCsv || '';
    importSummaryBar.innerHTML = `
      <div><strong>Total Rows:</strong> ${preview.totalRows}</div>
      <div style="color: var(--success-text);"><strong>Valid:</strong> ${preview.validCount}</div>
      <div style="color: var(--danger-text);"><strong>Invalid:</strong> ${preview.invalidCount}</div>
      <div style="color: var(--warning-text);"><strong>Duplicates:</strong> ${preview.duplicateCount}</div>
    `;

    importDuplicateOption.classList.toggle('hidden', preview.duplicateCount === 0);
    downloadRejectedBtn.classList.toggle('hidden', !currentRejectedCsv);
    confirmImportBtn.disabled = preview.validCount === 0;

    importPreviewBody.innerHTML = (preview.rows || []).map((r) => {
      let statusHtml;
      if (!r.valid) {
        statusHtml = `<span class="badge badge-expired">Invalid</span> <span class="text-danger" style="font-size: 0.78rem;">${MediVaultApi.escapeHtml((r.errors || []).join('; '))}</span>`;
      } else if (r.duplicate) {
        statusHtml = `<span class="badge badge-warning">Duplicate</span>`;
      } else {
        statusHtml = `<span class="badge badge-safe">Valid</span>`;
      }
      return `
        <tr>
          <td>#${r.rowNumber}</td>
          <td><strong>${MediVaultApi.escapeHtml(r.medicineName || '—')}</strong>${r.batchNumber ? ` <span class="text-muted">(${MediVaultApi.escapeHtml(r.batchNumber)})</span>` : ''}</td>
          <td>${MediVaultApi.escapeHtml(r.familyMember || 'General')}</td>
          <td>${MediVaultApi.escapeHtml(r.quantity || '—')}</td>
          <td>${MediVaultApi.escapeHtml(r.expiryDate || '—')}</td>
          <td>${statusHtml}</td>
        </tr>
      `;
    }).join('');

    importPreviewSection.classList.remove('hidden');
  }

  downloadRejectedBtn.addEventListener('click', () => {
    if (currentRejectedCsv) {
      MediVaultApi.downloadTextAsCsv('medivault-rejected-rows.csv', currentRejectedCsv);
    }
  });
  downloadRejectedAfterBtn.addEventListener('click', () => {
    if (currentRejectedCsv) {
      MediVaultApi.downloadTextAsCsv('medivault-rejected-rows.csv', currentRejectedCsv);
    }
  });

  confirmImportBtn.addEventListener('click', async () => {
    confirmImportBtn.disabled = true;
    confirmImportBtn.textContent = 'Importing...';
    try {
      const res = await MediVaultApi.request('/api/medicines/import/confirm', {
        method: 'POST',
        body: JSON.stringify({
          csvContent: currentImportCsv,
          allowDuplicates: importAllowDuplicates.checked
        })
      });
      currentRejectedCsv = res.rejectedCsv || '';
      importPreviewSection.classList.add('hidden');
      importResultBanner.textContent =
        `Import complete: ${res.importedCount} imported, ${res.skippedDuplicates} duplicate(s) skipped, ${res.invalidCount} invalid row(s) rejected.`;
      downloadRejectedAfterBtn.classList.toggle('hidden', !currentRejectedCsv);
      importResultSection.classList.remove('hidden');
      MediVaultApi.showToast(`Imported ${res.importedCount} medicine(s).`);
    } catch (err) {
      importAlert.textContent = err.message;
      importAlert.classList.remove('hidden');
    } finally {
      confirmImportBtn.disabled = false;
      confirmImportBtn.textContent = 'Confirm Import';
    }
  });
})();
