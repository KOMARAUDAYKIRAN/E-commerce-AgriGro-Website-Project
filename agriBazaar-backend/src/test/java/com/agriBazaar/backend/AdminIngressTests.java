package com.agriBazaar.backend;

import com.agriBazaar.backend.config.AdminHostPolicy;
import com.agriBazaar.backend.config.AuthUtil;
import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.repositories.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import java.util.Map;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "app.admin.required-host=admin.agrigro.test")
@AutoConfigureMockMvc
class AdminIngressTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired BCryptPasswordEncoder encoder;
    @Autowired AuthUtil auth;
    static final String ADMIN = "admin.agrigro.test";
    static final String CUSTOMER = "shop.agrigro.test";
    static final String PASSWORD = "fixture-password-2026";

    private User user(String role) {
        String name = "ingress-" + UUID.randomUUID();
        return users.saveAndFlush(User.builder().username(name).email(name+"@example.invalid")
            .password(encoder.encode(PASSWORD)).role(role).build());
    }
    private String credentials(User user) throws Exception {
        return json.writeValueAsString(Map.of("username", user.getUsername(), "password", PASSWORD));
    }

    @Test void adminLoginAndTokenOnlyWorkAtAdminHost() throws Exception {
        User administrator = user("ADMIN");
        mvc.perform(post("http://"+CUSTOMER+"/api/login").header("X-Forwarded-Host",ADMIN)
                .contentType(MediaType.APPLICATION_JSON).content(credentials(administrator)))
                .andExpect(status().isBadRequest()).andExpect(content().string(""));
        var response = mvc.perform(post("http://"+ADMIN+"/api/login")
                .contentType(MediaType.APPLICATION_JSON).content(credentials(administrator)))
                .andExpect(status().isOk()).andReturn().getResponse();
        String token = json.readTree(response.getContentAsString()).get("jwt").asText();
        mvc.perform(get("http://"+ADMIN+"/api/orders/admin/session").header("Authorization","Bearer "+token))
                .andExpect(status().isOk());
        mvc.perform(get("http://"+CUSTOMER+"/api/users").header("Authorization","Bearer "+token")
                .header("X-Forwarded-Host",ADMIN).header("Forwarded","host="+ADMIN))
                .andExpect(status().isForbidden());
        mvc.perform(get("http://"+CUSTOMER+"/api/orders/admin/session").header("Authorization","Bearer "+token))
                .andExpect(status().isForbidden());
    }

    @Test void nonAdminCustomerSessionAndLocalPolicyStillWork() throws Exception {
        User buyer = user("BUYER");
        mvc.perform(post("http://"+CUSTOMER+"/api/login").contentType(MediaType.APPLICATION_JSON)
                .content(credentials(buyer))).andExpect(status().isOk());
        mvc.perform(get("http://"+CUSTOMER+"/api/account/me").header("Authorization","Bearer "+auth.accessToken(buyer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("BUYER"));
        assertTrue(new AdminHostPolicy("").permitsAdmin("localhost"));
        assertThrows(IllegalArgumentException.class, ()-> new AdminHostPolicy("https://admin.agrigro.test"));
        assertThrows(IllegalArgumentException.class, ()-> new AdminHostPolicy("*.agrigro.test"));
    }
}
