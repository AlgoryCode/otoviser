package com.otoviser.backend.tag.live.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/** Open sockets grouped by who they belong to; one key may have several devices or browser tabs. */
@Slf4j
public abstract class WebSocketSessionRegistry<K> {

    private static final int SEND_TIME_LIMIT_MS = 10_000;
    private static final int BUFFER_SIZE_LIMIT_BYTES = 512 * 1024;

    private final Map<K, Set<WebSocketSession>> sessionsByKey = new ConcurrentHashMap<>();

    public void register(K key, WebSocketSession session) {
        WebSocketSession safeSession =
                new ConcurrentWebSocketSessionDecorator(session, SEND_TIME_LIMIT_MS, BUFFER_SIZE_LIMIT_BYTES);
        sessionsByKey.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(safeSession);
    }

    public void unregister(K key, WebSocketSession session) {
        sessionsByKey.computeIfPresent(key, (k, sessions) -> {
            sessions.removeIf(candidate -> candidate.getId().equals(session.getId()));
            return sessions.isEmpty() ? null : sessions;
        });
    }

    public void send(K key, String payload) {
        sendMatching(key, sessionId -> true, payload);
    }

    public void sendToSession(K key, String sessionId, String payload) {
        sendMatching(key, sessionId::equals, payload);
    }

    public void sendToOthers(K key, String excludedSessionId, String payload) {
        sendMatching(key, sessionId -> !sessionId.equals(excludedSessionId), payload);
    }

    private void sendMatching(K key, Predicate<String> sessionFilter, String payload) {
        TextMessage message = new TextMessage(payload);
        sessionsByKey.getOrDefault(key, Set.of()).stream()
                .filter(session -> sessionFilter.test(session.getId()))
                .forEach(session -> {
                    try {
                        session.sendMessage(message);
                    } catch (IOException ex) {
                        log.warn("Live event could not be delivered to session {}", session.getId(), ex);
                    }
                });
    }
}
