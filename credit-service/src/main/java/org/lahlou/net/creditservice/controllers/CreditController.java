package org.lahlou.net.creditservice.controllers;

import org.lahlou.net.creditservice.dto.CreditDtos.*;
import org.lahlou.net.creditservice.entities.Channel;
import org.lahlou.net.creditservice.entities.CreditRequest;
import org.lahlou.net.creditservice.entities.CreditStatus;
import org.lahlou.net.creditservice.security.CurrentUser;
import org.lahlou.net.creditservice.service.CreditService;
import org.lahlou.net.creditservice.service.DiscordLinkService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/credits")
public class CreditController {

    private final CreditService creditService;
    private final DiscordLinkService linkService;

    public CreditController(CreditService creditService, DiscordLinkService linkService) {
        this.creditService = creditService;
        this.linkService = linkService;
    }

    // ---------- CLIENT ----------

    /** Dépôt depuis Angular : l'identité vient du token, jamais du corps de la requête. */
    @PostMapping
    @PreAuthorize("hasRole('CLIENT')")
    @ResponseStatus(HttpStatus.CREATED)
    public CreditRequest create(@RequestBody CreateCreditRequest body, @AuthenticationPrincipal Jwt jwt) {
        return creditService.submit(CurrentUser.customerId(jwt), body.amount(), body.durationMonths(), Channel.ANGULAR);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public List<CreditRequest> mine(@AuthenticationPrincipal Jwt jwt) {
        return creditService.listForCustomer(CurrentUser.customerId(jwt));
    }

    @PostMapping("/discord/link-code")
    @PreAuthorize("hasRole('CLIENT')")
    public LinkCodeResponse linkCode(@AuthenticationPrincipal Jwt jwt) {
        return linkService.generateCode(CurrentUser.customerId(jwt));
    }

    @GetMapping("/discord/status")
    @PreAuthorize("hasRole('CLIENT')")
    public DiscordStatus discordStatus(@AuthenticationPrincipal Jwt jwt) {
        return new DiscordStatus(linkService.isLinked(CurrentUser.customerId(jwt)));
    }

    // ---------- CONSEILLER ----------

    @GetMapping
    @PreAuthorize("hasRole('CONSEILLER')")
    public List<CreditRequest> all(@RequestParam(required = false) CreditStatus status) {
        return creditService.listAll(status);
    }

    @PutMapping("/{id}/decision")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditRequest decide(@PathVariable Long id, @RequestBody DecisionRequest body,
                                @AuthenticationPrincipal Jwt jwt) {
        return creditService.decide(id, body.accepted(), body.reason(), CurrentUser.username(jwt));
    }

    @GetMapping("/stats")
    @PreAuthorize("hasRole('CONSEILLER')")
    public CreditStats stats(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return creditService.stats(from, to);
    }

    // ---------- CLIENT (ses demandes) ou CONSEILLER (toutes) ----------

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CLIENT','CONSEILLER')")
    public CreditRequest one(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        boolean advisor = jwt.getClaim("realm_access") instanceof java.util.Map<?, ?> m
                && m.get("roles") instanceof java.util.Collection<?> roles && roles.contains("CONSEILLER");
        return advisor ? creditService.getAny(id) : creditService.getOwned(id, CurrentUser.customerId(jwt));
    }
}
