package org.lahlou.net.ebankbot.agents;

import org.lahlou.net.ebankbot.credit.CreditChatTools;
import org.lahlou.net.ebankbot.credit.CreditMcpGateway;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.Map;

@Service
public class EbankAIAgent {

    private final ChatClient chatClient;

    public EbankAIAgent(ChatClient.Builder chatClientBuilder,
                        ChatMemory chatMemory,
                        CreditMcpGateway creditMcpGateway,
                        CreditChatTools creditChatTools) {
        this.chatClient = chatClientBuilder
                .defaultSystem("""
                        Tu es l'assistant bancaire E-Bank. Tu réponds en français aux questions du client
                        sur les clients et les comptes bancaires, à partir des résultats de tes outils.
                        Si tu n'as pas l'information, réponds JE NE SAIS PAS.

                        Demandes de crédit :
                        - Si le client veut faire une demande de crédit, recueille le MONTANT et la DURÉE en mois
                          (pose la question s'il en manque un), puis appelle draftCreditRequest.
                        - Présente ensuite le récapitulatif et demande au client de répondre « oui » pour confirmer
                          ou « non » pour annuler. Tu ne crées jamais toi-même la demande et tu ne dis JAMAIS
                          qu'elle est enregistrée : seule la confirmation « oui » du client la crée.
                        - Si le résultat de l'outil indique COMPTE_NON_LIE, explique au client qu'il doit d'abord
                          associer son compte : se connecter à l'application web, générer un code, puis écrire
                          « !lier CODE » ici.
                        - Pour le suivi de ses demandes, utilise listMyCreditRequests et ne rapporte que ce
                          que l'outil renvoie.
                        - Si un outil répond SERVICE_INDISPONIBLE, dis simplement au client que le service de
                          crédit est momentanément indisponible et qu'aucune demande n'a été créée.
                        """)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                // outils MCP "classiques" (clients, comptes) : les outils sensibles de crédit sont filtrés
                .defaultTools(creditMcpGateway.exposedToLlm(), creditChatTools)
                .build();
    }

    /** Conversation Web (endpoint REST /chat). */
    public String chat(Prompt prompt) {
        return chat(prompt, "web-session", Map.of());
    }

    /** Une mémoire par conversation (par utilisateur Discord) + contexte d'outils injecté par le code. */
    public String chat(Prompt prompt, String conversationId, Map<String, Object> toolContext) {
        return chatClient.prompt(prompt)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .toolContext(toolContext)
                .call()
                .content();
    }

    public Flux<String> chatStream(Prompt prompt) {
        return chatClient.prompt(prompt)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, "web-session"))
                .stream()
                .content();
    }
}
