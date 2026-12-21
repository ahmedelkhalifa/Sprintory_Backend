package team.sprintory_backend.chat.events;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class ChatEventBroadcaster {
    private final SimpMessagingTemplate messaging;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(ChatChanged changed) {
        String base = "/topic/projects/" + changed.projectId() + "/chat";
        messaging.convertAndSend(base + "/channels/" + changed.channelId(), changed);
        if (changed.defaultChannel()) messaging.convertAndSend(base, changed);
        if (!"EDITED".equals(changed.type())) {
            broadcastChannel(new ChatChannelChanged(changed.projectId(), changed.channelId()));
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void broadcastChannel(ChatChannelChanged changed) {
        messaging.convertAndSend("/topic/projects/" + changed.projectId() + "/chat/channels", changed);
    }
}
