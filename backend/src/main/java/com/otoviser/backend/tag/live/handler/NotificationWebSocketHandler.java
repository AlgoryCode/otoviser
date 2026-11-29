package com.otoviser.backend.tag.live.handler;

import com.otoviser.backend.tag.message.service.ConversationService;
import com.otoviser.backend.tag.live.model.ClientFrame;
import com.otoviser.backend.tag.live.model.LiveEvent;
import com.otoviser.backend.tag.live.service.OwnerSessionRegistry;
import com.otoviser.backend.tag.live.service.VisitorSessionRegistry;
import com.otoviser.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Optional;

/** The owner's app socket: receives live events and sends typing signals. */
@Component
@RequiredArgsConstructor
public class NotificationWebSocketHandler extends TextWebSocketHandler {

    private final OwnerSessionRegistry owners;
    private final VisitorSessionRegistry visitors;
    private final ConversationService conversationService;
    private final JsonMapper jsonMapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        Optional<AuthUser> user = authUser(session);
        if (user.isEmpty()) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        owners.register(user.get().id(), session);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Optional<AuthUser> user = authUser(session);
        ClientFrame frame = parse(message);
        if (user.isEmpty() || frame == null || frame.messageId() == null) {
            return;
        }
        Long ownerId = user.get().id();
        Long messageId = frame.messageId();
        switch (frame.type()) {
            case TYPING -> conversationService.owned(ownerId, messageId).ifPresent(conversation ->
                    visitors.send(conversation.conversationToken(), jsonMapper.writeValueAsString(LiveEvent.typing(null))));
            default -> {
                // Other event types only travel from the server to clients.
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        authUser(session).ifPresent(user -> owners.unregister(user.id(), session));
    }

    private ClientFrame parse(TextMessage message) {
        try {
            ClientFrame frame = jsonMapper.readValue(message.getPayload(), ClientFrame.class);
            return frame.type() == null ? null : frame;
        } catch (JacksonException ex) {
            return null;
        }
    }

    private static Optional<AuthUser> authUser(WebSocketSession session) {
        return session.getPrincipal() instanceof Authentication authentication
                && authentication.getPrincipal() instanceof AuthUser user
                ? Optional.of(user)
                : Optional.empty();
    }
}
