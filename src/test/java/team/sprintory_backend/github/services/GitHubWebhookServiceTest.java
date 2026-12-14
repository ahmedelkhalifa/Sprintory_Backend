package team.sprintory_backend.github.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import team.sprintory_backend.github.exceptions.InvalidWebhookSignatureException;
import team.sprintory_backend.github.repositories.GitHubWebhookDeliveryRepository;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/** The webhook inbox (docs/integrations-docs.md §4.1). */
class GitHubWebhookServiceTest {

    private static final String SECRET = "webhook-secret";
    private static final byte[] BODY = "{\"repository\":{\"id\":1}}".getBytes(StandardCharsets.UTF_8);

    private GitHubWebhookDeliveryRepository deliveries;
    private GitHubWebhookService service;

    @BeforeEach
    void setUp() {
        deliveries = mock(GitHubWebhookDeliveryRepository.class);
        service = new GitHubWebhookService(deliveries);
        ReflectionTestUtils.setField(service, "webhookSecret", SECRET);
    }

    @Test
    void aWrongSignatureIsRefusedAndNothingIsStored() {
        assertThrows(InvalidWebhookSignatureException.class,
                () -> service.receive("push", "d-1", sign("another-secret"), BODY));
        verifyNoInteractions(deliveries);
    }

    @Test
    void aHandledEventIsStoredWithItsDeliveryId() {
        assertTrue(service.receive("push", "d-1", sign(SECRET), BODY));
        verify(deliveries).insertIfAbsent("d-1", "push", new String(BODY, StandardCharsets.UTF_8));
    }

    @Test
    void anUnhandledEventIsDroppedWithoutStoring() {
        assertFalse(service.receive("ping", "d-2", sign(SECRET), BODY));
        verifyNoInteractions(deliveries);
    }

    private static String sign(String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return "sha256=" + HexFormat.of().formatHex(mac.doFinal(BODY));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
