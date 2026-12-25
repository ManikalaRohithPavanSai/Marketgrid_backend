package com.marketgrid.order.controller;

import com.marketgrid.order.client.ProductClient;
import com.marketgrid.order.entity.Order;
import com.marketgrid.order.entity.OrderItem;
import com.marketgrid.order.repository.OrderRepository;
import feign.FeignException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderRepository repository;
    private final ProductClient productClient;

    public OrderController(OrderRepository repository, ProductClient productClient) {
        this.repository = repository;
        this.productClient = productClient;
    }

    @PostMapping
    public ResponseEntity<?> place(@Valid @RequestBody PlaceOrderRequest body, HttpServletRequest request) {
        if (!isCustomerOrAdmin(request)) return forbidden(request);
        Object authenticatedUserId = request.getAttribute("userId");
        List<Map<String, Object>> requestedItems = body.items().stream()
                .map(item -> {
                    Map<String, Object> requested = new java.util.HashMap<>();
                    requested.put("productId", item.productId());
                    requested.put("quantity", item.quantity());
                    if (item.offerId() != null) requested.put("offerId", item.offerId());
                    return requested;
                })
                .toList();
        Map<String, Object> reservation;
        try {
            reservation = productClient.reserve(
                    request.getHeader("Authorization"),
                    Map.of("userId", authenticatedUserId, "items", requestedItems));
        } catch (FeignException.BadRequest exception) {
            return ResponseEntity.badRequest().body(Map.of("message", "One or more products are unavailable."));
        } catch (FeignException exception) {
            return ResponseEntity.status(502).body(Map.of("message", "Product availability could not be verified."));
        }

        Order order = new Order();
        order.setUserId(Long.valueOf(authenticatedUserId.toString()));
        order.setTotalAmount(new BigDecimal(reservation.get("total").toString()));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> reservedItems = (List<Map<String, Object>>) reservation.get("items");
        for (Map<String, Object> item : reservedItems) {
            OrderItem orderItem = new OrderItem();
            orderItem.setProductId(Long.valueOf(item.get("productId").toString()));
            orderItem.setVendorId(Long.valueOf(item.get("vendorId").toString()));
            orderItem.setProductName(item.get("name").toString());
            orderItem.setQuantity(Integer.valueOf(item.get("quantity").toString()));
            orderItem.setUnitPrice(new BigDecimal(item.get("unitPrice").toString()));
            orderItem.setLineTotal(new BigDecimal(item.get("lineTotal").toString()));
            order.add(orderItem);
        }
        return ResponseEntity.ok(repository.save(order));
    }

    @GetMapping
    public ResponseEntity<?> all(HttpServletRequest request) {
        if (!isAdmin(request)) return forbidden(request);
        return ResponseEntity.ok(repository.findAll());
    }

    @GetMapping("/my")
    public ResponseEntity<?> mine(HttpServletRequest request) {
        if (!isCustomerOrAdmin(request)) return forbidden(request);
        Long userId = userId(request);
        if ("ADMIN".equals(request.getAttribute("role"))) return ResponseEntity.ok(repository.findAll());
        return ResponseEntity.ok(repository.findByUserId(userId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> one(@PathVariable Long id, HttpServletRequest request) {
        if (!isCustomerOrAdmin(request)) return forbidden(request);
        return repository.findById(id)
                .<ResponseEntity<?>>map(order -> {
                    if (!isAdmin(request) && !userId(request).equals(order.getUserId())) return forbidden(request);
                    return ResponseEntity.ok(order);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<?> status(
            @PathVariable Long id,
            @RequestParam String value,
            HttpServletRequest request) {
        if (!isAdmin(request)) return forbidden(request);
        return repository.findById(id)
                .map(order -> {
                    order.setOrderStatus(value.toUpperCase());
                    return ResponseEntity.ok(repository.save(order));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    private static Long userId(HttpServletRequest request) {
        Object value = request.getAttribute("userId");
        if (value == null) return null;
        try {
            return Long.valueOf(value.toString());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static boolean isAdmin(HttpServletRequest request) {
        return "ADMIN".equals(request.getAttribute("role"));
    }

    private static boolean isCustomerOrAdmin(HttpServletRequest request) {
        Object role = request.getAttribute("role");
        return userId(request) != null && ("CUSTOMER".equals(role) || "ADMIN".equals(role));
    }

    private static ResponseEntity<Map<String, String>> forbidden(HttpServletRequest request) {
        boolean authenticated = userId(request) != null;
        return ResponseEntity.status(authenticated ? 403 : 401)
                .body(Map.of("message", authenticated ? "Your account cannot access this order" : "Sign in to continue"));
    }

    public record PlaceOrderRequest(@NotEmpty List<@Valid OrderItemRequest> items) {}

    public record OrderItemRequest(
            @NotNull @Positive Long productId,
            @NotNull @Positive Integer quantity,
            @Positive Long offerId) {}
}
