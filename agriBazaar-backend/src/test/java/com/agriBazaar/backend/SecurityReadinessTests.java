package com.agriBazaar.backend;

import com.agriBazaar.backend.config.AuthUtil;
import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.repositories.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityReadinessTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired BCryptPasswordEncoder encoder;
    @Autowired AuthUtil auth;

    private String name() { return "security-" + UUID.randomUUID(); }
    private String body(String username, String email, String password) throws Exception {
        return json.writeValueAsString(Map.of("username",username,"email",email,"password",password,"role","ADMIN"));
    }

    @Test void signupValidationAndServerAssignedRole() throws Exception {
        String username = name(), email = username + "@example.invalid", password = "  long-test-password  ";
        mvc.perform(post("/api/signup").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/signup").contentType(MediaType.APPLICATION_JSON).content(body(username,"invalid","long-test-password")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/signup").contentType(MediaType.APPLICATION_JSON).content(body(username,email,"short")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/signup").contentType(MediaType.APPLICATION_JSON).content(body(username,email,"界".repeat(25))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/signup").contentType(MediaType.APPLICATION_JSON).content(body(username,email,password)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.password").doesNotExist());
        User stored = users.findByUsername(username).orElseThrow();
        assertEquals("BUYER", stored.getRole());
        assertTrue(encoder.matches(password, stored.getPassword()));
        assertNotEquals(password, stored.getPassword());
        mvc.perform(post("/api/signup").contentType(MediaType.APPLICATION_JSON).content(body(username,email,password)))
                .andExpect(status().isBadRequest());
        var login = mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("username",username,"password",password))))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control",org.hamcrest.Matchers.containsString("no-store")))
                .andReturn();
        String token = json.readTree(login.getResponse().getContentAsString()).get("jwt").asText();
        mvc.perform(get("/api/account/me").header("Authorization","Bearer "+token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("BUYER"));
        mvc.perform(get("/api/users").header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
    }

    @Test void invalidLoginAndTokensDoNotAuthenticate() throws Exception {
        mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON).content("{\"username\":null,\"password\":null}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("username",name(),"password","incorrect-password"))))
                .andExpect(status().isBadRequest()).andExpect(content().string(""));
        mvc.perform(get("/api/account/me").header("Authorization","Bearer nonsense"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/account/me").header("Authorization","Bearer "+"a".repeat(4100)))
                .andExpect(status().isForbidden());
        String username = name();
        User user = users.saveAndFlush(User.builder().username(username).email(username+"@example.invalid")
                .password(encoder.encode("test-password-long")).role("BUYER").build());
        mvc.perform(get("/api/account/me").header("Authorization","Bearer "+auth.accessToken(user)))
                .andExpect(status().isOk());
        var other = Keys.hmacShaKeyFor("not-the-application-key-test-only-1234567890".getBytes(StandardCharsets.UTF_8));
        String forged = Jwts.builder().subject(user.getUsername()).claim("userId",user.getId().toString())
                .claim("authVersion",0L).expiration(new Date(System.currentTimeMillis()+60000)).signWith(other).compact();
        mvc.perform(get("/api/account/me").header("Authorization","Bearer "+forged)).andExpect(status().isForbidden());
    }

    @Test void missingExpiryAndWeakSecretsAreRejected() {
        String secret = "test-signing-secret-only-unique-1234567890";
        assertThrows(IllegalArgumentException.class, () -> new AuthUtil("short",3600000));
        assertThrows(IllegalArgumentException.class, () -> new AuthUtil(secret,1));
        AuthUtil util = new AuthUtil(secret,60000);
        var key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        String noExpiry = Jwts.builder().subject("test").signWith(key).compact();
        assertThrows(io.jsonwebtoken.JwtException.class, () -> util.parseToken(noExpiry));
        String expired = Jwts.builder().subject("test").expiration(new Date(System.currentTimeMillis()-60000)).signWith(key).compact();
        assertThrows(io.jsonwebtoken.JwtException.class, () -> util.parseToken(expired));
    }

    @Test void healthAndCorsDoNotLeakDetails() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP")).andExpect(jsonPath("$.database").doesNotExist());
        mvc.perform(options("/api/login").header("Origin","http://localhost:5500")
                .header("Access-Control-Request-Method","POST").header("Access-Control-Request-Headers","Content-Type"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin","http://localhost:5500"));
        mvc.perform(options("/api/login").header("Origin","https://untrusted.example.invalid")
                .header("Access-Control-Request-Method","POST"))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }
}
