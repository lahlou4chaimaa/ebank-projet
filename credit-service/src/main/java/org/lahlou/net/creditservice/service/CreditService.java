package org.lahlou.net.creditservice.service;

import org.lahlou.net.creditservice.dto.CreditDtos.CreditStats;
import org.lahlou.net.creditservice.entities.*;
import org.lahlou.net.creditservice.repository.CreditRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.List;
import java.util.UUID;

@Service
public class CreditService {

    static final double MAX_AMOUNT = 10_000_000;
    static final int MAX_DURATION_MONTHS = 360;

    private final CreditRequestRepository repository;

    public CreditService(CreditRequestRepository repository) {
        this.repository = repository;
    }

    /** Point d'entrée UNIQUE pour les deux canaux (Angular et Discord/MCP). */
    @Transactional
    public CreditRequest submit(Long customerId, double amount, int durationMonths, Channel channel) {
        if (!(amount > 0) || amount > MAX_AMOUNT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Montant invalide (doit être > 0 et <= " + (long) MAX_AMOUNT + ")");
        }
        if (durationMonths < 1 || durationMonths > MAX_DURATION_MONTHS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Durée invalide (1 à " + MAX_DURATION_MONTHS + " mois)");
        }
        CreditRequest request = CreditRequest.builder()
                .reference("CR-" + Year.now().getValue() + "-"
                        + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .customerId(customerId)
                .amount(amount)
                .durationMonths(durationMonths)
                .status(CreditStatus.EN_ATTENTE)
                .channel(channel)
                .createdAt(Instant.now())
                .build();
        return repository.save(request);
    }

    public List<CreditRequest> listForCustomer(Long customerId) {
        return repository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    public List<CreditRequest> listAll(CreditStatus status) {
        return status == null
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByStatusOrderByCreatedAtDesc(status);
    }

    /** Un client ne peut consulter que ses propres demandes (403 sinon). */
    public CreditRequest getOwned(Long id, Long customerId) {
        CreditRequest request = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Demande introuvable"));
        if (!request.getCustomerId().equals(customerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cette demande ne vous appartient pas");
        }
        return request;
    }

    public CreditRequest getAny(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Demande introuvable"));
    }

    /** Une demande traitée conserve sa décision : on ne peut plus la modifier. */
    @Transactional
    public CreditRequest decide(Long id, boolean accepted, String reason, String advisor) {
        CreditRequest request = getAny(id);
        if (request.getStatus() != CreditStatus.EN_ATTENTE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette demande a déjà été traitée");
        }
        if (!accepted && (reason == null || reason.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Un motif est obligatoire pour refuser");
        }
        request.setStatus(accepted ? CreditStatus.ACCEPTEE : CreditStatus.REFUSEE);
        request.setDecisionReason(reason == null || reason.isBlank() ? null : reason.trim());
        request.setDecidedBy(advisor);
        request.setDecidedAt(Instant.now());
        return repository.save(request);
    }

    /** Indicateurs du tableau de bord : alimentés par les demandes des deux canaux. */
    public CreditStats stats(LocalDate from, LocalDate to) {
        Instant start = from == null ? Instant.EPOCH : from.atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant end = to == null ? Instant.parse("9999-01-01T00:00:00Z")
                : to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        List<CreditRequest> requests = repository.findByCreatedAtBetween(start, end);

        long pending = requests.stream().filter(r -> r.getStatus() == CreditStatus.EN_ATTENTE).count();
        long accepted = requests.stream().filter(r -> r.getStatus() == CreditStatus.ACCEPTEE).count();
        long rejected = requests.stream().filter(r -> r.getStatus() == CreditStatus.REFUSEE).count();
        long[] delays = requests.stream()
                .filter(r -> r.getDecidedAt() != null)
                .mapToLong(r -> Duration.between(r.getCreatedAt(), r.getDecidedAt()).toSeconds())
                .toArray();
        Double avg = delays.length == 0 ? null : java.util.Arrays.stream(delays).average().orElse(0);
        return new CreditStats(pending, accepted, rejected, requests.size(), avg);
    }
}
