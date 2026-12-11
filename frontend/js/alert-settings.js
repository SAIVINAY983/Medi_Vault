/**
 * Custom Expiry Alert Settings page controller.
 */
(async () => {
  const user = await MediVaultLayout.init();
  if (!user) return;

  const form = document.getElementById('alertSettingsForm');
  const banner = document.getElementById('alertSettingsBanner');
  const saveBtn = document.getElementById('saveAlertSettingsBtn');

  function showBanner(msg, isError = false) {
    banner.textContent = msg;
    banner.className = `alert-banner ${isError ? 'alert-error' : 'alert-success'}`;
    banner.classList.remove('hidden');
  }

  async function loadSettings() {
    try {
      const res = await MediVaultApi.request('/api/settings/alerts');
      const s = res.settings || {};
      document.getElementById('enable7Days').checked = Boolean(s.enable7Days);
      document.getElementById('enable15Days').checked = Boolean(s.enable15Days);
      document.getElementById('enable30Days').checked = Boolean(s.enable30Days);
      document.getElementById('customWarningDays').value = s.customWarningDays ?? 30;
      document.getElementById('defaultLowStockThreshold').value = s.defaultLowStockThreshold ?? 5;
      document.getElementById('lowStockAlertsEnabled').checked = Boolean(s.lowStockAlertsEnabled);
    } catch (err) {
      showBanner(err.message, true);
    }
  }

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    banner.classList.add('hidden');
    saveBtn.disabled = true;
    saveBtn.textContent = 'Saving...';

    const payload = {
      enable7Days: document.getElementById('enable7Days').checked,
      enable15Days: document.getElementById('enable15Days').checked,
      enable30Days: document.getElementById('enable30Days').checked,
      customWarningDays: parseInt(document.getElementById('customWarningDays').value, 10),
      defaultLowStockThreshold: parseInt(document.getElementById('defaultLowStockThreshold').value, 10),
      lowStockAlertsEnabled: document.getElementById('lowStockAlertsEnabled').checked
    };

    try {
      await MediVaultApi.request('/api/settings/alerts', {
        method: 'PUT',
        body: JSON.stringify(payload)
      });
      showBanner('Alert preferences saved successfully.');
      MediVaultApi.showToast('Alert settings updated.');
    } catch (err) {
      showBanner(err.message, true);
    } finally {
      saveBtn.disabled = false;
      saveBtn.textContent = 'Save Preferences';
    }
  });

  await loadSettings();
})();
