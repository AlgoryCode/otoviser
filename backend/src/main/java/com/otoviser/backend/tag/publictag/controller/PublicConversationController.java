package com.otoviser.backend.tag.publictag.controller;

import com.otoviser.backend.tag.message.dto.ConversationResponse;
import com.otoviser.backend.tag.message.dto.ReplyResponse;
import com.otoviser.backend.tag.message.dto.VisitorReplyRequest;
import com.otoviser.backend.tag.message.service.ConversationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The visitor's side of the chat; live updates arrive over {@code /api/v1/public/ws/conversations/{token}}. */
@RestController
@RequestMapping("/api/v1/public/conversations/{conversationToken}")
@RequiredArgsConstructor
public class PublicConversationController {

    private final ConversationService conversationService;

    @GetMapping
    public ConversationResponse conversation(@PathVariable String conversationToken) {
        return conversationService.conversation(conversationToken);
    }

    @PostMapping("/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public ReplyResponse reply(@PathVariable String conversationToken, @Valid @RequestBody VisitorReplyRequest request) {
        return conversationService.visitorReply(conversationToken, request.content());
    }

    @PostMapping("/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void seen(@PathVariable String conversationToken) {
        conversationService.markSeenByVisitor(conversationToken);
    }
}
