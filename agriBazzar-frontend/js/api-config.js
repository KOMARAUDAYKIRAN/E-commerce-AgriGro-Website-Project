// Default to the same origin in deployed builds; keep supported local development servers.
(function () {
  const local = ['localhost', '127.0.0.1', '[::1]'].includes(window.location.hostname);
  const dev = local && ['3000', '5500', '63342'].includes(window.location.port);
  const defaultBase = dev || window.location.protocol === 'file:' ? 'http://localhost:8083' : window.location.origin;
  const candidate = window.AGRIGRO_API_BASE_URL || defaultBase;
  try {
    const parsed = new URL(candidate);
    const loopback = ['localhost', '127.0.0.1', '[::1]'].includes(parsed.hostname);
    if ((parsed.protocol === 'https:' || (parsed.protocol === 'http:' && loopback))
        && !parsed.username && !parsed.password && parsed.pathname === '/' && !parsed.search && !parsed.hash) {
      window.AGRIGRO_API_BASE_URL = parsed.origin;
      return;
    }
  } catch (_) { /* Fail closed; never attach a JWT to an invalid origin. */ }
  window.AGRIGRO_API_BASE_URL = window.location.protocol === 'file:' ? 'http://localhost:8083' : window.location.origin;
})();
