package org.lahlou.net.ebankbot.discord;

import com.zgamelogic.discord.annotations.DiscordController;
import com.zgamelogic.discord.annotations.DiscordMapping;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import org.lahlou.net.ebankbot.agents.EbankAIAgent;
import org.lahlou.net.ebankbot.credit.CreditMcpGateway;
import org.lahlou.net.ebankbot.credit.PendingCreditStore;
import org.springframework.ai.chat.prompt.Prompt;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chatbot Discord. Trois chemins :
 *  1. "lier CODE" (ou "!lier CODE") -> rattachement du compte Discord à l'identité E-Bank (via MCP)
 *  2. "oui" / "non"                 -> confirmation / annulation d'un brouillon (traité par le CODE)
 *  3. tout le reste                 -> assistant IA (mémoire séparée par utilisateur)
 */
@DiscordController
public class DiscordBot {

    private static final Set<String> YES = Set.of("oui", "confirme", "confirmer", "ok", "yes", "o");
    private static final Set<String> NO = Set.of("non", "annuler", "annule", "no", "n");
    private static final Pattern REF = Pattern.compile("OK\\|([A-Z0-9-]+)");
    private static final Pattern LINK = Pattern.compile("^[!/]?lier(?:\\s+(.*))?$", Pattern.CASE_INSENSITIVE);

    private static final Pattern CREDIT_CMD =
            Pattern.compile("^[!/]credit\\s+(\\d+(?:[.,]\\d+)?)\\s+(\\d{1,3})$", Pattern.CASE_INSENSITIVE);


    private final EbankAIAgent agent;
    private final CreditMcpGateway mcp;
    private final PendingCreditStore pending;

    public DiscordBot(EbankAIAgent agent, CreditMcpGateway mcp, PendingCreditStore pending) {
        this.agent = agent;
        this.mcp = mcp;
        this.pending = pending;
    }

    @DiscordMapping
    public void perform(MessageReceivedEvent event) {
        if (event.getAuthor().isBot()) return;
        String userId = event.getAuthor().getId();
        String text = event.getMessage().getContentRaw().trim();
        if (text.isEmpty()) return;

        String answer;
        try {
            answer = route(userId, text);
        } catch (Exception e) {
            // la vraie cause est affichée dans la console du bot
            System.err.println("[DiscordBot] Erreur : " + e);
            e.printStackTrace();
            answer = "Le service est momentanément indisponible. Aucune demande n'a été créée, "
                    + "merci de réessayer dans quelques minutes.\n(détail technique : "
                    + e.getClass().getSimpleName() + ")";
        }
        event.getChannel().sendMessage(answer).queue();
    }

    private String route(String userId, String text) {
        // 1) liaison de compte : "lier CODE", "!lier CODE" ou "/lier CODE"
        Matcher link = LINK.matcher(text);
        if (link.matches()) {
            String code = link.group(1) == null ? "" : link.group(1).trim();
            if (code.isBlank()) {
                return "Utilisation : `!lier CODE` (le code est généré dans l'application web, page « Mes demandes »).";
            }
            String result = mcp.link(code, userId);
            return result.startsWith("OK")
                    ? "✅ Votre compte Discord est maintenant rattaché à votre identité E-Bank. Vous pouvez demander un crédit."
                    : "❌ " + result.replaceFirst("^ERROR\\|", "");
        }

        // 1b) commandes sans IA : "!credit MONTANT MOIS" et "!demandes"
        Matcher credit = CREDIT_CMD.matcher(text);
        if (credit.matches()) {
            if (!mcp.isLinked(userId)) {
                return "❌ Votre compte n'est pas rattaché. Générez un code dans l'application web puis écrivez `!lier CODE`.";
            }
            double amount = Double.parseDouble(credit.group(1).replace(',', '.'));
            int months = Integer.parseInt(credit.group(2));
            if (amount <= 0 || months < 1 || months > 360) {
                return "❌ Montant ou durée invalide (durée entre 1 et 360 mois).";
            }
            pending.put(userId, amount, months);
            return String.format(Locale.ROOT,
                    "📝 Récapitulatif : crédit de **%.2f** sur **%d** mois.%nRépondez **oui** pour confirmer ou **non** pour annuler.",
                    amount, months);
        }
        String command = text.toLowerCase(Locale.ROOT).trim();
        if (command.equals("!demandes") || command.equals("/demandes")) {
            String result = mcp.myRequests(userId);
            if (!result.startsWith("OK|")) return "❌ " + result.replaceFirst("^ERROR\\|", "");
            return "📋 Vos demandes :\n" + result.substring(3).replace(" || ", "\n");
        }
        // 2) confirmation explicite d'un brouillon : décidée par le code, jamais par le LLM
        var draft = pending.get(userId);
        if (draft.isPresent()) {
            String word = normalize(text);
            if (YES.contains(word)) {
                pending.remove(userId);
                String result = mcp.submit(userId, draft.get().amount(), draft.get().durationMonths());
                Matcher m = REF.matcher(result);
                if (m.find()) {
                    return "✅ Votre demande est enregistrée. Référence : **" + m.group(1)
                            + "** (statut : En attente). Vous la retrouverez dans votre espace client.";
                }
                return "❌ La demande n'a pas pu être enregistrée : " + result.replaceFirst("^ERROR\\|", "");
            }
            if (NO.contains(word)) {
                pending.remove(userId);
                return "D'accord, la demande est annulée. Rien n'a été enregistré.";
            }
            // autre message : on laisse le LLM gérer (le client peut corriger montant/durée)
        }

        // 3) assistant IA
        return agent.chat(new Prompt(text), "discord-" + userId, Map.of("discordUserId", userId));
    }

    private static String normalize(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z]", "");
    }
}