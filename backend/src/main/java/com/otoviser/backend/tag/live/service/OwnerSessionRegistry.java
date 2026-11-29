package com.otoviser.backend.tag.live.service;

import org.springframework.stereotype.Component;

/** Signed-in app sessions keyed by user id. */
@Component
public class OwnerSessionRegistry extends WebSocketSessionRegistry<Long> {
}
