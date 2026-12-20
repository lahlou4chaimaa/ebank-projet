package org.lahlou.net.creditservice.repository;

import org.lahlou.net.creditservice.entities.DiscordLink;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DiscordLinkRepository extends JpaRepository<DiscordLink, String> {
    Optional<DiscordLink> findByCustomerId(Long customerId);
}
