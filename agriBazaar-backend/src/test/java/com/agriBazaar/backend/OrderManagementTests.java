package com.agriBazaar.backend;

import com.agriBazaar.backend.config.AuthUtil;
import com.agriBazaar.backend.dto.OrderStatusRequest;
import com.agriBazaar.backend.entities.*;
import com.agriBazaar.backend.repositories.*;
import com.agriBazaar.backend.services.OrderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class OrderManagementTests {
    @Autowired MockMvc mvc;
    @Autowired AuthUtil auth;
    @Autowired UserRepository users;
    @Autowired ProductRepository products;
    @Autowired OrderRepository repository;
    @Autowired OrderService orders;

    private User user(String role) {
        String unique = UUID.randomUUID().toString();
        User user = new User();
        user.setUsername(unique);
        user.setEmail(unique + "@example.invalid");
        user.setPassword("test-only-password");
        user.setRole(role);
        return users.save(user);
    }

    private Long order(User owner) {
        Product product = new Product();
        product.setName("Test produce");
        product.setDescription("Test description");
        product.setPrice(15);
        product.setStock(5);
        product = products.save(product);
        return orders.placeOrder(owner.getId(), List.of(product.getId())).id();
    }

    private String token(User user) { return "Bearer " + auth.accessToken(user); }

    @Test
    void historyRequiresAuthenticationAndIsPaginatedAndOwnerScoped() throws Exception {
        User owner = user("BUYER");
        User other = user("BUYER");
        Long first = order(owner);
        Long second = order(owner);
        Long foreign = order(other);
        mvc.perform(get("/api/orders/me")).andExpect(status().isForbidden());
        mvc.perform(get("/api/orders/me").header("Authorization",token(owner)).param("size","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.orders.length()").value(1))
                .andExpect(jsonPath("$.orders[0].id").value(second.intValue()))
                .andExpect(jsonPath("$.orders[0].status").value("pending"))
                .andExpect(jsonPath("$.orders[0].user.password").doesNotExist())
                .andExpect(jsonPath("$.hasNext").value(true)).andExpect(jsonPath("$.totalOrders").value(2));
        mvc.perform(get("/api/orders/me").header("Authorization",token(owner)).param("page","1").param("size","1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.orders[0].id").value(first.intValue()))
                .andExpect(jsonPath("$.hasNext").value(false));
        mvc.perform(get("/api/orders/" + foreign).header("Authorization",token(owner))).andExpect(status().isNotFound());
        mvc.perform(get("/api/orders/me").header("Authorization",token(owner)).param("size","51")).andExpect(status().isBadRequest());
    }

    @Test
    void adminSessionAndStatusUpdateRejectBuyers() throws Exception {
        User owner = user("BUYER");
        User admin = user("ADMIN");
        Long id = order(owner);
        mvc.perform(get("/api/orders/admin/session").header("Authorization",token(owner))).andExpect(status().isForbidden());
        mvc.perform(get("/api/orders/admin/session").header("Authorization",token(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value(admin.getUsername()));
        mvc.perform(put("/api/orders/"+id+"/status").header("Authorization",token(owner))
                .contentType(MediaType.APPLICATION_JSON).content("{\"expectedStatus\":\"pending\",\"status\":\"processing\"}"))
                .andExpect(status().isForbidden());
        assertEquals(OrderStatus.PENDING,repository.findById(id).orElseThrow().getFulfillmentStatus());
    }

    @Test
    void transitionsPersistAndCustomerSeesThemWithoutChangingPayment() throws Exception {
        User owner = user("BUYER");
        User admin = user("ADMIN");
        Long id = order(owner);
        mvc.perform(put("/api/orders/"+id+"/status").header("Authorization",token(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"expectedStatus\":\"pending\",\"status\":\"processing\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("processing"))
                .andExpect(jsonPath("$.paymentStatus").value("unpaid"))
                .andExpect(jsonPath("$.statusUpdatedAt").exists());
        mvc.perform(get("/api/orders/"+id).header("Authorization",token(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("processing"));
        mvc.perform(put("/api/orders/"+id+"/status").header("Authorization",token(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"expectedStatus\":\"pending\",\"status\":\"processing\"}"))
                .andExpect(status().isConflict());
        orders.updateStatus(id,new OrderStatusRequest("processing","shipped"),admin);
        orders.updateStatus(id,new OrderStatusRequest("shipped","delivered"),admin);
        assertEquals(OrderStatus.DELIVERED,repository.findById(id).orElseThrow().getFulfillmentStatus());
        assertEquals("unpaid",orders.getOrderById(id,owner).orElseThrow().paymentStatus());
    }

    @Test
    void invalidTransitionsAndLegacyOrdersAreRejected() {
        User admin = user("ADMIN");
        Long id = order(user("BUYER"));
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
                () -> orders.updateStatus(id,new OrderStatusRequest("pending","delivered"),admin)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST,assertThrows(ResponseStatusException.class,
                () -> orders.updateStatus(id,new OrderStatusRequest("pending","paid"),admin)).getStatusCode());
        Order legacy = new Order();
        legacy.setUser(user("BUYER"));
        legacy.setProducts(List.of());
        legacy.setTotalAmount(50);
        legacy = repository.save(legacy);
        Long legacyId = legacy.getId();
        assertEquals(HttpStatus.CONFLICT,assertThrows(ResponseStatusException.class,
                () -> orders.updateStatus(legacyId,new OrderStatusRequest("unknown","processing"),admin)).getStatusCode());
        assertEquals(OrderStatus.UNKNOWN,repository.findById(legacyId).orElseThrow().getFulfillmentStatus());
    }

    @Test
    void concurrentAdminsCannotApplyTheSameTransitionTwice() throws Exception {
        User admin = user("ADMIN");
        Long id = order(user("BUYER"));
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> attempt = () -> {
            ready.countDown();
            assertTrue(start.await(10,TimeUnit.SECONDS));
            try {
                orders.updateStatus(id,new OrderStatusRequest("pending","processing"),admin);
                return 1;
            } catch (ResponseStatusException exception) {
                assertEquals(HttpStatus.CONFLICT,exception.getStatusCode());
                return 0;
            }
        };
        try {
            var a = executor.submit(attempt);
            var b = executor.submit(attempt);
            assertTrue(ready.await(10,TimeUnit.SECONDS));
            start.countDown();
            assertEquals(1,a.get(30,TimeUnit.SECONDS)+b.get(30,TimeUnit.SECONDS));
            assertEquals(OrderStatus.PROCESSING,repository.findById(id).orElseThrow().getFulfillmentStatus());
        } finally {start.countDown();executor.shutdownNow();}
    }
}
