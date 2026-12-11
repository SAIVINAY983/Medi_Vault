/**
 * Settings page controller: displays user profile, API config, and logout.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const profileEl = document.getElementById('profileDetails');
  profileEl.innerHTML = `
    <div><strong>Full Name:</strong> ${MediVaultApi.escapeHtml(user.fullName)}</div>
    <div><strong>Household Name:</strong> ${MediVaultApi.escapeHtml(user.householdName)}</div>
    <div><strong>Email Address:</strong> ${MediVaultApi.escapeHtml(user.email)}</div>
    <div><strong>Account Created:</strong> ${MediVaultApi.escapeHtml((user.createdAt || '').split('T')[0])}</div>
  `;

  document.getElementById('apiBaseDisplay').value = MediVaultApi.getBaseUrl();
  document.getElementById('settingsLogoutBtn').addEventListener('click', MediVaultLayout.logout);

  // ==================== BACKUP & RESTORE ====================
  const downloadBackupBtn = document.getElementById('downloadBackupBtn');
  const backupFileInput = document.getElementById('backupFileInput');
  const backupAlert = document.getElementById('backupAlert');
  const backupSuccess = document.getElementById('backupSuccess');
  const backupPreviewBox = document.getElementById('backupPreviewBox');
  const backupPreviewSummary = document.getElementById('backupPreviewSummary');
  const restoreModeSelect = document.getElementById('restoreModeSelect');
  const backupDupOption = document.getElementById('backupDupOption');
  const backupAllowDuplicates = document.getElementById('backupAllowDuplicates');
  const confirmRestoreBtn = document.getElementById('confirmRestoreBtn');

  let pendingBackupContent = '';

  downloadBackupBtn.addEventListener('click', async () => {
    try {
      await MediVaultApi.downloadCsv('/api/backup/export', `medivault-backup-${new Date().toISOString().split('T')[0]}.csv`);
      MediVaultApi.showToast('Backup file downloaded.');
    } catch (err) {
      MediVaultApi.showToast(err.message, 'error');
    }
  });

  backupFileInput.addEventListener('change', async (e) => {
    const file = e.target.files[0];
    if (!file) return;
    backupAlert.classList.add('hidden');
    backupSuccess.classList.add('hidden');
    backupPreviewBox.classList.add('hidden');

    try {
      pendingBackupContent = await file.text();
      const preview = await MediVaultApi.request('/api/backup/preview', {
        method: 'POST',
        body: JSON.stringify({ backupContent: pendingBackupContent })
      });

      backupPreviewSummary.innerHTML = `
        <div><strong>Backup Generated At:</strong> ${MediVaultApi.escapeHtml(preview.generatedAt || 'Unknown')}</div>
        <div><strong>Contents:</strong> ${preview.medicineCount} medicine(s), ${preview.familyCount} family member(s), ${preview.refillCount} refill record(s)</div>
        ${preview.duplicateCount > 0 ? `<div style="color: var(--warning-text); margin-top: 4px;"><strong>Warning:</strong> ${preview.duplicateCount} duplicate medicine(s) match your current vault.</div>` : ''}
      `;
      backupDupOption.classList.toggle('hidden', preview.duplicateCount === 0);
      backupAllowDuplicates.checked = false;
      backupPreviewBox.classList.remove('hidden');
    } catch (err) {
      pendingBackupContent = '';
      backupAlert.textContent = err.message;
      backupAlert.classList.remove('hidden');
    }
  });

  document.getElementById('cancelRestoreBtn').addEventListener('click', () => {
    backupPreviewBox.classList.add('hidden');
    backupFileInput.value = '';
    pendingBackupContent = '';
  });

  confirmRestoreBtn.addEventListener('click', async () => {
    if (!pendingBackupContent) return;
    const mode = restoreModeSelect.value;
    if (mode === 'replace' && !window.confirm('Replace mode will overwrite your current medicines, family members, and refill history. Continue?')) {
      return;
    }

    confirmRestoreBtn.disabled = true;
    confirmRestoreBtn.textContent = 'Restoring...';
    backupAlert.classList.add('hidden');

    try {
      const res = await MediVaultApi.request('/api/backup/restore', {
        method: 'POST',
        body: JSON.stringify({
          backupContent: pendingBackupContent,
          mode,
          allowDuplicates: backupAllowDuplicates.checked
        })
      });
      backupPreviewBox.classList.add('hidden');
      backupFileInput.value = '';
      pendingBackupContent = '';
      backupSuccess.textContent =
        `Restore complete (${res.mode}): ${res.restoredMedicines} medicine(s), ${res.restoredFamily} family member(s), ${res.restoredRefills} refill record(s) restored. ${res.skippedDuplicates} duplicate(s) skipped.`;
      backupSuccess.classList.remove('hidden');
      MediVaultApi.showToast('Backup restored successfully.');
    } catch (err) {
      backupAlert.textContent = err.message;
      backupAlert.classList.remove('hidden');
    } finally {
      confirmRestoreBtn.disabled = false;
      confirmRestoreBtn.textContent = 'Confirm Restore';
    }
  });
})();
