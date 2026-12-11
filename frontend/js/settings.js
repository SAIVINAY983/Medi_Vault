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
})();
