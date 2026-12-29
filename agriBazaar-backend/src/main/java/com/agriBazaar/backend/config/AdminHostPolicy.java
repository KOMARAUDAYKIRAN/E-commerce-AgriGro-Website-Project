package com.agriBazaar.backend.config;

import com.agriBazaar.backend.entities.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.Locale;

/**
 * Public deployment accepts ADMIN credentials/tokens only at the dedicated
 * admin origin. The private network and ingress must enforce the Host header.
 * Empty config preserves existing local/staging behavior.
 */
@Component
public class AdminHostPolicy {
    private final String requiredHost;

    public AdminHostPolicy(@Value("${app.admin.required-host:}") String requiredHost) {
        this.requiredHost = requiredHost.trim().toLowerCase(Locale.ROOT);
        if (!this.requiredHost.isEmpty() && !this.requiredHost.matches(
                "(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")) {
            throw new IllegalArgumentException("APP_ADMIN_REQUIRED_HOST must be an exact DNS hostname");
        }
    }

    public boolean permitsAdmin(String requestHost) {
        return requiredHost.isEmpty() || requiredHost.equalsIgnoreCase(requestHost);
    }

    public boolean permits(User user, String requestHost) {
        return !"ADMIN".equalsIgnoreCase(user.getRole()) || permitsAdmin(requestHost);
    }
}
