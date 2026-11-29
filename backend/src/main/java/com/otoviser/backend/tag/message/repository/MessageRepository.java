package com.otoviser.backend.tag.message.repository;

import com.otoviser.backend.tag.message.model.ConversationRef;
import com.otoviser.backend.tag.message.model.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long>, JpaSpecificationExecutor<Message> {

    @Override
    @EntityGraph(attributePaths = "vehicle")
    Page<Message> findAll(Specification<Message> specification, Pageable pageable);

    @EntityGraph(attributePaths = "vehicle")
    Optional<Message> findByIdAndVehicleOwnerId(Long id, Long ownerId);

    @EntityGraph(attributePaths = "vehicle")
    List<Message> findAllByVehicleOwnerIdOrderByCreatedAtDesc(Long ownerId);

    @EntityGraph(attributePaths = {"vehicle", "replies"})
    Optional<Message> findByConversationToken(String conversationToken);

    @Query("""
            select new com.otoviser.backend.tag.message.model.ConversationRef(m.id, m.vehicle.owner.id, m.conversationToken)
            from Message m where m.conversationToken = :token""")
    Optional<ConversationRef> findRefByConversationToken(@Param("token") String conversationToken);

    @Query("""
            select new com.otoviser.backend.tag.message.model.ConversationRef(m.id, m.vehicle.owner.id, m.conversationToken)
            from Message m where m.id = :messageId and m.vehicle.owner.id = :ownerId""")
    Optional<ConversationRef> findOwnedRef(@Param("messageId") Long messageId, @Param("ownerId") Long ownerId);

    long countByVehicleOwnerIdAndReadFalseAndArchivedFalse(Long ownerId);

    long countByVehicleIdAndReadFalseAndArchivedFalse(Long vehicleId);

    @Query("select m.createdAt from Message m where m.vehicle.id = :vehicleId and m.createdAt >= :since")
    List<Instant> findCreatedAtSince(@Param("vehicleId") Long vehicleId, @Param("since") Instant since);

    @Query("select m.photoPath from Message m where m.lastActivityAt < :cutoff and m.photoPath is not null")
    List<String> findPhotoPathsInactiveSince(@Param("cutoff") Instant cutoff);

    @Modifying
    @Query("delete from Message m where m.lastActivityAt < :cutoff")
    int deleteInactiveSince(@Param("cutoff") Instant cutoff);
}
