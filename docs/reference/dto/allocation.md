# allocation — DTO and enum reference

Declarations from source, including nested DTOs and public domain enums. Java types are not JSON schemas; constraints/defaults apply through validation, constructors, controller binding and service checks. Nullable wrapper fields are not necessarily optional. Serialization annotations are shown when declared. Check linked source and local Swagger for actual wire shapes. Internal persistence rows are not public API contracts.

## AllocationListResponse

Record — [team.sprintory_backend.allocation.dto.AllocationListResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationListResponse.java#L14).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `scope` | `AllocationScope` | — |
| `canManage` | `boolean` | — |
| `today` | `LocalDate` | — |
| `people` | `List<Person>` | — |

## AllocationListResponse.Person

Record — [team.sprintory_backend.allocation.dto.AllocationListResponse.Person](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationListResponse.java#L21).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `user` | `UserRef` | — |
| `current` | `AllocationResponse` | — |
| `allocations` | `List<AllocationResponse>` | — |

## AllocationLoadResponse

Record — [team.sprintory_backend.allocation.dto.AllocationLoadResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationLoadResponse.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `startDate` | `LocalDate` | — |
| `endDate` | `LocalDate` | — |
| `peakDate` | `LocalDate` | — |
| `thisProject` | `int` | — |
| `otherProjects` | `int` | — |
| `total` | `int` | — |
| `warnings` | `List<AllocationWarning>` | — |

## AllocationRequest

Record — [team.sprintory_backend.allocation.dto.AllocationRequest](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationRequest.java#L16).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | `@NotNull` |
| `taskId` | `Long` | — |
| `percent` | `Integer` | `@NotNull @Min(1) @Max(100)` |
| `startDate` | `LocalDate` | `@NotNull` |
| `endDate` | `LocalDate` | — |
| `note` | `String` | `@Size(max = Allocation.NOTE_MAX)` |

Constructor handling: [line 24](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationRequest.java#L24).

## AllocationResponse

Record — [team.sprintory_backend.allocation.dto.AllocationResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationResponse.java#L10).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `projectId` | `Long` | — |
| `user` | `UserRef` | — |
| `task` | `TaskRef` | — |
| `percent` | `int` | — |
| `startDate` | `LocalDate` | — |
| `endDate` | `LocalDate` | — |
| `note` | `String` | — |

## AllocationResponse.TaskRef

Record — [team.sprintory_backend.allocation.dto.AllocationResponse.TaskRef](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationResponse.java#L13).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `id` | `Long` | — |
| `key` | `String` | — |
| `title` | `String` | — |

## AllocationSaveResponse

Record — [team.sprintory_backend.allocation.dto.AllocationSaveResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationSaveResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `allocation` | `AllocationResponse` | — |
| `warnings` | `List<AllocationWarning>` | — |

## AllocationScope

Enum — [team.sprintory_backend.allocation.dto.AllocationScope](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationScope.java#L4).

Values: `ALL`, `OWN`.

## AllocationUpdateRequest

Record — [team.sprintory_backend.allocation.dto.AllocationUpdateRequest](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationUpdateRequest.java#L15).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `percent` | `Integer` | `@NotNull @Min(1) @Max(100)` |
| `startDate` | `LocalDate` | `@NotNull` |
| `endDate` | `LocalDate` | — |
| `note` | `String` | `@Size(max = Allocation.NOTE_MAX)` |

Constructor handling: [line 21](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationUpdateRequest.java#L21).

## AllocationWarning

Record — [team.sprintory_backend.allocation.dto.AllocationWarning](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationWarning.java#L12).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `code` | `Code` | — |
| `date` | `LocalDate` | — |
| `taskTotal` | `int` | — |
| `projectPercent` | `int` | — |

## AllocationWarning.Code

Enum — [team.sprintory_backend.allocation.dto.AllocationWarning.Code](../../../src/main/java/team/sprintory_backend/allocation/dto/AllocationWarning.java#L14).

Values: `NO_PROJECT_ALLOCATION`, `EXCEEDS_PROJECT_ALLOCATION`.

## TaskAllocationsResponse

Record — [team.sprintory_backend.allocation.dto.TaskAllocationsResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/TaskAllocationsResponse.java#L6).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `scope` | `AllocationScope` | — |
| `canManage` | `boolean` | — |
| `allocations` | `List<AllocationResponse>` | — |

## TeamCapacitySummaryResponse

Record — [team.sprintory_backend.allocation.dto.TeamCapacitySummaryResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/TeamCapacitySummaryResponse.java#L13).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `scope` | `AllocationScope` | — |
| `canManage` | `boolean` | — |
| `weekStart` | `LocalDate` | — |
| `weekEnd` | `LocalDate` | — |
| `allocatedThisWeek` | `Integer` | — |
| `myAllocationThisWeek` | `Integer` | — |
| `workloadScope` | `AllocationScope` | — |
| `overallocatedCount` | `Integer` | — |
| `topLoadedThisWeek` | `List<WorkloadResponse.PersonPeak>` | — |
| `myPeakNext8Weeks` | `WorkloadResponse.OwnPeak` | — |

## WorkloadResponse

Record — [team.sprintory_backend.allocation.dto.WorkloadResponse](../../../src/main/java/team/sprintory_backend/allocation/dto/WorkloadResponse.java#L7).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `scope` | `AllocationScope` | — |
| `canManage` | `boolean` | — |
| `today` | `LocalDate` | — |
| `granularity` | `String` | — |
| `from` | `LocalDate` | — |
| `to` | `LocalDate` | — |
| `people` | `List<Person>` | — |
| `warnings` | `List<Warning>` | — |

## WorkloadResponse.Bucket

Record — [team.sprintory_backend.allocation.dto.WorkloadResponse.Bucket](../../../src/main/java/team/sprintory_backend/allocation/dto/WorkloadResponse.java#L20).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `start` | `LocalDate` | — |
| `end` | `LocalDate` | — |
| `thisProject` | `int` | — |
| `otherProjects` | `int` | — |
| `total` | `int` | — |
| `level` | `Level` | — |
| `peakDates` | `List<LocalDate>` | — |

## WorkloadResponse.Level

Enum — [team.sprintory_backend.allocation.dto.WorkloadResponse.Level](../../../src/main/java/team/sprintory_backend/allocation/dto/WorkloadResponse.java#L10).

Values: `NOT_ALLOCATED`, `NORMAL`, `NEAR_FULL`, `OVERALLOCATED`.

## WorkloadResponse.OwnPeak

Record — [team.sprintory_backend.allocation.dto.WorkloadResponse.OwnPeak](../../../src/main/java/team/sprintory_backend/allocation/dto/WorkloadResponse.java#L25).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `total` | `int` | — |
| `level` | `Level` | — |

## WorkloadResponse.Person

Record — [team.sprintory_backend.allocation.dto.WorkloadResponse.Person](../../../src/main/java/team/sprintory_backend/allocation/dto/WorkloadResponse.java#L22).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `name` | `String` | — |
| `openTasks` | `long` | — |
| `buckets` | `List<Bucket>` | — |

## WorkloadResponse.PersonPeak

Record — [team.sprintory_backend.allocation.dto.WorkloadResponse.PersonPeak](../../../src/main/java/team/sprintory_backend/allocation/dto/WorkloadResponse.java#L24).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `name` | `String` | — |
| `total` | `int` | — |
| `level` | `Level` | — |

## WorkloadResponse.Warning

Record — [team.sprintory_backend.allocation.dto.WorkloadResponse.Warning](../../../src/main/java/team/sprintory_backend/allocation/dto/WorkloadResponse.java#L23).

| Field | Java type | Declared annotations |
| --- | --- | --- |
| `userId` | `Long` | — |
| `from` | `LocalDate` | — |
| `to` | `LocalDate` | — |
| `peak` | `int` | — |
