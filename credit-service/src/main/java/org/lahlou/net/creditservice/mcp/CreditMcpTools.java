package org.lahlou.net.creditservice.mcp;

import org.lahlou.net.creditservice.entities.Channel;
import org.lahlou.net.creditservice.entities.CreditRequest;
import org.lahlou.net.creditservice.service.CreditService;
import org.lahlou.net.creditservice.service.DiscordLinkService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Outils MCP appelés par le chatbot Discord.
 * Le même CreditService que l'API REST est utilisé => mêmes règles de validation pour les deux canaux.
 * Les retours sont de simples chaînes : "OK|..." ou "ERROR|...".
 */
@Component
public class CreditMcpTools {

    private final CreditService creditService;
    private final DiscordLinkService linkService;

    public CreditMcpTools(CreditService creditService, DiscordLinkService linkService) {
        this.creditService = creditService;
        this.linkService = linkService;
    }

    @McpTool(description = "Rattache un compte Discord à l'identité E-Bank du client à l'aide du code à usage unique généré depuis Angular")
    public String linkDiscordAccount(
            @McpToolParam(description = "Code à usage unique") String code,
            @McpToolParam(description = "Identifiant Discord de l'utilisateur") String discordUserId) {
        return linkService.consume(code, discordUserId)
                .map(id -> "OK|LINKED")
                .orElse("ERROR|Code invalide, expiré ou déjà utilisé");
    }

    @McpTool(description = "Indique si un compte Discord est rattaché à un client E-Bank (LINKED ou NOT_LINKED)")
    public String discordLinkStatus(
            @McpToolParam(description = "Identifiant Discord de l'utilisateur") String discordUserId) {
        return linkService.customerOf(discordUserId).isPresent() ? "OK|LINKED" : "OK|NOT_LINKED";
    }

    @McpTool(description = "Transmet au microservice de crédit une demande de crédit déjà CONFIRMÉE explicitement par le client")
    public String submitCreditRequest(
            @McpToolParam(description = "Identifiant Discord du client") String discordUserId,
            @McpToolParam(description = "Montant du crédit") double amount,
            @McpToolParam(description = "Durée du crédit en mois") int durationMonths) {
        Optional<Long> customerId = linkService.customerOf(discordUserId);
        if (customerId.isEmpty()) {
            return "ERROR|Compte Discord non rattaché à un client E-Bank";
        }
        try {
            CreditRequest request = creditService.submit(customerId.get(), amount, durationMonths, Channel.DISCORD);
            return "OK|" + request.getReference() + "|" + request.getStatus();
        } catch (ResponseStatusException e) {
            return "ERROR|" + e.getReason();
        }
    }

    @McpTool(description = "Liste le statut des demandes de crédit du client associé à ce compte Discord (uniquement ses propres demandes)")
    public String getMyCreditRequests(
            @McpToolParam(description = "Identifiant Discord du client") String discordUserId) {
        Optional<Long> customerId = linkService.customerOf(discordUserId);
        if (customerId.isEmpty()) {
            return "ERROR|Compte Discord non rattaché à un client E-Bank";
        }
        List<CreditRequest> requests = creditService.listForCustomer(customerId.get());
        if (requests.isEmpty()) return "OK|Aucune demande";
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneOffset.UTC);
        return "OK|" + requests.stream().map(r ->
                        r.getReference() + " ; montant " + r.getAmount() + " ; " + r.getDurationMonths() + " mois ; "
                                + "statut " + r.getStatus() + " ; déposée le " + fmt.format(r.getCreatedAt())
                                + " (" + r.getChannel() + ")"
                                + (r.getDecisionReason() != null ? " ; motif : " + r.getDecisionReason() : ""))
                .collect(Collectors.joining(" || "));
    }
}
