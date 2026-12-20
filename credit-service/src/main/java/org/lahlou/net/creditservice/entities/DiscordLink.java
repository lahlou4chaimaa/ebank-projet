package org.lahlou.net.creditservice.entities;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

/** Association compte Discord <-> identité E-Bank (créée depuis une session Angular authentifiée). */
@Entity
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DiscordLink {
    @Id
    private String discordUserId;
    @Column(nullable = false)
    private Long customerId;
    private Instant linkedAt;
}
