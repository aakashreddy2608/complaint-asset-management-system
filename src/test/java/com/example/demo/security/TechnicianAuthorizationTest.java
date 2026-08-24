package com.example.demo.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Exercises the real embedded server (RANDOM_PORT), mirroring {@link AuthorizationSecurityTest}'s
 * pattern, to verify the new /technician/** SecurityFilterChain rule and the technician login
 * redirect added to RoleBasedAuthenticationSuccessHandler - end to end, not a mocked dispatcher.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("dev")
class TechnicianAuthorizationTest {

    private static final String DEV_PASSWORD = "Dev@12345";

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Test
    void userCannotAccessTechnicianArea() throws Exception {
        String sessionCookie = loginAs("dev.user", DEV_PASSWORD);
        assertThat(statusFor(sessionCookie, "/technician/dashboard.xhtml")).isEqualTo(403);
    }

    @Test
    void supervisorCannotAccessTechnicianArea() throws Exception {
        String sessionCookie = loginAs("dev.supervisor", DEV_PASSWORD);
        assertThat(statusFor(sessionCookie, "/technician/dashboard.xhtml")).isEqualTo(403);
    }

    @Test
    void adminCannotAccessTechnicianArea() throws Exception {
        String sessionCookie = loginAs("dev.admin", DEV_PASSWORD);
        assertThat(statusFor(sessionCookie, "/technician/dashboard.xhtml")).isEqualTo(403);
    }

    @Test
    void technicianCanAccessTechnicianArea() throws Exception {
        String sessionCookie = loginAs("dev.technician", DEV_PASSWORD);
        assertThat(statusFor(sessionCookie, "/technician/dashboard.xhtml")).isEqualTo(200);
    }

    @Test
    void technicianCannotAccessAdminOrSupervisorArea() throws Exception {
        String sessionCookie = loginAs("dev.technician", DEV_PASSWORD);
        assertThat(statusFor(sessionCookie, "/admin/dashboard.xhtml")).isEqualTo(403);
        assertThat(statusFor(sessionCookie, "/supervisor/dashboard.xhtml")).isEqualTo(403);
    }

    @Test
    void technicianLoginRedirectsToTechnicianDashboard() throws Exception {
        String form = "username=dev.technician&password=" + DEV_PASSWORD;
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(302);
        assertThat(response.headers().firstValue("Location").orElse("")).endsWith("/technician/dashboard.xhtml");
    }

    private int statusFor(String sessionCookie, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Cookie", sessionCookie)
                .GET()
                .build();
        return httpClient.send(request, BodyHandlers.ofString()).statusCode();
    }

    private String loginAs(String username, String password) throws Exception {
        String form = "username=" + username + "&password=" + password;
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + "/login"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());
        String setCookie = response.headers().firstValue("Set-Cookie")
                .orElseThrow(() -> new AssertionError("login must establish a session for " + username));
        return setCookie.split(";", 2)[0];
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }
}
