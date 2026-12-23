# Authentication and account security

## Account and session flow
The backend is stateless at the HTTP security layer. An email and password registration stores a BCrypt hash, creates an unverified local account, and sends a one-time email link. A mail failure during registration rolls the transaction back. A verified account can log in; disabled accounts and incorrect credentials must not leak membership or email existence. Forgot-password returns the same accepted message whether an account exists or not; a mail failure is handled without revealing the address.

- Access cookie: **access_token**, HttpOnly, SameSite=Lax, access JWT (HMAC; signing algorithm selected by JJWT from the key length), path /, 15 minutes by default. JwtAuthenticationFilter resolves the user and checks account status. Purpose-limited tokens cannot authenticate ordinary REST.
- Refresh cookie: **refresh_token**, HttpOnly, SameSite=Lax, path /api/v1/auth, about 30 days by default. A random opaque value is hashed in the database; refresh rotates it. Remember-me controls persistent versus session cookies; logout revokes the owner's refresh tokens and clears both cookies. Access JWTs are not individually revoked.
- Verification/reset links contain opaque hashed single-use tokens: 24 hours by default, purpose-specific. Reset revokes refresh sessions. Use the frontend paths configured in application.properties.
- Google OIDC starts at /oauth2/authorization/google and returns to /login/oauth2/code/google. Authorization state is cookie-backed, not an HTTP session. The success/failure handlers redirect to the frontend, never place the access/refresh tokens in the URL, and do not silently link a local password account to Google.
- LoginFailureTracker counts five wrong passwords within 15 minutes for an existing verified LOCAL account, emits an audit/owner event and resets the burst. Successful login clears the count. It is in-memory repeated-failure detection, not an account lockout or a general request-rate limiter.

## Client sequence
1. POST /api/v1/auth/register with the validated RegisterRequest; follow the email link and POST /api/v1/auth/verify-email.
2. POST /api/v1/auth/login with email, password and optional rememberMe; keep credentials enabled for cross-origin browser requests.
3. GET /api/v1/auth/me checks the login state; it returns 401 when no authenticated principal exists.
4. On token expiration POST /api/v1/auth/refresh. Retry the original request once if refresh succeeds, otherwise return to login. POST /api/v1/auth/logout clears session cookies.

The auth filter permits the auth route family (me explicitly checks its principal). Secure cookies in production, exact frontend origin in CORS, same-site frontend/API under the same registrable domain. CSRF is disabled; changing cookie site policy requires reviewing CSRF protection. Never log tokens or credentials. Test account enumeration, invalid/expired/reused tokens, disabled accounts, and real mail delivery in a safe environment.

## Implementation reference

- REST: [Authentication](reference/api/authentication.md).
- [security DTOs and enums](reference/dto/security.md).
- [SecurityConfig](../src/main/java/team/sprintory_backend/security/config/SecurityConfig.java).
- [AuthService](../src/main/java/team/sprintory_backend/security/auth/services/AuthService.java).
- [AuthCookieFactory](../src/main/java/team/sprintory_backend/security/auth/AuthCookieFactory.java).
- [JwtService](../src/main/java/team/sprintory_backend/security/jwt/JwtService.java).
- [JwtAuthenticationFilter](../src/main/java/team/sprintory_backend/security/jwt/JwtAuthenticationFilter.java).
- [RefreshTokenService](../src/main/java/team/sprintory_backend/security/auth/services/RefreshTokenService.java).
- [OneTimeTokenService](../src/main/java/team/sprintory_backend/security/auth/services/OneTimeTokenService.java).
- [AppOidcUserService](../src/main/java/team/sprintory_backend/security/oauth2/AppOidcUserService.java).
- [CookieAuthorizationRequestRepository](../src/main/java/team/sprintory_backend/security/oauth2/CookieAuthorizationRequestRepository.java).
- [LoginFailureTracker](../src/main/java/team/sprintory_backend/security/auth/services/LoginFailureTracker.java).
- Related: [api-conventions](api-conventions.md), [email-service](email-service.md), [development](development.md), [roles-docs](roles-docs.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
