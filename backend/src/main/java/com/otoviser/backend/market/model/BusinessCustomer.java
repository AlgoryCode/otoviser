package com.otoviser.backend.market.model;

import com.otoviser.backend.user.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

/**
 * A customer a business keeps in its own list. Saved from a booking it is linked to the customer's account
 * ({@link #user}); typed in for a walk-in customer it has none. Name, phone and note are the business's own copy.
 */
@Entity
@Table(name = "business_customers")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class BusinessCustomer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_id", nullable = false, updatable = false)
    private Business business;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false)
    private String fullName;

    private String phone;

    /** Normalised plates, comma separated. */
    private String plates;

    private String vehicle;

    private String note;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public List<String> plateList() {
        return plates == null || plates.isBlank() ? List.of() : Arrays.stream(plates.split(",")).filter(p -> !p.isBlank()).toList();
    }

    public void setPlateList(List<String> list) {
        this.plates = list.isEmpty() ? null : String.join(",", list);
    }
}
