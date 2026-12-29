const {test} = require('node:test');
const assert = require('node:assert/strict');
const vm = require('node:vm');
const fs = require('node:fs');
const source = fs.readFileSync(require('node:path').join(__dirname,'../js/api-config.js'),'utf8');
function base(url, override) {
  const window = {location:new URL(url), AGRIGRO_API_BASE_URL:override};
  vm.runInNewContext(source,{window,URL});
  return window.AGRIGRO_API_BASE_URL;
}
test('deployed browser uses same-origin gateway', () => {
  assert.equal(base('https://shop.example.invalid/login.html'), 'https://shop.example.invalid');
  assert.equal(base('http://127.0.0.1:8080/signup.html'), 'http://127.0.0.1:8080');
});
test('local development and explicit HTTPS origins remain supported', () => {
  assert.equal(base('http://localhost:5500/login.html'), 'http://localhost:8083');
  assert.equal(base('https://shop.example.invalid/login.html','https://api.example.invalid/'), 'https://api.example.invalid');
});
test('unsafe override falls back to trusted same origin', () => {
  assert.equal(base('https://shop.example.invalid/login.html','javascript:alert(1)'), 'https://shop.example.invalid');
  assert.equal(base('https://shop.example.invalid/login.html','http://untrusted.example.invalid'), 'https://shop.example.invalid');
  assert.equal(base('https://shop.example.invalid/login.html','https://api.example.invalid/more'), 'https://shop.example.invalid');
});
