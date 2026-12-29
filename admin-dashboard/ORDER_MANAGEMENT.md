# Live order management

The React console now requires a previously provisioned ADMIN account. The backend
verifies the role on every admin order operation; there is no public administrator
signup. Run the backend on port 8083 and the React dashboard on port 3000.
For deployments set REACT_APP_API_BASE_URL to the backend URL including /api,
and configure the backend CORS_ALLOWED_ORIGINS with the dashboard's actual origin.

Orders, products and user accounts now use the live authenticated API. The token is retained in sessionStorage until sign-out or session expiry. No mock fallback remains. Product version checks prevent stale stock overwrites; linked products cannot be deleted. User passwords are hashed, administrators are protected, and blocking preserves account history while invalidating prior sessions. Updating an account requires signing in again.

Order status follows pending → processing → shipped → delivered, without shortcuts
or reversals. Confirm each update; the backend validates the previous status under
a row lock. Payment is separate: no online payment is collected or recorded.
Apply backend unapplied migrations 001 through 003 before deployment to an existing database.

Permanent user deletion is disabled to prevent loss of linked order and auction history. Use Block/Unblock. Ensure the duplicate-username precheck in migration 003 passes before upgrading. Old JWTs are invalidated; sign in again.