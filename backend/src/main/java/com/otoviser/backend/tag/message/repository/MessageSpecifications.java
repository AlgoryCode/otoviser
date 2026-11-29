package com.otoviser.backend.tag.message.repository;

import com.otoviser.backend.tag.message.dto.InboxFilter;
import com.otoviser.backend.tag.message.model.Message;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

/** Builds the inbox query from the optional filters. */
public final class MessageSpecifications {

    private MessageSpecifications() {
    }

    public static Specification<Message> inbox(Long ownerId, InboxFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            var vehicle = root.get("vehicle");
            predicates.add(cb.equal(vehicle.get("owner").get("id"), ownerId));
            predicates.add(cb.equal(root.get("archived"), filter.archived()));
            if (filter.vehicleId() != null) {
                predicates.add(cb.equal(vehicle.get("id"), filter.vehicleId()));
            }
            if (filter.type() != null) {
                predicates.add(cb.equal(root.get("type"), filter.type()));
            }
            if (filter.unreadOnly()) {
                predicates.add(cb.isFalse(root.get("read")));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
