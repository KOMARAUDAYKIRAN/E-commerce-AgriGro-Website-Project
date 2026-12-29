package com.agriBazaar.backend;

import com.agriBazaar.backend.config.AuthUtil;
import com.agriBazaar.backend.entities.Product;
import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.repositories.ProductRepository;
import com.agriBazaar.backend.repositories.UserRepository;
import com.agriBazaar.backend.services.OrderService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AdminManagementTests {
    @Autowired MockMvc mvc;
    @Autowired AuthUtil auth;
    @Autowired UserRepository users;
    @Autowired ProductRepository products;
    @Autowired OrderService orders;
    @Autowired BCryptPasswordEncoder encoder;
    @Autowired ObjectMapper json;

    private static final String PASSWORD = "test-password-2026";

    private User user(String role) {
        User u = new User();
        u.setUsername(UUID.randomUUID().toString());
        u.setEmail(u.getUsername()+"@example.invalid");
        u.setRole(role);
        u.setPassword(encoder.encode(PASSWORD));
        return users.save(u);
    }

    private String token(User u) { return "Bearer "+auth.accessToken(u); }

    private JsonNode createUser(String admin, String username, String role) throws Exception {
        var body = Map.of("username",username,"email",username+"@example.invalid","password",PASSWORD,"role",role);
        return json.readTree(mvc.perform(post("/api/users").header("Authorization",admin)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.status").value("active")).andReturn().getResponse().getContentAsString());
    }

    private JsonNode createProduct(String admin) throws Exception {
        return json.readTree(mvc.perform(post("/api/products").header("Authorization",admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Tomato\",\"description\":\"Fresh produce\",\"price\":12.50,\"stock\":5}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.version").isNumber())
                .andReturn().getResponse().getContentAsString());
    }

    @Test
    void userCreationAndPasswordUpdatesAreHashedAndResponsesAreSafe() throws Exception {
        String admin = token(user("ADMIN"));
        String name = UUID.randomUUID().toString();
        JsonNode created = createUser(admin,name,"BUYER");
        long id = created.get("id").asLong();
        User stored = users.findById(id).orElseThrow();
        String originalHash = stored.getPassword();
        assertNotEquals(PASSWORD,originalHash);
        assertTrue(encoder.matches(PASSWORD,originalHash));
        String previousJwt = token(stored);
        Map<String,Object> update = new HashMap<>(Map.of("username",name,"email",name+"@example.invalid",
                "role","FARMER","expectedVersion",created.get("version").asLong()));

        mvc.perform(put("/api/users/"+id).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(update))).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("FARMER")).andExpect(jsonPath("$.password").doesNotExist());
        stored = users.findById(id).orElseThrow();
        assertEquals(originalHash,stored.getPassword());
        mvc.perform(get("/api/orders/me").header("Authorization",previousJwt)).andExpect(status().isForbidden());
        update.put("expectedVersion",stored.getAuthVersion());
        update.put("password","new-test-password-2026");
        mvc.perform(put("/api/users/"+id).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(update))).andExpect(status().isOk());
        assertTrue(encoder.matches("new-test-password-2026",users.findById(id).orElseThrow().getPassword()));
        mvc.perform(get("/api/users").header("Authorization",admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].password").doesNotExist())
                .andExpect(jsonPath("$[*].orders").doesNotExist());
    }

    @Test
    void blockingRevokesOldSessionsAndUnblockingDoesNotRestoreThem() throws Exception {
        String admin = token(user("ADMIN"));
        User buyer = user("BUYER");
        String oldJwt = token(buyer);
        long id = buyer.getId();
        mvc.perform(get("/api/orders/me").header("Authorization",oldJwt)).andExpect(status().isOk());
        mvc.perform(put("/api/users/"+id+"/status").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"blocked\":true,\"expectedVersion\":0}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("blocked"));
        mvc.perform(get("/api/orders/me").header("Authorization",oldJwt)).andExpect(status().isForbidden());
        mvc.perform(post("/api/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("username",buyer.getUsername(),"password",PASSWORD))))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/users/"+id+"/status").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"blocked\":false,\"expectedVersion\":0}")).andExpect(status().isConflict());
        mvc.perform(put("/api/users/"+id+"/status").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"blocked\":false,\"expectedVersion\":1}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("active"));
        mvc.perform(get("/api/orders/me").header("Authorization",oldJwt)).andExpect(status().isForbidden());
        mvc.perform(get("/api/orders/me").header("Authorization",token(users.findById(id).orElseThrow())))
                .andExpect(status().isOk());
    }

    @Test
    void adminAccountsAreProtectedAndPermanentAccountDeletionIsDisabled() throws Exception {
        User administrator = user("ADMIN");
        String admin = token(administrator);
        User buyer = user("BUYER");
        mvc.perform(get("/api/users").header("Authorization",token(buyer))).andExpect(status().isForbidden());
        mvc.perform(put("/api/users/"+administrator.getId()+"/status").header("Authorization",admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"blocked\":true,\"expectedVersion\":0}"))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/users/"+buyer.getId()).header("Authorization",admin)).andExpect(status().isConflict());
        assertTrue(users.existsById(buyer.getId()));
        String name = UUID.randomUUID().toString();
        mvc.perform(post("/api/users").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("username",name,"email",name+"@example.invalid",
                        "password",PASSWORD,"role","ADMIN")))).andExpect(status().isBadRequest());
    }

    @Test
    void duplicateUserAndInvalidProductInputsAreRejected() throws Exception {
        String admin = token(user("ADMIN"));
        String name = UUID.randomUUID().toString();
        createUser(admin,name,"BUYER");
        mvc.perform(post("/api/users").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("username",name,"email",name+"2@example.invalid",
                        "password",PASSWORD,"role","BUYER")))).andExpect(status().isConflict());
        mvc.perform(post("/api/products").header("Authorization",admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Invalid\",\"description\":\"Test\",\"price\":-1,\"stock\":-2}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/products").header("Authorization",token(user("BUYER"))).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Tomato\",\"description\":\"Test\",\"price\":12.50,\"stock\":5}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void productVersionRejectsStaleStockAfterCheckoutAndProtectsLinkedOrders() throws Exception {
        String admin = token(user("ADMIN"));
        JsonNode created = createProduct(admin);
        long id = created.get("id").asLong();
        long initial = created.get("version").asLong();
        orders.placeOrder(user("BUYER").getId(),List.of(id));
        Product updated = products.findById(id).orElseThrow();
        assertEquals(4,updated.getStock());
        assertTrue(updated.getVersion()>initial);
        Map<String,Object> edit = new HashMap<>(Map.of("name","Renamed","description","Fresh",
                "price",15,"stock",5,"expectedVersion",initial));
        mvc.perform(put("/api/products/"+id).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(edit))).andExpect(status().isConflict());
        assertEquals(4,products.findById(id).orElseThrow().getStock());
        edit.put("stock",0);
        edit.put("expectedVersion",updated.getVersion());
        mvc.perform(put("/api/products/"+id).header("Authorization",admin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(edit))).andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(0));
        long latest = products.findById(id).orElseThrow().getVersion();
        mvc.perform(delete("/api/products/"+id).header("Authorization",admin)
                .param("expectedVersion",String.valueOf(latest))).andExpect(status().isConflict());
        assertTrue(products.existsById(id));
    }

    @Test
    void unreferencedProductCanBeDeletedWithCurrentVersion() throws Exception {
        String admin = token(user("ADMIN"));
        JsonNode created = createProduct(admin);
        long id = created.get("id").asLong();
        mvc.perform(delete("/api/products/"+id).header("Authorization",admin)
                .param("expectedVersion",created.get("version").asText())).andExpect(status().isNoContent());
        assertFalse(products.existsById(id));
    }
}
