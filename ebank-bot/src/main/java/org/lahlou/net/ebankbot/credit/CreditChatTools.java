package org.lahlou.net.ebankbot.credit;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Outils locaux exposés au LLM. L'identité de l'utilisateur vient du ToolContext (renseigné par le code
 * du bot), pas des arguments choisis par le modèle.
 */
@Component
public class CreditChatTools {

    private final PendingCreditStore store;
    private final CreditMcpGateway mcp;

    public CreditChatTools(PendingCreditStore store, CreditMcpGateway mcp) {
        this.store = store;
        this.mcp = mcp;
    }

    private static String userId(ToolContext ctx) {
        return String.valueOf(ctx.getContext().get("discordUserId"));
    }

    @Tool(description = """
            Enregistre un BROUILLON de demande de crédit quand le client a donné le montant ET la durée en mois.
            Ne crée PAS la demande : le client doit ensuite répondre « oui » pour confirmer. 
            Retourne le récapitulatif à présenter au client.""")
    public String draftCreditRequest(
            @ToolParam(description = "Montant du crédit demandé") double amount,
            @ToolParam(description = "Durée du crédit en mois") int durationMonths,
            ToolContext toolContext) {
        String user = userId(toolContext);
        try {
            if (!mcp.isLinked(user)) {
                return "COMPTE_NON_LIE : le client doit d'abord associer son compte Discord (voir !lier CODE).";
            }
        } catch (Exception e) {
            return "SERVICE_INDISPONIBLE : le service de crédit ne répond pas pour le moment.";
        }
        if (amount <= 0 || durationMonths < 1) {
            return "DONNEES_INVALIDES : montant > 0 et durée >= 1 mois requis.";
        }
        store.put(user, amount, durationMonths);
        return String.format(Locale.ROOT,
                "BROUILLON_ENREGISTRE : montant %.2f, durée %d mois. Présente ce récapitulatif au client et demande-lui "
                        + "de répondre exactement « oui » pour confirmer ou « non » pour annuler. "
                        + "La demande n'est PAS encore créée.", amount, durationMonths);
    }

    @Tool(description = "Consulte le statut des demandes de crédit du client qui te parle (uniquement les siennes).")
    public String listMyCreditRequests(ToolContext toolContext) {
        try {
            return mcp.myRequests(userId(toolContext));
        } catch (Exception e) {
            return "SERVICE_INDISPONIBLE : le service de crédit ne répond pas pour le moment.";
        }
    }
}
