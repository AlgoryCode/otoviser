package com.otoviser.backend.market.repository;

import com.otoviser.backend.market.model.ConversationRead;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConversationReadRepository extends JpaRepository<ConversationRead, ConversationRead.Key> {
}
