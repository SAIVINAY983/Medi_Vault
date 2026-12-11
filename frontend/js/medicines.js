/**
 * Medicine Vault page: search, filter, sort, refill modal, edit, delete.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const searchInput = document.getElementById('searchInput');
  const categoryFilter = document.getElementById('categoryFilter');
  const familyFilter = document.getElementById('familyFilter');
  const sortSelect = document.getElementById('sortSelect');
  const tableBody = document.getElementById('medicinesTableBody');

  const refillModal = document.getElementById('refillModal');
  const refillForm = document.getElementById('refillForm');
  let currentMedicines = [];

  // Preselect familyMemberId if passed via URL (?familyMemberId=...)
  const urlParams = new URLSearchParams(window.location.search);
  const initialFamily = urlParams.get('familyMemberId') || '';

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
      currentMedicines = res.medicines || [];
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
      return;
    }

    tableBody.innerHTML = list.map((m) => `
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
            <button class="btn btn-danger btn-sm" data-delete="${m.id}">Delete</button>
          </div>
        </td>
      </tr>
    `).join('');

    tableBody.querySelectorAll('[data-refill]').forEach((btn) => {
      btn.addEventListener('click', () => openRefillModal(btn.dataset.refill));
    });
    tableBody.querySelectorAll('[data-delete]').forEach((btn) => {
      btn.addEventListener('click', () => handleDelete(btn.dataset.delete));
    });
  }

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

  async function handleDelete(id) {
    const med = currentMedicines.find((m) => m.id === id);
    if (!med) return;
    if (!window.confirm(`Delete "${med.name}" from your household vault?`)) return;

    try {
      await MediVaultApi.request(`/api/medicines/${encodeURIComponent(id)}`, { method: 'DELETE' });
      MediVaultApi.showToast('Medicine deleted.');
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
  sortSelect.addEventListener('change', loadMedicines);

  await loadFamilyOptions();
  await loadMedicines();
})();
