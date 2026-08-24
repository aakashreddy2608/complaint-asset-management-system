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
 * Exercises the real embedded server (RANDOM_PORT) end-to-end, exactly like Phase 10's manual
 * curl-based authorization sweep, so it verifies the actual SecurityFilterChain in SecurityConfig
 * rather than a mocked dispatcher - the point is to prove backend authorization, not frontend menu
 * visibility. Uses the JDK's built-in HttpClient (no new test dependency) and runs against the
 * seeded dev accounts (DevTestUserSeeder, @Profile("dev")).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("dev")
class AuthorizationSecurityTest {

    private static final String DEV_PASSWORD = "Dev@12345";

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Test
    void userCannotAccessAdminArea() throws Exception {
        String sessionCookie = loginAs("dev.user", DEV_PASSWORD);
        assertThat(statusFor(sessionCookie, "/admin/dashboard.xhtml")).isEqualTo(403);
    }

    @Test
    void userCannotAccessSupervisorArea() throws Exception {
        String sessionCookie = loginAs("dev.user", DEV_PASSWORD);
        assertThat(statusFor(sessionCookie, "/supervisor/dashboard.xhtml")).isEqualTo(403);
    }

    @Test
    void supervisorCannotAccessAdminArea() throws Exception {
        String sessionCookie = loginAs("dev.supervisor", DEV_PASSWORD);
        assertThat(statusFor(sessionCookie, "/admin/dashboard.xhtml")).isEqualTo(403);
    }

    @Test
    void adminCanAccessAdminArea() throws Exception {
        String sessionCookie = loginAs("dev.admin", DEV_PASSWORD);
        assertThat(statusFor(sessionCookie, "/admin/dashboard.xhtml")).isEqualTo(200);
    }

    @Test
    void unauthenticatedRequestIsNotAuthorized() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + "/admin/dashboard.xhtml")).GET().build();
        HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());
        // Either redirected to the login page or rejected outright - never a bare 200 on protected content.
        assertThat(response.statusCode()).isNotEqualTo(200);
    }

    private int statusFor(String sessionCookie, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl() + path))
                .header("Cookie", sessionCookie)
                .GET()
                .build();
        return httpClient.send(request, BodyHandlers.ofString()).statusCode();
    }

    /** Performs the real Spring Security form-login POST and returns the resulting session cookie. */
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
