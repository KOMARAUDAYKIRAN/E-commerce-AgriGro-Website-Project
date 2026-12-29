(function () {
  const menu = document.getElementById('market-menu-toggle');
  const links = document.getElementById('navbarNav');
  const auth = document.getElementById('authButton');
  function setOpen(open) {
    links.classList.toggle('is-open', open);
    menu.setAttribute('aria-expanded', String(open));
  }
  menu.addEventListener('click', () => setOpen(menu.getAttribute('aria-expanded') !== 'true'));
  links.addEventListener('click', event => { if (event.target.closest('a')) setOpen(false); });
  document.addEventListener('keydown', event => {
    if (event.key === 'Escape' && menu.getAttribute('aria-expanded') === 'true') {
      setOpen(false);
      menu.focus();
    }
  });
  function update() {
    const signedIn = Boolean(localStorage.getItem('jwt') && localStorage.getItem('userId'));
    auth.textContent = signedIn ? 'Sign out' : 'Sign in / Register';
  }
  auth.addEventListener('click', event => {
    if (!localStorage.getItem('jwt') || !localStorage.getItem('userId')) return;
    event.preventDefault();
    ['userId','jwt','username','userEmail','authToken'].forEach(key => localStorage.removeItem(key));
    update();
  });
  window.addEventListener('pageshow', update);
  window.addEventListener('storage', update);
  update();
})();
