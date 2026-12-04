package team.sprintory_backend.allocation.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.allocation.models.Allocation;

/**
 * Every JPA query here sees live allocations only ({@code @SQLRestriction} on {@link Allocation}).
 * It does not hide allocations of soft-deleted tasks: queries that should ignore them (lists,
 * totals, warnings) filter {@code task.deletedAt} themselves.
 */
@Repository
public interface AllocationRepository extends JpaRepository<Allocation, Long> {
}
