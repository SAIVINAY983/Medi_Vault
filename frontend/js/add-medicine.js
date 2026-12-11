/**
 * Add / Edit Medicine page controller + Replenishment History viewer.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const urlParams = new URLSearchParams(window.location.search);
  const editId = urlParams.get('id');

  const form = document.getElementById('medicineForm');
  const formAlert = document.getElementById('formAlert');
  const saveBtn = document.getElementById('saveBtn');
  const familySelect = document.getElementById('familyMemberId');

  function showError(msg) {
    formAlert.textContent = msg;
    formAlert.classList.remove('hidden');
  }

  async function loadFamilyMembers() {
    try {
      const res = await MediVaultApi.request('/api/family');
      const members = res.familyMembers || [];
      familySelect.innerHTML = '<option value="">General Household</option>';
      members.forEach((fm) => {
        const opt = document.createElement('option');
        opt.value = fm.id;
        opt.textContent = `${fm.name} (${fm.relationship})`;
        familySelect.appendChild(opt);
      });
    } catch {
      // ignore
    }
  }

  async function loadExistingMedicine(id) {
    document.getElementById('formTitle').textContent = 'Edit Medicine';
    saveBtn.textContent = 'Update Medicine';

    try {
      const res = await MediVaultApi.request(`/api/medicines/${encodeURIComponent(id)}`);
      const m = res.medicine;
      document.getElementById('name').value = m.name || '';
      document.getElementById('category').value = m.category || '';
      document.getElementById('familyMemberId').value = m.familyMemberId || '';
      document.getElementById('batchNumber').value = m.batchNumber || '';
      document.getElementById('quantity').value = m.quantity ?? 0;
      document.getElementById('minThreshold').value = m.minThreshold ?? 0;
      document.getElementById('expiryDate').value = m.expiryDate || '';
      document.getElementById('purchaseDate').value = m.purchaseDate || '';
      document.getElementById('notes').value = m.notes || '';

      renderRefillHistory(res.refillHistory || []);
    } catch (err) {
      showError(err.message);
    }
  }

  function renderRefillHistory(history) {
    const card = document.getElementById('refillHistoryCard');
    const container = document.getElementById('refillHistoryList');
    card.classList.remove('hidden');
    if (history.length === 0) {
      container.innerHTML = '<p class="text-muted">No replenishment history recorded yet.</p>';
      return;
    }
    container.innerHTML = history.map((h) => {
      const diff = h.addedUnits >= 0 ? `+${h.addedUnits}` : `${h.addedUnits}`;
      return `
        <div class="preview-row" style="margin-bottom: 8px;">
          <div>
            <strong>${MediVaultApi.escapeHtml(h.refillDate)}</strong>
            <div class="text-muted" style="font-size: 0.8rem;">${MediVaultApi.escapeHtml(h.notes)}</div>
          </div>
          <div style="text-align: right;">
            <span class="badge badge-neutral">${h.previousQuantity} &rarr; ${h.newQuantity} (${diff})</span>
          </div>
        </div>
      `;
    }).join('');
  }

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    formAlert.classList.add('hidden');

    const payload = {
      name: document.getElementById('name').value.trim(),
      category: document.getElementById('category').value,
      familyMemberId: document.getElementById('familyMemberId').value,
      batchNumber: document.getElementById('batchNumber').value.trim(),
      quantity: parseInt(document.getElementById('quantity').value, 10),
      minThreshold: parseInt(document.getElementById('minThreshold').value, 10),
      expiryDate: document.getElementById('expiryDate').value,
      purchaseDate: document.getElementById('purchaseDate').value,
      notes: document.getElementById('notes').value.trim()
    };

    if (!payload.name || !payload.category || Number.isNaN(payload.quantity) || Number.isNaN(payload.minThreshold) || !payload.expiryDate) {
      showError('Please fill in all required fields.');
      return;
    }

    saveBtn.disabled = true;
    saveBtn.textContent = editId ? 'Updating...' : 'Saving...';

    try {
      if (editId) {
        await MediVaultApi.request(`/api/medicines/${encodeURIComponent(editId)}`, {
          method: 'PUT',
          body: JSON.stringify(payload)
        });
        MediVaultApi.showToast('Medicine updated.');
      } else {
        await MediVaultApi.request('/api/medicines', {
          method: 'POST',
          body: JSON.stringify(payload)
        });
        MediVaultApi.showToast('Medicine added to vault.');
      }
      window.location.href = 'medicines.html';
    } catch (err) {
      showError(err.message);
      saveBtn.disabled = false;
      saveBtn.textContent = editId ? 'Update Medicine' : 'Save Medicine';
    }
  });

  await loadFamilyMembers();
  if (editId) {
    await loadExistingMedicine(editId);
  }
})();
