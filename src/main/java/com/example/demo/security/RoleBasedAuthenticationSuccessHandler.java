package com.example.demo.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class RoleBasedAuthenticationSuccessHandler implements AuthenticationSuccessHandler {

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                         Authentication authentication) throws IOException {
        String redirectPath = authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .findFirst()
                .map(this::redirectPathForAuthority)
                .orElse("/login.xhtml");

        response.sendRedirect(request.getContextPath() + redirectPath);
    }

    private String redirectPathForAuthority(String authority) {
        return switch (authority) {
            case "ROLE_ADMIN" -> "/admin/dashboard.xhtml";
            case "ROLE_SUPERVISOR" -> "/supervisor/dashboard.xhtml";
            case "ROLE_TECHNICIAN" -> "/technician/dashboard.xhtml";
            case "ROLE_USER" -> "/user/dashboard.xhtml";
            default -> "/login.xhtml";
        };
    }
}
