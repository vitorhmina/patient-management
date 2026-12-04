package com.pm.apigateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class JwtValidationGatewayFilterFactoryTest {

    private final JwtValidationGatewayFilterFactory.Config config = new JwtValidationGatewayFilterFactory.Config();
    private String role = "USER";
    private final AtomicBoolean forwarded = new AtomicBoolean();
    private final GatewayFilterChain chain = exchange -> Mono.fromRunnable(() -> forwarded.set(true));

    @Test
    void rejectsRequestsWithoutToken() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/patients"));

        StepVerifier.create(filter(exchange, HttpStatus.OK)).verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(forwarded).isFalse();
    }

    @Test
    void forwardsRequestsWhenAuthServiceAcceptsToken() {
        StepVerifier.create(filter(withToken(), HttpStatus.OK)).verifyComplete();

        assertThat(forwarded).isTrue();
    }

    @Test
    void stopsRequestsWhenAuthServiceRejectsToken() {
        StepVerifier.create(filter(withToken(), HttpStatus.UNAUTHORIZED))
                .verifyError(WebClientResponseException.Unauthorized.class);

        assertThat(forwarded).isFalse();
    }

    @Test
    void onlyForwardsUsersWithTheRequiredRole() {
        config.setRequiredRole("ADMIN");
        MockServerWebExchange exchange = withToken();

        role = "USER";
        StepVerifier.create(filter(exchange, HttpStatus.OK)).verifyComplete();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(forwarded).isFalse();

        role = "ADMIN";
        StepVerifier.create(filter(withToken(), HttpStatus.OK)).verifyComplete();
        assertThat(forwarded).isTrue();
    }

    private Mono<Void> filter(MockServerWebExchange exchange, HttpStatus authServiceAnswer) {
        WebClient.Builder authService = WebClient.builder()
                .exchangeFunction(request -> Mono.just(
                        ClientResponse.create(authServiceAnswer).header("X-User-Role", role).build()));
        return new JwtValidationGatewayFilterFactory(authService, "http://auth-service")
                .apply(config)
                .filter(exchange, chain);
    }

    private static MockServerWebExchange withToken() {
        return MockServerWebExchange.from(
                MockServerHttpRequest.get("/patients").header("Authorization", "Bearer some-token"));
    }
}
