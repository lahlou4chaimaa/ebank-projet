package org.lahlou.net.gatewayservice;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Les endpoints MCP et customer-service sont réservés aux appels internes
 * (bot -> MCP, ebank-service -> customer-service) : ils ne sont jamais exposés par le gateway.
 */
@Component
public class InternalOnlyFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        boolean internal = path.endsWith("/mcp") || path.contains("/mcp/")
                || path.toUpperCase().startsWith("/CUSTOMER-SERVICE");
        if (internal) {
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            return exchange.getResponse().setComplete();
        }
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return -1;
    }
}
