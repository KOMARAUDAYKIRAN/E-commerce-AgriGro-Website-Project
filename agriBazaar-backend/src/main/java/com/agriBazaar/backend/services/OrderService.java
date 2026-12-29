package com.agriBazaar.backend.services;

import com.agriBazaar.backend.dto.CheckoutRequest;
import com.agriBazaar.backend.dto.OrderResponse;
import com.agriBazaar.backend.dto.OrderHistoryResponse;
import com.agriBazaar.backend.dto.OrderStatusRequest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import com.agriBazaar.backend.entities.*;
import com.agriBazaar.backend.repositories.*;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final CartRepository cartRepository;
    private final EntityManager entityManager;

    @Transactional
    public OrderResponse placeOrder(Long userId, List<Long> productIds) {
        if (productIds == null || productIds.isEmpty() || productIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid product IDs are required");
        }
        Map<Long, Integer> quantities = new TreeMap<>();
        for (Long id : productIds) {
            if (quantities.put(id, 1) != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use checkout for quantities");
            }
        }
        return OrderResponse.from(createOrder(findUser(userId), quantities, null));
    }

    @Transactional
    public OrderResponse checkout(Long userId, CheckoutRequest request) {
        if (request == null || request.quantities() == null || request.quantities().isEmpty()
                || request.expectedTotal() == null || request.expectedTotal().signum() < 0
                || request.quantities().entrySet().stream().anyMatch(e -> e.getKey() == null
                    || e.getKey() <= 0 || e.getValue() == null || e.getValue() <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review your cart before checkout");
        }
        // Acquire the same user lock as every cart write before reading the cart.
        userRepository.lockUserId(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Cart cart = cartRepository.findByUserId(userId)
                .orElseThrow(() -> conflict("Cart is empty"));
        Map<Long, Integer> quantities = new TreeMap<>();
        // Read only cart IDs and quantities while holding the user lock. Loading CartItem
        // entities here would also load versioned Products before their write locks.
        List<Object[]> rows = entityManager.createQuery(
                "select p.id, i.quantity from CartItem i left join i.product p where i.cart.id = :cartId",
                Object[].class).setParameter("cartId",cart.getId()).getResultList();
        for (Object[] item : rows) {
            Long productId = (Long) item[0];
            int quantity = (Integer) item[1];
            if (productId == null || quantity <= 0) throw conflict("Invalid cart item");
            try {
                quantities.merge(productId, quantity, Math::addExact);
            } catch (ArithmeticException ex) {
                throw conflict("Cart quantity is too large");
            }
        }
        if (quantities.isEmpty() || !quantities.equals(request.quantities())) {
            throw conflict("Cart changed. Review it again before placing an order");
        }

        Order order = createOrder(cart.getUser(), quantities, request.expectedTotal());
        cart.getItems().clear(); // orphan removal; committed atomically with order and stock
        return OrderResponse.from(order);
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Order createOrder(User user, Map<Long, Integer> quantities, BigDecimal expectedTotal) {
        List<Product> products = new ArrayList<>();
        List<OrderLine> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        // A stable lock order reduces deadlocks when different carts share products.
        for (var entry : new TreeMap<>(quantities).entrySet()) {
            Product product = productRepository.findByIdForUpdate(entry.getKey())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
            int quantity = entry.getValue();
            if (product.getExpectedHarvestDate()!=null) throw conflict("Preorder listings cannot be purchased through checkout");
            if (product.getStock() < quantity) throw conflict("Insufficient product stock");
            if (!Double.isFinite(product.getPrice()) || product.getPrice() < 0 || product.getName() == null) {
                throw conflict("Product price or details are not available");
            }
            BigDecimal unitPrice = BigDecimal.valueOf(product.getPrice()).setScale(2, RoundingMode.HALF_UP);
            if (unitPrice.precision() > 19) throw conflict("Product price is too large");
            OrderLine line = new OrderLine(product.getId(), product.getName(), quantity, unitPrice);
            products.add(product);
            lines.add(line);
            total = total.add(line.lineTotal());
        }
        if (total.precision() > 19) throw conflict("Order total is too large");
        if (expectedTotal != null && total.compareTo(expectedTotal) != 0) {
            throw conflict("Prices changed. Review your cart again before placing an order");
        }
        for (int i = 0; i < products.size(); i++) {
            Product product = products.get(i);
            product.setStock(product.getStock() - lines.get(i).getQuantity());
        }
        Order order = new Order();
        order.setUser(user);
        order.setProducts(products);
        order.setLines(lines);
        order.setTotalAmount(total.doubleValue()); // legacy field; new receipts calculate exact totals from stored lines
        order.setOrderDate(LocalDateTime.now());
        order.setFulfillmentStatus(OrderStatus.PENDING);
        order.setStatusUpdatedAt(order.getOrderDate());
        return orderRepository.save(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAll(Sort.by(Sort.Direction.DESC, "id")).stream().map(OrderResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public Optional<OrderResponse> getOrderById(Long id, User actor) {
        return orderRepository.findById(id)
                .filter(order -> "ADMIN".equalsIgnoreCase(actor.getRole())
                        || (order.getUser() != null && actor.getId().equals(order.getUser().getId())))
                .map(OrderResponse::from);
    }

    @Transactional(readOnly = true)
    public OrderHistoryResponse getMyOrders(User actor, int page, int size) {
        if (page < 0 || size < 1 || size > 50 || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid pagination");
        }
        var result = orderRepository.findByUserId(actor.getId(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
        return OrderHistoryResponse.from(result.map(OrderResponse::from));
    }

    @Transactional
    public OrderResponse updateStatus(Long id, OrderStatusRequest request, User actor) {
        if (actor == null || !"ADMIN".equalsIgnoreCase(actor.getRole())) {
            throw new AccessDeniedException("Admin access required");
        }
        if (request == null || request.expectedStatus() == null || request.status() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current and next status are required");
        }
        OrderStatus expected = parseStatus(request.expectedStatus());
        OrderStatus target = parseStatus(request.status());
        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getFulfillmentStatus() != expected) {
            throw conflict("Order status changed. Refresh before updating");
        }
        if (expected.next() != target) {
            throw conflict("Status must progress one step at a time; historical and delivered orders cannot be changed");
        }
        order.setFulfillmentStatus(target);
        order.setStatusUpdatedAt(LocalDateTime.now());
        return OrderResponse.from(order);
    }

    private OrderStatus parseStatus(String status) {
        try {
            return OrderStatus.valueOf(status.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown fulfillment status");
        }
    }

    private ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }
}
