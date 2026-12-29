# Live order management

The React console now requires a previously provisioned ADMIN account. The backend
verifies the role on every admin order operation; there is no public administrator
signup. Run the backend on port 8083 and the React dashboard on port 3000.
For deployments set REACT_APP_API_BASE_URL to the backend URL including /api,
and configure the backend CORS_ALLOWED_ORIGINS with the dashboard's actual origin.

Orders always use the live authenticated API. The token is retained in sessionStorage
until sign-out or session expiry. Product and user modules retain their existing
demonstration data and are labeled accordingly. No real product/user mutation
is implied by those demo screens.

Order status follows pending → processing → shipped → delivered, without shortcuts
or reversals. Confirm each update; the backend validates the previous status under
a row lock. Payment is separate: no online payment is collected or recorded.
Apply backend migrations 001 and 002 before deployment to an existing database.
