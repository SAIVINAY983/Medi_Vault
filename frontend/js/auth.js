/**
 * Handles Login and Registration forms.
 */
(() => {
  // Redirect already authenticated users
  if (MediVaultApi.getToken()) {
    window.location.href = 'dashboard.html';
    return;
  }

  const alertBox = document.getElementById('authAlert');
  const submitBtn = document.getElementById('submitBtn');

  function showError(message) {
    alertBox.textContent = message;
    alertBox.classList.remove('hidden');
  }

  function clearError() {
    alertBox.textContent = '';
    alertBox.classList.add('hidden');
  }

  const loginForm = document.getElementById('loginForm');
  if (loginForm) {
    loginForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      clearError();

      const email = document.getElementById('email').value.trim();
      const password = document.getElementById('password').value;

      if (!email || !password) {
        showError('Please enter both email and password.');
        return;
      }

      submitBtn.disabled = true;
      submitBtn.textContent = 'Signing in...';
      try {
        const res = await MediVaultApi.request('/api/auth/login', {
          method: 'POST',
          skipAuthRedirect: true,
          body: JSON.stringify({ email, password })
        });
        MediVaultApi.setSession(res.token, res.user);
        window.location.href = 'dashboard.html';
      } catch (err) {
        showError(err.message);
      } finally {
        submitBtn.disabled = false;
        submitBtn.textContent = 'Sign In';
      }
    });
  }

  const registerForm = document.getElementById('registerForm');
  if (registerForm) {
    registerForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      clearError();

      const fullName = document.getElementById('fullName').value.trim();
      const householdName = document.getElementById('householdName').value.trim();
      const email = document.getElementById('email').value.trim();
      const password = document.getElementById('password').value;

      if (!fullName || !email || !password) {
        showError('Please fill in all required fields.');
        return;
      }
      if (password.length < 6) {
        showError('Password must be at least 6 characters long.');
        return;
      }

      submitBtn.disabled = true;
      submitBtn.textContent = 'Creating account...';
      try {
        const res = await MediVaultApi.request('/api/auth/register', {
          method: 'POST',
          skipAuthRedirect: true,
          body: JSON.stringify({ fullName, householdName, email, password })
        });
        MediVaultApi.setSession(res.token, res.user);
        window.location.href = 'dashboard.html';
      } catch (err) {
        showError(err.message);
      } finally {
        submitBtn.disabled = false;
        submitBtn.textContent = 'Create Account';
      }
    });
  }
})();
