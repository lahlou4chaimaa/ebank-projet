package org.lahlou.net.creditservice.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

public final class CurrentUser {
    private CurrentUser() {}

    /** Identité E-Bank du client, issue du claim "customerId" du token Keycloak. */
    public static Long customerId(Jwt jwt) {
        Object claim = jwt.getClaim("customerId");
        if (claim == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Le token ne contient pas de customerId (compte non rattaché à un client E-Bank)");
        }
        try {
            return Long.valueOf(claim.toString());
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "customerId invalide");
        }
    }

    public static String username(Jwt jwt) {
        String u = jwt.getClaimAsString("preferred_username");
        return u != null ? u : jwt.getSubject();
    }
}
