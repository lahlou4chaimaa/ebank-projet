package org.lahlou.net.creditservice.dto;

import java.time.Instant;

public final class CreditDtos {
    private CreditDtos() {}

    public record CreateCreditRequest(double amount, int durationMonths) {}

    public record DecisionRequest(boolean accepted, String reason) {}

    public record LinkCodeResponse(String code, Instant expiresAt) {}

    public record DiscordStatus(boolean linked) {}

    public record CreditStats(long pending, long accepted, long rejected, long total,
                              Double averageDecisionSeconds) {}
}
