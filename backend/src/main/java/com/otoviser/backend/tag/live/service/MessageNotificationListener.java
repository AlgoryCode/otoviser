package com.otoviser.backend.tag.live.service;

import com.otoviser.backend.tag.message.model.ConversationUpdatedEvent;
import com.otoviser.backend.tag.message.model.MessageCreatedEvent;
import com.otoviser.backend.tag.message.model.OwnerSeenEvent;
import com.otoviser.backend.tag.live.model.LiveEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

@Component
@RequiredArgsConstructor
public class MessageNotificationListener {

    private final OwnerSessionRegistry owners;
    private final VisitorSessionRegistry visitors;
    private final JsonMapper jsonMapper;
    private final org.springframework.context.ApplicationEventPublisher events;

    /** Live to the owner's open app, and a push for when it is closed (the app drops pushes in the foreground). */
    @TransactionalEventListener
    public void onMessageCreated(MessageCreatedEvent event) {
        owners.send(event.ownerId(), json(LiveEvent.messageCreated(event.message())));
        push(event.ownerId(), event.message(), switch (event.message().type()) {
            case CALL_REQUEST -> "Sizi aramamı istiyor";
            case DAMAGE_REPORT -> "Aracınız için hasar bildirimi";
            default -> event.message().content();
        });
    }

    /** A chat the owner is already part of keeps flowing, quiet hours or not; every device of the owner stays in sync. */
    @TransactionalEventListener
    public void onConversationUpdated(ConversationUpdatedEvent event) {
        owners.send(event.ownerId(), json(LiveEvent.conversationUpdated(event.message(), event.reply())));
        if (event.reply() != null) {
            visitors.send(event.conversationToken(), json(LiveEvent.reply(event.reply())));
            if (event.reply().author() == com.otoviser.backend.tag.message.model.ReplyAuthor.VISITOR) {
                push(event.ownerId(), event.message(), event.reply().content());
            }
        }
    }

    /** "34 ABC 12 · Ayşe" as the title so the owner knows which car and who, the text as the body. */
    private void push(Long ownerId, com.otoviser.backend.tag.message.dto.MessageResponse message, String text) {
        String who = message.senderName() == null ? "QR ziyaretçisi" : message.senderName();
        events.publishEvent(new com.otoviser.backend.common.push.PushService.PushRequested(ownerId,
                com.otoviser.backend.common.push.PushMessage.forTag(message.vehiclePlate() + " · " + who,
                        text == null ? "Yeni mesaj" : text, message.id())));
    }

    @TransactionalEventListener
    public void onOwnerSeen(OwnerSeenEvent event) {
        visitors.send(event.conversationToken(), json(LiveEvent.seen()));
    }

    private String json(LiveEvent event) {
        return jsonMapper.writeValueAsString(event);
    }
}
