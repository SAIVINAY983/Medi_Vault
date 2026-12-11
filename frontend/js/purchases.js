/**
 * Purchase & Refill History page controller.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const medFilter = document.getElementById('purchaseMedFilter');
  const supplierFilter = document.getElementById('supplierFilter');
  const fromInput = document.getElementById('purchaseFromDate');
  const toInput = document.getElementById('purchaseToDate');
  const tableBody = document.getElementById('purchasesTableBody');

  const modal = document.getElementById('purchaseModal');
  const form = document.getElementById('purchaseForm');
  const formAlert = document.getElementById('purchaseFormAlert');
  const purchaseMedSelect = document.getElementById('purchaseMedicineId');

  async function loadMedicinesDropdown() {
    try {
      const res = await MediVaultApi.request('/api/medicines');
      const meds = res.medicines || [];
      medFilter.innerHTML = '<option value="">All Medicines</option>';
      purchaseMedSelect.innerHTML = '<option value="">Select medicine</option>';
      meds.forEach((m) => {
        const opt1 = document.createElement('option');
        opt1.value = m.id;
        opt1.textContent = m.name;
        medFilter.appendChild(opt1);

        const opt2 = document.createElement('option');
        opt2.value = m.id;
        opt2.textContent = `${m.name} (Current: ${m.quantity})`;
        purchaseMedSelect.appendChild(opt2);
      });
    } catch {
      // ignore
    }
  }

  async function loadPurchases() {
    const params = new URLSearchParams();
    if (medFilter.value) params.set('medicineId', medFilter.value);
    if (supplierFilter.value.trim()) params.set('supplier', supplierFilter.value.trim());
    if (fromInput.value) params.set('from', fromInput.value);
    if (toInput.value) params.set('to', toInput.value);

    try {
      const res = await MediVaultApi.request(`/api/purchases?${params.toString()}`);
      const s = res.summary || {};
      document.getElementById('sumRecords').textContent = s.totalRecords ?? 0;
      document.getElementById('sumUnits').textContent = s.totalQuantityPurchased ?? 0;
      document.getElementById('sumSpend').textContent = Number(s.totalSpend ?? 0).toFixed(2);
      document.getElementById('sumSuppliers').textContent = s.uniqueSuppliers ?? 0;

      renderTable(res.purchases || []);
    } catch (err) {
      tableBody.innerHTML = `<tr><td colspan="9" class="empty-state text-danger">${MediVaultApi.escapeHtml(err.message)}</td></tr>`;
    }
  }

  function renderTable(items) {
    if (items.length === 0) {
      tableBody.innerHTML = `
        <tr>
          <td colspan="9" class="empty-state">
            <h3>No purchase or refill records found</h3>
            <p>Record a purchase or refill a medicine to track quantities, suppliers, and dates.</p>
          </td>
        </tr>
      `;
      return;
    }

    tableBody.innerHTML = items.map((p) => {
      const diff = p.addedUnits >= 0 ? `+${p.addedUnits}` : `${p.addedUnits}`;
      return `
        <tr>
          <td><strong>${MediVaultApi.escapeHtml(p.medicineName)}</strong></td>
          <td><span class="badge badge-neutral">${MediVaultApi.escapeHtml(p.recordType || 'REFILL')}</span></td>
          <td><strong>${diff}</strong></td>
          <td>${p.previousQuantity} &rarr; ${p.newQuantity}</td>
          <td>${MediVaultApi.escapeHtml(p.purchaseDate || '—')}</td>
          <td>${MediVaultApi.escapeHtml(p.refillDate || '—')}</td>
          <td>${MediVaultApi.escapeHtml(p.supplier || '—')}</td>
          <td>${p.price ? MediVaultApi.escapeHtml(p.price) : '—'}</td>
          <td class="text-secondary">${MediVaultApi.escapeHtml(p.notes || '—')}</td>
        </tr>
      `;
    }).join('');
  }

  function openModal() {
    formAlert.classList.add('hidden');
    form.reset();
    const today = new Date().toISOString().split('T')[0];
    document.getElementById('purchaseDate').value = today;
    document.getElementById('refillDate').value = today;
    modal.classList.remove('hidden');
  }

  function closeModal() {
    modal.classList.add('hidden');
  }

  document.getElementById('openPurchaseModalBtn').addEventListener('click', openModal);
  document.getElementById('closePurchaseModal').addEventListener('click', closeModal);
  document.getElementById('cancelPurchaseBtn').addEventListener('click', closeModal);

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    formAlert.classList.add('hidden');

    const payload = {
      medicineId: purchaseMedSelect.value,
      quantityPurchased: parseInt(document.getElementById('purchaseQty').value, 10),
      purchaseDate: document.getElementById('purchaseDate').value,
      refillDate: document.getElementById('refillDate').value,
      price: document.getElementById('purchasePrice').value.trim(),
      supplier: document.getElementById('purchaseSupplier').value.trim(),
      notes: document.getElementById('purchaseNotes').value.trim(),
      updateStock: true
    };

    try {
      await MediVaultApi.request('/api/purchases', {
        method: 'POST',
        body: JSON.stringify(payload)
      });
      closeModal();
      MediVaultApi.showToast('Purchase recorded and stock updated.');
      await loadMedicinesDropdown();
      await loadPurchases();
    } catch (err) {
      formAlert.textContent = err.message;
      formAlert.classList.remove('hidden');
    }
  });

  let timer;
  supplierFilter.addEventListener('input', () => {
    clearTimeout(timer);
    timer = setTimeout(loadPurchases, 220);
  });
  medFilter.addEventListener('change', loadPurchases);
  fromInput.addEventListener('change', loadPurchases);
  toInput.addEventListener('change', loadPurchases);

  await loadMedicinesDropdown();
  await loadPurchases();
})();
