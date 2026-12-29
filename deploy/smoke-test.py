"""Local or CI smoke test against a fresh disposable Compose deployment."""
import json
import os
import time
import urllib.error
import urllib.request
import uuid

customer = "http://127.0.0.1:" + os.getenv("CUSTOMER_PORT", "8080")
admin = "http://127.0.0.1:" + os.getenv("ADMIN_PORT", "8081")

def request(base, path, body=None, token=None):
    headers = {"Accept": "application/json"}
    if body is not None:
        headers["Content-Type"] = "application/json"
        headers["Origin"] = base
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(base+path,
        data=json.dumps(body).encode() if body is not None else None, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=5) as response:
            return response.status, response.read(), response.headers
    except urllib.error.HTTPError as exc:
        return exc.code, exc.read(), exc.headers

def health(base):
    for _ in range(90):
        try:
            status, body, _ = request(base, "/api/health")
            if status == 200 and json.loads(body) == {"status": "UP"}:
                return
        except (OSError, ValueError):
            pass
        time.sleep(2)
    raise AssertionError("Database-backed health endpoint failed to become ready")

def check(status, expected):
    assert status == expected, (status, expected)

health(customer)
health(admin)
status, body, headers = request(customer, "/login.html")
check(status, 200)
assert b"js/api-config.js" in body and headers["X-Content-Type-Options"] == "nosniff"
check(request(customer,"/login.jsp")[0], 404)
check(request(customer,"/tests/api-config.test.cjs")[0], 404)
status, body, _ = request(admin, "/orders")
check(status, 200)
assert b'id="root"' in body
status, body, _ = request(customer, "/api/products")
check(status, 200)
assert isinstance(json.loads(body), list)
check(request(customer, "/api/account/me")[0], 403)
username = "smoke-" + uuid.uuid4().hex
credentials = {"username":username, "password":"ci-smoke-only-" + uuid.uuid4().hex}
status, _, _ = request(customer, "/api/signup", dict(credentials, email=username+"@example.invalid",role="ADMIN"))
check(status, 201)
status, body, headers = request(customer, "/api/login", credentials)
check(status, 200)
assert "no-store" in headers["Cache-Control"]
jwt = json.loads(body)["jwt"]
status, body, _ = request(customer, "/api/account/me", token=jwt)
check(status, 200)
assert json.loads(body)["role"] == "BUYER"
check(request(admin, "/api/users", token=jwt)[0], 403)
check(request(customer, "/api/orders/me", token=jwt)[0], 200)
# The gateway throttles repeated auth requests without trusting spoofable forwarding headers.
limited = False
for _ in range(40):
    status, _, _ = request(customer, "/api/login", {"username":username,"password":"wrong-secret"})
    if status == 429:
        limited = True
        break
    check(status, 400)
assert limited, "Expected gateway rate limit"
print("PASS: real MySQL baseline + validate startup, customer/admin gateway, signup/login, buyer role isolation, order history and auth throttling.")
