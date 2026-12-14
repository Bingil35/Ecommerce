package com.example.backend.api;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("integration")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class StorefrontApiIT {
    private static final String CART = "/api/customer/cart";
    private static final String PASSWORD = "ApiTest-Password123";

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper json;

    @Test
    void listsCategoriesWithoutAuthentication() throws Exception {
        var response = send("GET", "/api/categories", null, null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(body(response).path("success").asBoolean()).isTrue();
        assertThat(body(response).path("data").isArray()).isTrue();
    }

    @Test
    void rejectsRegistrationWithoutFullName() throws Exception {
        var response = send("POST", "/api/auth/register", Map.of(), null);

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(body(response).path("success").asBoolean()).isFalse();
    }

    @Test
    void rejectsIncorrectCredentials() throws Exception {
        var response = login("missing-" + UUID.randomUUID() + "@example.test", PASSWORD);

        assertThat(response.statusCode()).isEqualTo(401);
        assertThat(body(response).path("data").path("accessToken").isMissingNode()).isTrue();
    }

    @Test
    void rejectsAnonymousAccessToCart() throws Exception {
        assertThat(send("GET", CART, null, null).statusCode()).isEqualTo(403);
    }

    @Test
    void customerCanReadOwnCartButCannotReadAdminDashboard() throws Exception {
        String email = "api-" + UUID.randomUUID() + "@example.test";
        var registration = send("POST", "/api/auth/register", Map.of(
                "fullName", "API test customer", "email", email,
                "password", PASSWORD, "confirmPassword", PASSWORD), null);
        assertThat(registration.statusCode()).isEqualTo(201);
        assertThat(body(registration).path("data").path("email").asString()).isEqualTo(email);

        var login = login(email, PASSWORD);
        assertThat(login.statusCode()).isEqualTo(200);
        String token = body(login).path("data").path("accessToken").asString();
        assertThat(token).isNotBlank();

        var cart = send("GET", CART, null, token);
        assertThat(cart.statusCode()).isEqualTo(200);
        assertThat(body(cart).path("success").asBoolean()).isTrue();
        assertThat(body(cart).path("data").path("shops").isArray()).isTrue();

        var invalidItem = send("POST", CART + "/items", Map.of(
                "productId", UUID.randomUUID().toString(),
                "variantId", UUID.randomUUID().toString(),
                "quantity", 0), token);
        assertThat(invalidItem.statusCode()).isEqualTo(400);
        assertThat(body(invalidItem).path("success").asBoolean()).isFalse();
        assertThat(body(invalidItem).path("message").asString()).isEqualTo("Quantity must be a positive integer");

        assertThat(send("GET", "/api/admin/dashboard/analytics", null, token).statusCode())
                .isEqualTo(403);
    }

    private HttpResponse<String> login(String email, String password) throws Exception {
        return send("POST", "/api/auth/login", Map.of("identifier", email, "password", password), null);
    }

    private JsonNode body(HttpResponse<String> response) {
        assertThat(response.headers().firstValue("Content-Type").orElse("")).startsWith("application/json");
        return json.readTree(response.body());
    }

    private HttpResponse<String> send(String method, String path, Object payload, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (payload != null) {
            request.header("Content-Type", "application/json");
        }
        var publisher = payload == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload));
        try (var client = HttpClient.newHttpClient()) {
            return client.send(request.method(method, publisher).build(), HttpResponse.BodyHandlers.ofString());
        }
    }
}
