package org.lahlou.net.ebankservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Operation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String accountId;
    private Long customerId;
    /** DEBIT ou CREDIT */
    private String type;
    private double amount;
    private Instant createdAt;
}
