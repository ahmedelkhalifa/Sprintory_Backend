# security — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## AuthUserResponse

Record — [team.sprintory_backend.security.auth.dto.AuthUserResponse](../../../src/main/java/team/sprintory_backend/security/auth/dto/AuthUserResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `firstName` | `String` | — |
| `lastName` | `String` | — |
| `email` | `String` | — |

## ForgotPasswordRequest

Record — [team.sprintory_backend.security.auth.dto.ForgotPasswordRequest](../../../src/main/java/team/sprintory_backend/security/auth/dto/ForgotPasswordRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `email` | `String` | `@NotBlank @Email` |

## LoginRequest

Record — [team.sprintory_backend.security.auth.dto.LoginRequest](../../../src/main/java/team/sprintory_backend/security/auth/dto/LoginRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `email` | `String` | `@NotBlank @Email` |
| `password` | `String` | `@NotBlank` |
| `rememberMe` | `Boolean` | — |

Constructor handling: [line 13](../../../src/main/java/team/sprintory_backend/security/auth/dto/LoginRequest.java#L13).

## MessageResponse

Record — [team.sprintory_backend.security.auth.dto.MessageResponse](../../../src/main/java/team/sprintory_backend/security/auth/dto/MessageResponse.java#L3).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `message` | `String` | — |

## RegisterRequest

Record — [team.sprintory_backend.security.auth.dto.RegisterRequest](../../../src/main/java/team/sprintory_backend/security/auth/dto/RegisterRequest.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `firstName` | `String` | `@NotBlank` |
| `lastName` | `String` | `@NotBlank` |
| `email` | `String` | `@NotBlank @Email` |
| `password` | `String` | `@NotBlank @Size(min = 8)` |

## ResetPasswordRequest

Record — [team.sprintory_backend.security.auth.dto.ResetPasswordRequest](../../../src/main/java/team/sprintory_backend/security/auth/dto/ResetPasswordRequest.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `token` | `String` | `@NotBlank` |
| `newPassword` | `String` | `@NotBlank @Size(min = 8)` |

## VerifyEmailRequest

Record — [team.sprintory_backend.security.auth.dto.VerifyEmailRequest](../../../src/main/java/team/sprintory_backend/security/auth/dto/VerifyEmailRequest.java#L5).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `token` | `String` | `@NotBlank` |

## OneTimeTokenPurpose

Enum — [team.sprintory_backend.security.auth.models.OneTimeTokenPurpose](../../../src/main/java/team/sprintory_backend/security/auth/models/OneTimeTokenPurpose.java#L4).

Values: `VERIFY_EMAIL`, `RESET_PASSWORD`.
