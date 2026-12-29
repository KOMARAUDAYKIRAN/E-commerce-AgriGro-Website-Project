package com.agriBazaar.backend;

import com.agriBazaar.backend.dto.CheckoutRequest;
import com.agriBazaar.backend.dto.OrderResponse;
import com.agriBazaar.backend.entities.Product;
import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.repositories.ProductRepository;
import com.agriBazaar.backend.repositories.UserRepository;
import com.agriBazaar.backend.services.CartService;
import com.agriBazaar.backend.services.OrderService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class OrderCheckoutTests {
    @Autowired private OrderService orders;
    @Autowired private CartService carts;
    @Autowired private UserRepository users;
    @Autowired private ProductRepository products;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper json;

    private User buyer() {
        String unique = UUID.randomUUID().toString();
        User user = new User();
        user.setUsername(unique);
        user.setEmail(unique + "@example.invalid");
        user.setPassword("test-only-secret");
        user.setRole("BUYER");
        return users.save(user);
    }

    private Product product(int stock, double price) {
        Product product = new Product();
        product.setName("Test crop " + UUID.randomUUID());
        product.setDescription("Test item");
        product.setPrice(price);
        product.setStock(stock);
        return products.save(product);
    }

    private CheckoutRequest request(Product product, int quantity, String total) {
        return new CheckoutRequest(Map.of(product.getId(), quantity), new BigDecimal(total));
    }

    private int stock(Product product) {
        return products.findById(product.getId()).orElseThrow().getStock();
    }

    private int cartCount(User user) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM cart_item i JOIN cart c ON c.id=i.cart_id WHERE c.user_id=?",
                Integer.class, user.getId());
    }

    @Test
    void quantitiesAndPricesAreStoredAndCartIsCleared() throws Exception {
        User user = buyer();
        Product product = product(6, 12.35);
        carts.addItemToCart(user.getId(), product.getId(), 1);
        carts.addItemToCart(user.getId(), product.getId(), 2);

        OrderResponse receipt = orders.checkout(user.getId(), request(product, 3, "37.05"));
        assertNotNull(receipt.id());
        assertEquals(3, stock(product));
        assertEquals(0, cartCount(user));
        assertEquals(0, new BigDecimal("37.05").compareTo(receipt.totalAmount()));
        assertEquals(3, receipt.items().getFirst().quantity());
        assertEquals("unpaid", receipt.paymentStatus());

        // Subsequent catalog changes cannot modify the saved receipt.
        Product changed = products.findById(product.getId()).orElseThrow();
        changed.setName("Renamed");
        changed.setPrice(99);
        products.save(changed);
        var reread = orders.getOrderById(receipt.id(), user).orElseThrow();
        assertEquals(product.getName(), reread.items().getFirst().productName());
        assertEquals(0, new BigDecimal("12.35").compareTo(reread.items().getFirst().unitPrice()));
        assertTrue(orders.getOrderById(receipt.id(), buyer()).isEmpty());
        assertFalse(json.writeValueAsString(reread).contains("test-only-secret"));
        assertFalse(json.writeValueAsString(reread).contains("password"));
    }

    @Test
    void priceChangeAndInsufficientStockDoNotEmptyCartOrDeductStock() {
        User user = buyer();
        Product first = product(5, 10);
        Product second = product(1, 15);
        carts.addItemToCart(user.getId(), first.getId(), 2);
        carts.addItemToCart(user.getId(), second.getId(), 2);
        var request = new CheckoutRequest(Map.of(first.getId(), 2, second.getId(), 2), new BigDecimal("50.00"));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> orders.checkout(user.getId(), request)).getStatusCode());
        assertEquals(5, stock(first));
        assertEquals(1, stock(second));
        assertEquals(2, cartCount(user));

        User other = buyer();
        carts.addItemToCart(other.getId(), first.getId(), 2);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> orders.checkout(other.getId(), request(first, 2, "1.00"))).getStatusCode());
        assertEquals(5, stock(first));
        assertEquals(1, cartCount(other));
    }

    @Test
    void changedQuantitiesRequireAnotherReview() {
        User user = buyer();
        Product product = product(4, 10);
        carts.addItemToCart(user.getId(), product.getId(), 2);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> orders.checkout(user.getId(), request(product, 1, "10.00"))).getStatusCode());
        assertEquals(4, stock(product));
        assertEquals(1, cartCount(user));
    }

    @Test
    void catalogProductDoesNotExposeFarmerPasswordOrOrderGraph() throws Exception {
        Product product = product(2, 10);
        product.setFarmer(buyer());
        String serialized = json.writeValueAsString(product);
        assertFalse(serialized.contains("test-only-secret"));
        assertFalse(serialized.contains("\"password\""));
        assertFalse(serialized.contains("\"orders\""));
        assertFalse(serialized.contains("\"cart\""));
    }

    @Test
    void concurrentBuyersCannotOversellTheLastUnit() throws Exception {
        User first = buyer();
        User second = buyer();
        Product product = product(1, 10);
        carts.addItemToCart(first.getId(), product.getId(), 1);
        carts.addItemToCart(second.getId(), product.getId(), 1);
        assertEquals(1, race(first, second, request(product, 1, "10.00")));
        assertEquals(0, stock(product));
        assertEquals(1, cartCount(first) + cartCount(second));
    }

    @Test
    void concurrentBuyersBothSucceedWhenStockIsSufficient() throws Exception {
        User first = buyer();
        User second = buyer();
        Product product = product(2, 10);
        carts.addItemToCart(first.getId(), product.getId(), 1);
        carts.addItemToCart(second.getId(), product.getId(), 1);
        assertEquals(2, race(first, second, request(product, 1, "10.00")));
        assertEquals(0, stock(product));
        assertEquals(0, cartCount(first) + cartCount(second));
    }

    @Test
    void duplicateCheckoutOfSameCartSucceedsOnlyOnce() throws Exception {
        User user = buyer();
        Product product = product(5, 10);
        carts.addItemToCart(user.getId(), product.getId(), 2);
        assertEquals(1, race(user, user, request(product, 2, "20.00")));
        assertEquals(3, stock(product));
        assertEquals(0, cartCount(user));
    }

    @Test
    void legacyEndpointStillWorksAndRejectsDuplicates() {
        User user = buyer();
        Product product = product(2, 10);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> orders.placeOrder(user.getId(), List.of(product.getId(), product.getId()))).getStatusCode());
        assertEquals(2, stock(product));
        assertEquals(1, orders.placeOrder(user.getId(), List.of(product.getId())).items().getFirst().quantity());
        assertEquals(1, stock(product));
    }

    private int race(User first, User second, CheckoutRequest request) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Integer> a = executor.submit(() -> attempt(first, request, ready, start));
            Future<Integer> b = executor.submit(() -> attempt(second, request, ready, start));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            return a.get(30, TimeUnit.SECONDS) + b.get(30, TimeUnit.SECONDS);
        } finally {
            start.countDown();
            executor.shutdownNow();
        }
    }

    private int attempt(User user, CheckoutRequest request, CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        assertTrue(start.await(10, TimeUnit.SECONDS));
        try {
            orders.checkout(user.getId(), request);
            return 1;
        } catch (ResponseStatusException ex) {
            assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
            return 0;
        }
    }
}
