/**
 * Family Members management page controller.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const grid = document.getElementById('familyCardsGrid');
  const modal = document.getElementById('familyModal');
  const form = document.getElementById('familyForm');
  const formAlert = document.getElementById('familyFormAlert');
  let membersList = [];

  async function loadMembers() {
    try {
      const res = await MediVaultApi.request('/api/family');
      membersList = res.familyMembers || [];
      renderCards(membersList);
    } catch (err) {
      grid.innerHTML = `<div class="card empty-state text-danger" style="grid-column: 1 / -1;">${MediVaultApi.escapeHtml(err.message)}</div>`;
    }
  }

  function renderCards(list) {
    if (list.length === 0) {
      grid.innerHTML = `
        <div class="card empty-state" style="grid-column: 1 / -1;">
          <h3>No family members added yet</h3>
          <p>Add household members to assign and filter medicines by person.</p>
        </div>
      `;
      return;
    }

    grid.innerHTML = list.map((fm) => {
      const initials = MediVaultLayout.getInitials(fm.name);
      return `
        <div class="family-card">
          <div class="family-card-top">
            <div class="family-avatar">${MediVaultApi.escapeHtml(initials)}</div>
            <div style="min-width: 0; flex: 1;">
              <div style="font-weight: 700; color: var(--navy-900); font-size: 1rem;">${MediVaultApi.escapeHtml(fm.name)}</div>
              <div class="text-muted" style="font-size: 0.82rem;">${MediVaultApi.escapeHtml(fm.relationship)}</div>
            </div>
            <span class="badge badge-neutral">${fm.medicineCount} med(s)</span>
          </div>
          <div class="text-secondary" style="font-size: 0.86rem; min-height: 20px;">
            ${MediVaultApi.escapeHtml(fm.notes || 'No household notes added.')}
          </div>
          <div class="table-actions" style="margin-top: auto; padding-top: 8px; border-top: 1px solid var(--border);">
            <a href="medicines.html?familyMemberId=${encodeURIComponent(fm.id)}" class="btn btn-primary btn-sm">View Medicines</a>
            <button class="btn btn-outline btn-sm" data-edit="${fm.id}">Edit</button>
            <button class="btn btn-danger btn-sm" data-delete="${fm.id}">Delete</button>
          </div>
        </div>
      `;
    }).join('');

    grid.querySelectorAll('[data-edit]').forEach((btn) => {
      btn.addEventListener('click', () => openModal(btn.dataset.edit));
    });
    grid.querySelectorAll('[data-delete]').forEach((btn) => {
      btn.addEventListener('click', () => handleDelete(btn.dataset.delete));
    });
  }

  function openModal(id = null) {
    formAlert.classList.add('hidden');
    if (id) {
      const fm = membersList.find((m) => m.id === id);
      if (!fm) return;
      document.getElementById('familyModalTitle').textContent = 'Edit Family Member';
      document.getElementById('familyId').value = fm.id;
      document.getElementById('memberName').value = fm.name;
      document.getElementById('memberRelation').value = fm.relationship;
      document.getElementById('memberNotes').value = fm.notes || '';
    } else {
      document.getElementById('familyModalTitle').textContent = 'Add Family Member';
      document.getElementById('familyId').value = '';
      document.getElementById('memberName').value = '';
      document.getElementById('memberRelation').value = '';
      document.getElementById('memberNotes').value = '';
    }
    modal.classList.remove('hidden');
  }

  function closeModal() {
    modal.classList.add('hidden');
  }

  document.getElementById('openAddFamilyBtn').addEventListener('click', () => openModal(null));
  document.getElementById('closeFamilyModal').addEventListener('click', closeModal);
  document.getElementById('cancelFamilyBtn').addEventListener('click', closeModal);

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    formAlert.classList.add('hidden');

    const id = document.getElementById('familyId').value;
    const payload = {
      name: document.getElementById('memberName').value.trim(),
      relationship: document.getElementById('memberRelation').value.trim(),
      notes: document.getElementById('memberNotes').value.trim()
    };

    try {
      if (id) {
        await MediVaultApi.request(`/api/family/${encodeURIComponent(id)}`, {
          method: 'PUT',
          body: JSON.stringify(payload)
        });
        MediVaultApi.showToast('Family member updated.');
      } else {
        await MediVaultApi.request('/api/family', {
          method: 'POST',
          body: JSON.stringify(payload)
        });
        MediVaultApi.showToast('Family member added.');
      }
      closeModal();
      await loadMembers();
    } catch (err) {
      formAlert.textContent = err.message;
      formAlert.classList.remove('hidden');
    }
  });

  async function handleDelete(id) {
    const fm = membersList.find((m) => m.id === id);
    if (!fm) return;
    if (!window.confirm(`Delete family member "${fm.name}"?`)) return;

    try {
      await MediVaultApi.request(`/api/family/${encodeURIComponent(id)}`, { method: 'DELETE' });
      MediVaultApi.showToast('Family member deleted.');
      await loadMembers();
    } catch (err) {
      MediVaultApi.showToast(err.message, 'error');
    }
  }

  await loadMembers();
})();
