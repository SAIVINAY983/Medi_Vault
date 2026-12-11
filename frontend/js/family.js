/**
 * Family Members management page controller.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const tableBody = document.getElementById('familyTableBody');
  const modal = document.getElementById('familyModal');
  const form = document.getElementById('familyForm');
  const formAlert = document.getElementById('familyFormAlert');
  let membersList = [];

  async function loadMembers() {
    try {
      const res = await MediVaultApi.request('/api/family');
      membersList = res.familyMembers || [];
      renderTable(membersList);
    } catch (err) {
      tableBody.innerHTML = `<tr><td colspan="5" class="empty-state text-danger">${MediVaultApi.escapeHtml(err.message)}</td></tr>`;
    }
  }

  function renderTable(list) {
    if (list.length === 0) {
      tableBody.innerHTML = `
        <tr>
          <td colspan="5" class="empty-state">
            <h3>No family members added yet</h3>
            <p>Add household members to assign and filter medicines by person.</p>
          </td>
        </tr>
      `;
      return;
    }

    tableBody.innerHTML = list.map((fm) => `
      <tr>
        <td><strong>${MediVaultApi.escapeHtml(fm.name)}</strong></td>
        <td>${MediVaultApi.escapeHtml(fm.relationship)}</td>
        <td>
          <a href="medicines.html?familyMemberId=${encodeURIComponent(fm.id)}" class="badge badge-neutral">
            ${fm.medicineCount} medicine(s)
          </a>
        </td>
        <td class="text-secondary">${MediVaultApi.escapeHtml(fm.notes || '—')}</td>
        <td>
          <div class="table-actions">
            <button class="btn btn-outline btn-sm" data-edit="${fm.id}">Edit</button>
            <button class="btn btn-danger btn-sm" data-delete="${fm.id}">Delete</button>
          </div>
        </td>
      </tr>
    `).join('');

    tableBody.querySelectorAll('[data-edit]').forEach((btn) => {
      btn.addEventListener('click', () => openModal(btn.dataset.edit));
    });
    tableBody.querySelectorAll('[data-delete]').forEach((btn) => {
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
