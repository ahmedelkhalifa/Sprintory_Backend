# Authentication — REST reference

8 controller operations. Routes and parameter declarations come from the Java source at the documented revision. See [API conventions](../../api-conventions.md) for auth, errors and paging; the service-layer checks can further restrict values and access.

| Method | Route | Operation | Declared success |
| --- | --- | --- | --- |
| POST | `/api/v1/auth/register` | [Create an account and send the verification email](#operation-1) | 201 |
| POST | `/api/v1/auth/login` | [Log in and set the auth cookies](#operation-2) | see handler |
| POST | `/api/v1/auth/refresh` | [Renew the auth cookies with the refresh cookie](#operation-3) | see handler |
| POST | `/api/v1/auth/logout` | [Log out on every device](#operation-4) | 204 |
| GET | `/api/v1/auth/me` | [Get the logged-in user (401 when not logged in)](#operation-5) | 200 |
| POST | `/api/v1/auth/forgot-password` | [Send a password reset link](#operation-6) | 202 |
| POST | `/api/v1/auth/reset-password` | [Set a new password with the emailed token](#operation-7) | 204 |
| POST | `/api/v1/auth/verify-email` | [Verify an email with the emailed token](#operation-8) | 204 |

## Operation 1

**POST `/api/v1/auth/register`** — Create an account and send the verification email.

Handler: [AuthController.register](../../../src/main/java/team/sprintory_backend/security/auth/controllers/AuthController.java#L49). Return declaration: `ResponseEntity<AuthUserResponse>` — [AuthUserResponse](../../../src/main/java/team/sprintory_backend/security/auth/dto/AuthUserResponse.java#L6). Success status: 201 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `request` | `RegisterRequest` — [RegisterRequest](../../../src/main/java/team/sprintory_backend/security/auth/dto/RegisterRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [AuthService.register](../../../src/main/java/team/sprintory_backend/security/auth/services/AuthService.java#L70).

## Operation 2

**POST `/api/v1/auth/login`** — Log in and set the auth cookies.

Handler: [AuthController.login](../../../src/main/java/team/sprintory_backend/security/auth/controllers/AuthController.java#L56). Return declaration: `ResponseEntity<AuthUserResponse>` — [AuthUserResponse](../../../src/main/java/team/sprintory_backend/security/auth/dto/AuthUserResponse.java#L6). Success status: see handler (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `request` | `LoginRequest` — [LoginRequest](../../../src/main/java/team/sprintory_backend/security/auth/dto/LoginRequest.java#L7) `@Valid @RequestBody` |

Direct domain delegate(s): [AuthService.login](../../../src/main/java/team/sprintory_backend/security/auth/services/AuthService.java#L107).

## Operation 3

**POST `/api/v1/auth/refresh`** — Renew the auth cookies with the refresh cookie.

Handler: [AuthController.refresh](../../../src/main/java/team/sprintory_backend/security/auth/controllers/AuthController.java#L62). Return declaration: `ResponseEntity<AuthUserResponse>` — [AuthUserResponse](../../../src/main/java/team/sprintory_backend/security/auth/dto/AuthUserResponse.java#L6). Success status: see handler (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `refreshToken` | `String` `@CookieValue(name = AuthCookieFactory.REFRESH_COOKIE, required = false)` |

Direct domain delegate(s): [AuthService.refresh](../../../src/main/java/team/sprintory_backend/security/auth/services/AuthService.java#L144).

## Operation 4

**POST `/api/v1/auth/logout`** — Log out on every device.

Handler: [AuthController.logout](../../../src/main/java/team/sprintory_backend/security/auth/controllers/AuthController.java#L72). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `refreshToken` | `String` `@CookieValue(name = AuthCookieFactory.REFRESH_COOKIE, required = false)` |

Direct domain delegate(s): [AuthService.logout](../../../src/main/java/team/sprintory_backend/security/auth/services/AuthService.java#L155).

## Operation 5

**GET `/api/v1/auth/me`** — Get the logged-in user (401 when not logged in).

Handler: [AuthController.me](../../../src/main/java/team/sprintory_backend/security/auth/controllers/AuthController.java#L87). Return declaration: `ResponseEntity<?>`. Success status: 200 (explicit code/annotation, or default response for plain DTO).

No client-bound method parameters other than the route or authentication context.

## Operation 6

**POST `/api/v1/auth/forgot-password`** — Send a password reset link.

Handler: [AuthController.forgotPassword](../../../src/main/java/team/sprintory_backend/security/auth/controllers/AuthController.java#L100). Return declaration: `ResponseEntity<MessageResponse>` — [MessageResponse](../../../src/main/java/team/sprintory_backend/security/auth/dto/MessageResponse.java#L3). Success status: 202 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `request` | `ForgotPasswordRequest` — [ForgotPasswordRequest](../../../src/main/java/team/sprintory_backend/security/auth/dto/ForgotPasswordRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [AuthService.forgotPassword](../../../src/main/java/team/sprintory_backend/security/auth/services/AuthService.java#L164).

## Operation 7

**POST `/api/v1/auth/reset-password`** — Set a new password with the emailed token.

Handler: [AuthController.resetPassword](../../../src/main/java/team/sprintory_backend/security/auth/controllers/AuthController.java#L110). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `request` | `ResetPasswordRequest` — [ResetPasswordRequest](../../../src/main/java/team/sprintory_backend/security/auth/dto/ResetPasswordRequest.java#L6) `@Valid @RequestBody` |

Direct domain delegate(s): [AuthService.resetPassword](../../../src/main/java/team/sprintory_backend/security/auth/services/AuthService.java#L172).

## Operation 8

**POST `/api/v1/auth/verify-email`** — Verify an email with the emailed token.

Handler: [AuthController.verifyEmail](../../../src/main/java/team/sprintory_backend/security/auth/controllers/AuthController.java#L117). Return declaration: `ResponseEntity<Void>`. Success status: 204 (explicit code/annotation, or default response for plain DTO).

| Parameter | Declaration / binding |
| --- | --- |
| `request` | `VerifyEmailRequest` — [VerifyEmailRequest](../../../src/main/java/team/sprintory_backend/security/auth/dto/VerifyEmailRequest.java#L5) `@Valid @RequestBody` |

Direct domain delegate(s): [AuthService.verifyEmail](../../../src/main/java/team/sprintory_backend/security/auth/services/AuthService.java#L94).
