# Authentication

## Overview

Authentication covers creating an account, logging in and staying logged in. A person can sign up with an email address and password, or use their Google account.

After login, the browser holds two secure cookies that JavaScript can't read. The server keeps no login session of its own: each request carries the cookie that shows who is asking.

What a logged-in person may do is a separate topic. See [roles and permissions](roles-docs.md).

## How it works

### Signing up with email and password

1. The person registers with their name, email address and a password.
2. They get an email with a verification link that is valid for 24 hours.
3. Opening the link verifies the account. They can now log in.

If the link has expired, registering again with the same address sends a new one.

### Logging in and staying logged in

Login sets two cookies:

| Cookie | Lasts | Purpose |
| --- | --- | --- |
| `access_token` | 15 minutes | Sent with every request to show who the person is |
| `refresh_token` | About 30 days | Used only to get a new access cookie |

```mermaid
sequenceDiagram
  participant B as Browser
  participant A as API
  B->>A: Request with the access cookie
  A-->>B: 401, the access cookie has expired
  B->>A: POST /auth/refresh
  A-->>B: Two new cookies
  B->>A: The same request again
```

With "remember me", the cookies stay after the browser is closed. Without it, closing the browser ends the login.

### Logging out

Logging out ends the login on **every** device. This browser is logged out at once. Other devices can continue for up to 15 minutes, until their access cookie expires.

### Signing in with Google

The browser opens the backend's Google address, the person agrees at Google, and the backend sends them back to the frontend with the cookies set. A Google account needs no email verification or password.

An account uses either a password or Google, never both. If the address already belongs to the other kind, the person is told which way to use.

### Forgotten password

The person enters their email address and gets a link that is valid for 24 hours. Setting a new password also logs them out on all devices.

The answer is always the same, whether or not the address has an account. This way nobody can use the form to find out who is registered.

## Rules and limits

- An email address can have only one account. Capital letters and spaces around the address don't matter.
- A password has at least 8 characters and is stored only as a hash.
- A person can't log in before verifying their email address.
- Verification and reset links work once. A newer link replaces the older one.
- Each refresh cookie works once, so a client must not send two refresh requests at the same time.
- A wrong password and an unknown address get the same answer.
- After 5 wrong passwords within 15 minutes, the account owner is notified and the event is added to the audit log of their workspaces. The account is not locked.

## Main endpoints

| Method and path | What it does |
| --- | --- |
| `POST /api/v1/auth/register` | Create an account and send the verification email |
| `POST /api/v1/auth/verify-email` | Verify the address with the token from the link |
| `POST /api/v1/auth/login` | Log in and set the cookies |
| `GET /api/v1/auth/me` | Get the logged-in person, or 401 |
| `POST /api/v1/auth/refresh` | Get new cookies |
| `POST /api/v1/auth/logout` | Log out on every device |
| `POST /api/v1/auth/forgot-password` | Send a reset link |
| `POST /api/v1/auth/reset-password` | Set a new password |
| `GET /oauth2/authorization/google` | Start Google sign-in (open it in the browser, not with `fetch`) |

Example: log in.

```http
POST /api/v1/auth/login
Content-Type: application/json

{
  "email": "ada@example.com",
  "password": "correct-horse",
  "rememberMe": true
}
```

A client in the browser must send every request with credentials (`credentials: "include"`), otherwise the cookies are not used.

All authentication endpoints and fields are in the [authentication reference](reference/api/authentication.md).

## Common errors

| Status | Code | Meaning |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | A field is missing or not valid, for example a password that is too short. |
| 401 | `AUTHENTICATION_ERROR` | Wrong email or password, or the person is not logged in. |
| 401 | `INVALID_TOKEN` | The link or refresh cookie is unknown, used or expired. |
| 403 | `ACCOUNT_NOT_ACTIVATED` | The password is correct, but the email address is not verified yet. |
| 409 | `PROVIDER_MISMATCH` | This account uses Google sign-in. |
| 409 | `CONFLICT` | An account with this email address already exists. |
| 503 | `SERVICE_UNAVAILABLE` | The verification email could not be sent. Nothing was saved, so the person can try again. |

Google sign-in returns to the frontend's login page with `?error=` instead: `USE_PASSWORD_LOGIN` (the address has a password account), `EMAIL_NOT_VERIFIED`, `EMAIL_MISSING`, `access_denied` (the person cancelled) or `OAUTH2_FAILED`.

## For developers

- **Where the rules are:** [AuthService](../src/main/java/team/sprintory_backend/security/auth/services/AuthService.java) for accounts and logins, [SecurityConfig](../src/main/java/team/sprintory_backend/security/config/SecurityConfig.java) for the setup.
- **On each request,** [JwtAuthenticationFilter](../src/main/java/team/sprintory_backend/security/jwt/JwtAuthenticationFilter.java) reads the access cookie and loads the user. An invalid cookie counts as not logged in.
- **Tokens:** the access token is a signed JWT and can't be cancelled before it expires. Refresh and link tokens are random values stored only as hashes ([RefreshTokenService](../src/main/java/team/sprintory_backend/security/auth/services/RefreshTokenService.java), [OneTimeTokenService](../src/main/java/team/sprintory_backend/security/auth/services/OneTimeTokenService.java)).
- **CSRF:** Spring's CSRF protection is switched off, and the `SameSite=Lax` cookies take its place. Don't change them to `SameSite=None` without switching CSRF protection on again, and never change data in a `GET` request.
- **Order of checks at login:** the password is checked before the account's status, so a wrong password never reveals that an unverified account exists.
- **Google:** [AppOidcUserService](../src/main/java/team/sprintory_backend/security/oauth2/AppOidcUserService.java) finds or creates the account. The sign-in state is kept in a short-lived cookie ([CookieAuthorizationRequestRepository](../src/main/java/team/sprintory_backend/security/oauth2/CookieAuthorizationRequestRepository.java)), because there is no server session.
- **Wrong passwords** are counted in memory by [LoginFailureTracker](../src/main/java/team/sprintory_backend/security/auth/services/LoginFailureTracker.java), so a restart clears the count.
- **In production** the cookies must be secure (`COOKIE_SECURE=true`), and the frontend and API must share one main domain. See [deployment](deployment.md).
- **Fields and settings:** see the [security DTOs](reference/dto/security.md) and the [configuration reference](reference/configuration.md).

**Related guides:** [Roles and permissions](roles-docs.md) · [Workspaces](workspaces-docs.md) · [Email](email-service.md) · [API conventions](api-conventions.md) · [Development setup](development.md)
