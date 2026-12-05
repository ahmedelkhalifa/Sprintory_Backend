package team.sprintory_backend.allocation.dto;

import java.util.List;

/** The answer to a create or an edit: the saved allocation and its task-share warnings (§4.2). */
public record AllocationSaveResponse(AllocationResponse allocation, List<AllocationWarning> warnings) {
}
