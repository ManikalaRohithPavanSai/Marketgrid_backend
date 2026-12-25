package com.marketgrid.payment.controller;

import com.marketgrid.payment.entity.Payment;
import com.marketgrid.payment.client.OrderClient;
import com.marketgrid.payment.repository.PaymentRepository;
import jakarta.servlet.http.HttpServletRequest;
import feign.FeignException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentRepository repository;
    private final OrderClient orderClient;

    public PaymentController(PaymentRepository repository, OrderClient orderClient) {
        this.repository = repository;
        this.orderClient = orderClient;
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody PaymentRequest request, HttpServletRequest servletRequest) {
        if (!isCustomerOrAdmin(servletRequest)) return forbidden(servletRequest);
        if (request.orderId() == null || request.orderId() <= 0
                || request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            return ResponseEntity.badRequest().body(Map.of("message", "A valid order and payment amount are required"));
        }
        Map<String, Object> order;
        try {
            String authorization = servletRequest.getHeader("Authorization");
            if (authorization == null) return forbidden(servletRequest);
            order = orderClient.getById(request.orderId(), authorization);
        } catch (FeignException exception) {
            if (exception.status() == 404) return ResponseEntity.notFound().build();
            if (exception.status() == 401 || exception.status() == 403) return forbidden(servletRequest);
            return ResponseEntity.status(502).body(Map.of("message", "Order details could not be verified"));
        }
        Object totalAmount = order.get("totalAmount");
        if (totalAmount == null) {
            return ResponseEntity.status(502).body(Map.of("message", "Order details could not be verified"));
        }
        BigDecimal orderTotal;
        try {
            orderTotal = new BigDecimal(totalAmount.toString());
        } catch (NumberFormatException exception) {
            return ResponseEntity.status(502).body(Map.of("message", "Order details could not be verified"));
        }
        if (request.amount().compareTo(orderTotal) != 0) {
            return ResponseEntity.badRequest().body(Map.of("message", "Payment amount must match the order total"));
        }

        Payment payment = new Payment();
        payment.setOrderId(request.orderId());
        payment.setUserId(userId(servletRequest));
        payment.setAmount(request.amount());
        payment.setCurrency(request.currency() == null || request.currency().isBlank() ? "INR" : request.currency());
        payment.setMethod(request.method() == null || request.method().isBlank() ? "CARD" : request.method());
        payment.setStatus("PENDING");

        return ResponseEntity.ok(repository.save(payment));
    }

    @GetMapping
    public ResponseEntity<?> allPayments(HttpServletRequest request) {
        if (!isAdmin(request)) return forbidden(request);
        return ResponseEntity.ok(repository.findAll());
    }

    @GetMapping("/my")
    public ResponseEntity<?> myPayments(HttpServletRequest request) {
        if (!isCustomerOrAdmin(request)) return forbidden(request);
        if (isAdmin(request)) return ResponseEntity.ok(repository.findAll());
        return ResponseEntity.ok(repository.findByUserId(userId(request)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id, HttpServletRequest request) {
        if (!isCustomerOrAdmin(request)) return forbidden(request);
        return repository.findById(id)
                .<ResponseEntity<?>>map(payment -> {
                    if (!isAdmin(request) && !userId(request).equals(payment.getUserId())) return forbidden(request);
                    return ResponseEntity.ok(payment);
                })
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(
            @PathVariable Long id,
            @RequestParam String status,
            HttpServletRequest request) {
        if (!isAdmin(request)) return forbidden(request);
        return repository.findById(id)
                .map(payment -> {
                    payment.setStatus(status.toUpperCase());
                    return ResponseEntity.ok(repository.save(payment));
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
                .body(Map.of("message", authenticated ? "Your account cannot access this payment" : "Sign in to continue"));
    }

    public record PaymentRequest(Long orderId, BigDecimal amount, String method, String currency) {}
}
