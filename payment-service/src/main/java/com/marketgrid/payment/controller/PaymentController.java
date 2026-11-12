package com.marketgrid.payment.controller;

import com.marketgrid.payment.entity.Payment;
import com.marketgrid.payment.repository.PaymentRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentRepository repository;

    public PaymentController(PaymentRepository repository) {
        this.repository = repository;
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody PaymentRequest request, HttpServletRequest servletRequest) {
        Object userId = servletRequest.getAttribute("userId");
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Login required"));
        }

        Payment payment = new Payment();
        payment.setOrderId(request.orderId());
        payment.setUserId(Long.valueOf(userId.toString()));
        payment.setAmount(request.amount());
        payment.setCurrency(request.currency() == null || request.currency().isBlank() ? "INR" : request.currency());
        payment.setMethod(request.method() == null || request.method().isBlank() ? "CARD" : request.method());
        payment.setStatus("SUCCESS");

        return ResponseEntity.ok(repository.save(payment));
    }

    @GetMapping("/my")
    public ResponseEntity<?> myPayments(HttpServletRequest request) {
        Object userId = request.getAttribute("userId");
        if (userId == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(repository.findByUserId(Long.valueOf(userId.toString())));
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {
        return repository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<?> updateStatus(@PathVariable Long id, @RequestParam String status) {
        return repository.findById(id)
                .map(payment -> {
                    payment.setStatus(status.toUpperCase());
                    return ResponseEntity.ok(repository.save(payment));
                })
                .orElse(ResponseEntity.notFound().build());
    }

    public record PaymentRequest(Long orderId, BigDecimal amount, String method, String currency) {}
}
