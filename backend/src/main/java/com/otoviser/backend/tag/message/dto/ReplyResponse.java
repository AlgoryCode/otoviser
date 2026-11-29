package com.otoviser.backend.tag.message.dto;

import com.otoviser.backend.tag.message.model.MessageReply;
import com.otoviser.backend.tag.message.model.ReplyAuthor;

import java.time.Instant;

public record ReplyResponse(Long id, ReplyAuthor author, String content, Instant createdAt) {

    public static ReplyResponse from(MessageReply reply) {
        return new ReplyResponse(reply.getId(), reply.getAuthor(), reply.getContent(), reply.getCreatedAt());
    }
}
