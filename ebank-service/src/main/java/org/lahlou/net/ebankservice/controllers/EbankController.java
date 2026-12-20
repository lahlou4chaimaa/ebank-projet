package org.lahlou.net.ebankservice.controllers;

import org.lahlou.net.ebankservice.entities.BankAccount;
import org.lahlou.net.ebankservice.entities.Operation;
import org.lahlou.net.ebankservice.services.EbankService;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collection;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/accounts")
public class EbankController {

    public record OperationRequest(String type, double amount) {}

    private final EbankService ebankService;

    public EbankController(EbankService ebankService) {
        this.ebankService = ebankService;
    }

    private static boolean isAdvisor(Jwt jwt) {
        return jwt.getClaim("realm_access") instanceof Map<?, ?> m
                && m.get("roles") instanceof Collection<?> roles && roles.contains("CONSEILLER");
    }

    private static Long customerId(Jwt jwt) {
        Object c = jwt.getClaim("customerId");
        if (c == null) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Pas de customerId dans le token");
        return Long.valueOf(c.toString());
    }

    /** Un CLIENT ne voit que ses comptes ; un CONSEILLER voit tout (ou filtre par customerId). */
    @GetMapping
    @PreAuthorize("hasAnyRole('CLIENT','CONSEILLER')")
    public List<BankAccount> getAllBankAccounts(@RequestParam(required = false) Long customerId,
                                                @AuthenticationPrincipal Jwt jwt) {
        if (!isAdvisor(jwt)) {
            return ebankService.getAllBankAccounts(customerId(jwt));
        }
        return customerId == null ? ebankService.getAllBankAccounts() : ebankService.getAllBankAccounts(customerId);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CLIENT','CONSEILLER')")
    public BankAccount getBankAccountById(@PathVariable String id, @AuthenticationPrincipal Jwt jwt) {
        BankAccount account = ebankService.getBankAccountById(id);
        if (!isAdvisor(jwt) && !account.getCustomerId().equals(customerId(jwt))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce compte ne vous appartient pas");
        }
        return account;
    }

    @PostMapping
    @PreAuthorize("hasRole('CONSEILLER')")
    public BankAccount save(@RequestBody BankAccount bankAccount) {
        return ebankService.save(bankAccount);
    }

    /** Enregistre une opération -> événement Kafka. Un CLIENT ne peut opérer que sur ses comptes. */
    @PostMapping("/{id}/operations")
    @PreAuthorize("hasAnyRole('CLIENT','CONSEILLER')")
    @ResponseStatus(HttpStatus.CREATED)
    public Operation operate(@PathVariable String id, @RequestBody OperationRequest body,
                             @AuthenticationPrincipal Jwt jwt) {
        BankAccount account = ebankService.findAccountEntity(id);
        if (!isAdvisor(jwt) && !account.getCustomerId().equals(customerId(jwt))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce compte ne vous appartient pas");
        }
        return ebankService.registerOperation(id, body.type(), body.amount());
    }
}
