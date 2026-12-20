package org.lahlou.net.creditservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Code à usage unique, de courte durée, généré depuis Angular puis saisi dans Discord. */
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class LinkCode {
    @Id
    private String code;
    @Column(nullable = false)
    private Long customerId;
    @Column(nullable = false)
    private Instant expiresAt;
    private boolean used;
}
