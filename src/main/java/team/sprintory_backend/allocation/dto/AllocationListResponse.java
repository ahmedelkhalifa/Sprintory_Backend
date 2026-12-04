package team.sprintory_backend.allocation.dto;

import team.sprintory_backend.common.dto.UserRef;

import java.time.LocalDate;
import java.util.List;

/**
 * The Allocations page (docs/allocations-docs.md §3.1): one row per member who can be allocated,
 * or only the caller's row for {@link AllocationScope#OWN}.
 *
 * @param today the server's date, which {@code current} is based on
 */
public record AllocationListResponse(AllocationScope scope, boolean canManage, LocalDate today,
                                     List<Person> people) {

    /**
     * @param current     the project allocation running today, or null
     * @param allocations every live allocation of the person in the project, both kinds
     */
    public record Person(UserRef user, AllocationResponse current, List<AllocationResponse> allocations) {
    }
}
