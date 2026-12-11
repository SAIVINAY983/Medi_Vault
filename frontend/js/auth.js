/**
 * Handles Login and Registration forms with password visibility toggle and feedback.
 */
(() => {
  if (MediVaultApi.getToken()) {
    window.location.href = 'dashboard.html';
    return;
  }

  document.querySelectorAll('[data-toggle-password]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const input = document.getElementById(btn.dataset.togglePassword);
      if (!input) return;
      input.type = input.type === 'password' ? 'text' : 'password';
    });
  });

  const alertBox = document.getElementById('authAlert');
  const successBox = document.getElementById('authSuccess');
  const submitBtn = document.getElementById('submitBtn');

  function showError(message) {
    if (successBox) successBox.classList.add('hidden');
    alertBox.textContent = message;
    alertBox.classList.remove('hidden');
  }

  function showSuccess(message) {
    alertBox.classList.add('hidden');
    if (successBox) {
      successBox.textContent = message;
      successBox.classList.remove('hidden');
    }
  }

  const loginForm = document.getElementById('loginForm');
  if (loginForm) {
    loginForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      alertBox.classList.add('hidden');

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
        showSuccess('Signed in! Redirecting to dashboard...');
        window.location.href = 'dashboard.html';
      } catch (err) {
        showError(err.message);
        submitBtn.disabled = false;
        submitBtn.textContent = 'Sign In';
      }
    });
  }

  const registerForm = document.getElementById('registerForm');
  if (registerForm) {
    registerForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      alertBox.classList.add('hidden');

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
        showSuccess('Account created! Redirecting to dashboard...');
        window.location.href = 'dashboard.html';
      } catch (err) {
        showError(err.message);
        submitBtn.disabled = false;
        submitBtn.textContent = 'Create Account';
      }
    });
  }
})();
