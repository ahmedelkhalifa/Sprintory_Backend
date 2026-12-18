package team.sprintory_backend.ai.agent.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import team.sprintory_backend.ai.agent.models.AiProposal;

import java.util.UUID;

public interface AiProposalRepository extends JpaRepository<AiProposal, UUID> {
}
