package com.otoviser.backend.tag.message.controller;

import com.otoviser.backend.tag.web.PageResponse;
import com.otoviser.backend.tag.message.dto.ArchiveRequest;
import com.otoviser.backend.tag.message.dto.InboxFilter;
import com.otoviser.backend.tag.message.dto.MessageResponse;
import com.otoviser.backend.tag.message.dto.ReplyRequest;
import com.otoviser.backend.tag.message.dto.UnreadCountResponse;
import com.otoviser.backend.tag.message.model.MessageType;
import com.otoviser.backend.tag.message.service.ConversationService;
import com.otoviser.backend.tag.message.service.MessageService;
import com.otoviser.backend.security.AuthUser;
import com.otoviser.backend.tag.vehicle.PhotoFile;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tag/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;
    private final ConversationService conversationService;

    @GetMapping
    public PageResponse<MessageResponse> inbox(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) Long vehicleId,
            @RequestParam(required = false) MessageType type,
            @RequestParam(defaultValue = "false") boolean unread,
            @RequestParam(defaultValue = "false") boolean archived,
            @PageableDefault(size = 20, sort = "lastActivityAt", direction = Sort.Direction.DESC) Pageable pageable) {
        InboxFilter filter = new InboxFilter(vehicleId, type, unread, archived);
        return PageResponse.from(messageService.inbox(user.id(), filter, pageable));
    }

    @GetMapping("/unread-count")
    public UnreadCountResponse unreadCount(@AuthenticationPrincipal AuthUser user) {
        return messageService.unreadCount(user.id());
    }

    @GetMapping("/{messageId}")
    public MessageResponse get(@AuthenticationPrincipal AuthUser user, @PathVariable Long messageId) {
        return messageService.get(user.id(), messageId);
    }

    @PatchMapping("/{messageId}/read")
    public MessageResponse markAsRead(@AuthenticationPrincipal AuthUser user, @PathVariable Long messageId) {
        return messageService.markAsRead(user.id(), messageId);
    }

    @PatchMapping("/{messageId}/archive")
    public MessageResponse archive(@AuthenticationPrincipal AuthUser user,
                                   @PathVariable Long messageId,
                                   @Valid @RequestBody ArchiveRequest request) {
        return messageService.setArchived(user.id(), messageId, request.archived());
    }

    @DeleteMapping("/{messageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long messageId) {
        messageService.delete(user.id(), messageId);
    }

    @PostMapping("/{messageId}/replies")
    public MessageResponse reply(@AuthenticationPrincipal AuthUser user,
                                 @PathVariable Long messageId,
                                 @Valid @RequestBody ReplyRequest request) {
        return conversationService.ownerReply(user.id(), messageId, request.content());
    }

    @GetMapping("/{messageId}/photo")
    public ResponseEntity<byte[]> photo(@AuthenticationPrincipal AuthUser user, @PathVariable Long messageId) {
        PhotoFile photo = messageService.photo(user.id(), messageId);
        return ResponseEntity.ok().contentType(photo.mediaType()).body(photo.content());
    }
}
