package org.lahlou.net.ebankbot.credit;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Seul point d'appel vers les outils MCP SENSIBLES du credit-service.
 *
 * Ces outils ne sont PAS exposés au LLM : l'identité Discord est injectée par le code du bot
 * (jamais choisie par le modèle) et la confirmation est gérée de façon déterministe.
 */
@Component
public class CreditMcpGateway {

    static final Set<String> SENSITIVE = Set.of(
            "linkdiscordaccount", "discordlinkstatus", "submitcreditrequest", "getmycreditrequests");

    private final ToolCallbackProvider provider;

    public CreditMcpGateway(ToolCallbackProvider provider) {
        this.provider = provider;
    }

    private static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static boolean isSensitive(ToolCallback cb) {
        String n = normalize(cb.getToolDefinition().name());
        return SENSITIVE.stream().anyMatch(n::endsWith);
    }

    /** Outils MCP donnés au LLM : tout sauf les outils sensibles de crédit. */
    public ToolCallbackProvider exposedToLlm() {
        List<ToolCallback> safe = Arrays.stream(provider.getToolCallbacks())
                .filter(cb -> !isSensitive(cb)).toList();
        return ToolCallbackProvider.from(safe);
    }

    private String call(String tool, String json) {
        ToolCallback cb = Arrays.stream(provider.getToolCallbacks())
                .filter(c -> normalize(c.getToolDefinition().name()).endsWith(tool))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Outil MCP introuvable : " + tool));
        try {
            return McpResults.text(cb.call(json));
        } catch (RuntimeException first) {
            // session MCP périmée (ex. credit-service redémarré) : le client se ré-initialise, on retente une fois
            try {
                Thread.sleep(700);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            }
            return McpResults.text(cb.call(json));
        }
    }

    private static String safeId(String discordUserId) {
        if (discordUserId == null || !discordUserId.matches("\\d{1,30}")) {
            throw new IllegalArgumentException("Identifiant Discord invalide");
        }
        return discordUserId;
    }

    public String link(String code, String discordUserId) {
        String c = code.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return call("linkdiscordaccount", "{\"code\":\"" + c + "\",\"discordUserId\":\"" + safeId(discordUserId) + "\"}");
    }

    public boolean isLinked(String discordUserId) {
        return call("discordlinkstatus", "{\"discordUserId\":\"" + safeId(discordUserId) + "\"}").contains("|LINKED");
    }

    public String submit(String discordUserId, double amount, int durationMonths) {
        return call("submitcreditrequest", String.format(Locale.ROOT,
                "{\"discordUserId\":\"%s\",\"amount\":%s,\"durationMonths\":%d}",
                safeId(discordUserId), Double.toString(amount), durationMonths));
    }

    public String myRequests(String discordUserId) {
        return call("getmycreditrequests", "{\"discordUserId\":\"" + safeId(discordUserId) + "\"}");
    }
}
