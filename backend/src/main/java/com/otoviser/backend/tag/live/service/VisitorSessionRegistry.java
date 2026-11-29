package com.otoviser.backend.tag.live.service;

import org.springframework.stereotype.Component;

/** QR page sessions keyed by conversation token. */
@Component
public class VisitorSessionRegistry extends WebSocketSessionRegistry<String> {
}
