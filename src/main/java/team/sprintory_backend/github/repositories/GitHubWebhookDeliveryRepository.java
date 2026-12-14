package team.sprintory_backend.github.repositories;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import team.sprintory_backend.github.models.DeliveryStatus;
import team.sprintory_backend.github.models.GitHubWebhookDelivery;

import java.time.Instant;
import java.util.List;

public interface GitHubWebhookDeliveryRepository extends JpaRepository<GitHubWebhookDelivery, Long> {

    /**
     * Stores a delivery as PENDING, or does nothing when its {@code X-GitHub-Delivery} id is already
     * stored (a redelivery). One statement, so two copies arriving at once cannot both be stored.
     *
     * @return 1 when stored, 0 for a repeat
     */
    @Modifying
    @Query(value = "insert into github_webhook_deliveries (delivery_id, event, payload, status, attempts, received_at) "
            + "values (:deliveryId, :event, :payload, 'PENDING', 0, now()) "
            + "on conflict (delivery_id) do nothing", nativeQuery = true)
    int insertIfAbsent(@Param("deliveryId") String deliveryId, @Param("event") String event,
                       @Param("payload") String payload);

    /** The deliveries waiting for the worker, oldest first; the page caps one worker run. */
    @Query("select d.id from GitHubWebhookDelivery d where d.status = :status order by d.id")
    List<Long> findIdsByStatus(@Param("status") DeliveryStatus status, Pageable page);

    /** Retention: GitHub offers redelivery for 3 days, so after 30 an id is never sent again. */
    @Modifying
    @Query("delete from GitHubWebhookDelivery d where d.receivedAt < :cutoff")
    int deleteReceivedBefore(@Param("cutoff") Instant cutoff);
}
