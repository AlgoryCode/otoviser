package com.otoviser.backend.tag.live.config;

import com.otoviser.backend.tag.live.handler.ConversationWebSocketHandler;
import com.otoviser.backend.tag.live.handler.NotificationWebSocketHandler;
import lombok.RequiredArgsConstructor;
import org.apache.tomcat.websocket.server.Constants;
import org.springframework.boot.web.servlet.ServletContextInitializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    /** WebRTC session descriptions are a few kilobytes; Tomcat's default 8 KB buffer is too tight for some. */
    private static final int MAX_TEXT_MESSAGE_BYTES = 64 * 1024;

    private final NotificationWebSocketHandler notificationHandler;
    private final ConversationWebSocketHandler conversationHandler;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(notificationHandler, "/api/v1/ws/tag");
        registry.addHandler(conversationHandler, ConversationWebSocketHandler.PATH);
    }

    /** Set as a Tomcat init parameter rather than on the container bean, which needs a running server to exist. */
    @Bean
    public ServletContextInitializer webSocketBufferSize() {
        return servletContext -> servletContext.setInitParameter(
                Constants.TEXT_BUFFER_SIZE_SERVLET_CONTEXT_INIT_PARAM, String.valueOf(MAX_TEXT_MESSAGE_BYTES));
    }
}
