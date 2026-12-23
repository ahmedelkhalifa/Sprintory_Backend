# user — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## Provider

Enum — [team.sprintory_backend.user.models.Provider](../../../src/main/java/team/sprintory_backend/user/models/Provider.java#L3).

Values: `LOCAL`, `GOOGLE`.

## Role

Enum — [team.sprintory_backend.user.models.Role](../../../src/main/java/team/sprintory_backend/user/models/Role.java#L3).

Values: `WORKSPACE_MEMBER`, `WORKSPACE_ADMIN`.
