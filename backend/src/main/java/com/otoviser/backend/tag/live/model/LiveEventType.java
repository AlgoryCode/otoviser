package com.otoviser.backend.tag.live.model;

public enum LiveEventType {
    /** To the owner: a visitor started a new conversation. */
    MESSAGE_CREATED,
    /** To the owner: a conversation got a new entry or the visitor opened it. */
    CONVERSATION_UPDATED,
    /** To the visitor: a new chat entry. */
    REPLY,
    /** To the visitor: the owner read the conversation. */
    SEEN,
    /** Either way: the other side is typing. Clients also send it. */
    TYPING
}
