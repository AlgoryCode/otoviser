package com.otoviser.backend.tag.live.handler;

import com.otoviser.backend.tag.message.service.ConversationService;
import com.otoviser.backend.tag.live.model.ClientFrame;
import com.otoviser.backend.tag.live.model.LiveEvent;
import com.otoviser.backend.tag.live.service.OwnerSessionRegistry;
import com.otoviser.backend.tag.live.service.VisitorSessionRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;

/**
 * The QR page's socket at {@code /api/v1/public/ws/conversations/{token}}: chat updates and typing (voice calls come
 * in a later phase). Holding the conversation token is the visitor's only credential; unknown tokens stay connected but
 * never receive anything.
 */
@Component
@RequiredArgsConstructor
public class ConversationWebSocketHandler extends TextWebSocketHandler {

    public static final String PATH = "/api/v1/public/ws/conversations/*";

    private final VisitorSessionRegistry visitors;
    private final OwnerSessionRegistry owners;
    private final ConversationService conversationService;
    private final JsonMapper jsonMapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        visitors.register(token(session), session);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        ClientFrame frame = parse(message);
        if (frame == null) {
            return;
        }
        String token = token(session);
        switch (frame.type()) {
            case TYPING -> conversationService.byToken(token).ifPresent(conversation ->
                    owners.send(conversation.ownerId(), jsonMapper.writeValueAsString(LiveEvent.typing(conversation.messageId()))));
            default -> {
                // Other event types only travel from the server to clients.
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        visitors.unregister(token(session), session);
    }

    private ClientFrame parse(TextMessage message) {
        try {
            ClientFrame frame = jsonMapper.readValue(message.getPayload(), ClientFrame.class);
            return frame.type() == null ? null : frame;
        } catch (JacksonException ex) {
            return null;
        }
    }

    private static String token(WebSocketSession session) {
        URI uri = session.getUri();
        String path = uri == null ? "" : uri.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
