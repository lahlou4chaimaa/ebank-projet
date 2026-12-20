package org.lahlou.net.creditservice.service;

import org.lahlou.net.creditservice.dto.CreditDtos.LinkCodeResponse;
import org.lahlou.net.creditservice.entities.DiscordLink;
import org.lahlou.net.creditservice.entities.LinkCode;
import org.lahlou.net.creditservice.repository.DiscordLinkRepository;
import org.lahlou.net.creditservice.repository.LinkCodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Service
public class DiscordLinkService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final Duration CODE_TTL = Duration.ofMinutes(10);
    private final SecureRandom random = new SecureRandom();

    private final LinkCodeRepository codes;
    private final DiscordLinkRepository links;

    public DiscordLinkService(LinkCodeRepository codes, DiscordLinkRepository links) {
        this.codes = codes;
        this.links = links;
    }

    /** Appelé depuis Angular (client authentifié) : génère un code à usage unique de 10 minutes. */
    @Transactional
    public LinkCodeResponse generateCode(Long customerId) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        LinkCode code = LinkCode.builder()
                .code(sb.toString()).customerId(customerId)
                .expiresAt(Instant.now().plus(CODE_TTL)).used(false).build();
        codes.save(code);
        return new LinkCodeResponse(code.getCode(), code.getExpiresAt());
    }

    /** Appelé via MCP par le bot : rattache le compte Discord à l'identité du client. */
    @Transactional
    public Optional<Long> consume(String code, String discordUserId) {
        Optional<LinkCode> found = codes.findById(code.toUpperCase());
        if (found.isEmpty()) return Optional.empty();
        LinkCode linkCode = found.get();
        if (linkCode.isUsed() || linkCode.getExpiresAt().isBefore(Instant.now())) return Optional.empty();

        linkCode.setUsed(true);
        codes.save(linkCode);
        // un client n'a qu'un compte Discord associé : on remplace l'éventuel lien précédent
        links.findByCustomerId(linkCode.getCustomerId()).ifPresent(links::delete);
        links.save(DiscordLink.builder()
                .discordUserId(discordUserId).customerId(linkCode.getCustomerId())
                .linkedAt(Instant.now()).build());
        return Optional.of(linkCode.getCustomerId());
    }

    public Optional<Long> customerOf(String discordUserId) {
        return links.findById(discordUserId).map(DiscordLink::getCustomerId);
    }

    public boolean isLinked(Long customerId) {
        return links.findByCustomerId(customerId).isPresent();
    }
}
