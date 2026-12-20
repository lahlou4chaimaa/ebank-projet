package org.lahlou.net.ebankbot.credit;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brouillons de demandes en attente de confirmation (en mémoire, par utilisateur Discord).
 * Un échange interrompu avant confirmation n'écrit RIEN dans le microservice de crédit :
 * le brouillon expire simplement.
 */
@Component
public class PendingCreditStore {

    public record Draft(double amount, int durationMonths, Instant createdAt) {}

    private static final Duration TTL = Duration.ofMinutes(10);
    private final Map<String, Draft> drafts = new ConcurrentHashMap<>();

    public void put(String userId, double amount, int durationMonths) {
        drafts.put(userId, new Draft(amount, durationMonths, Instant.now()));
    }

    public Optional<Draft> get(String userId) {
        Draft d = drafts.get(userId);
        if (d == null) return Optional.empty();
        if (d.createdAt().plus(TTL).isBefore(Instant.now())) {
            drafts.remove(userId);
            return Optional.empty();
        }
        return Optional.of(d);
    }

    public void remove(String userId) {
        drafts.remove(userId);
    }
}
