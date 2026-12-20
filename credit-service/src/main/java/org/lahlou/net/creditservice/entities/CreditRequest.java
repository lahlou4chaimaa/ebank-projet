package org.lahlou.net.creditservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CreditRequest {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String reference;

    /** Identité vérifiée du client (jamais fournie par le client lui-même). */
    @Column(nullable = false)
    private Long customerId;

    @Column(nullable = false)
    private double amount;

    @Column(nullable = false)
    private int durationMonths;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CreditStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Channel channel;

    @Column(length = 1000)
    private String decisionReason;

    private String decidedBy;

    @Column(nullable = false)
    private Instant createdAt;

    private Instant decidedAt;
}
