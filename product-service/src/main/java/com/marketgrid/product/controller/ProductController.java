package com.marketgrid.product.controller;

import com.marketgrid.product.entity.Product;
import com.marketgrid.product.repository.ProductRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductRepository repository;

    public ProductController(ProductRepository repository) {
        this.repository = repository;
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody Product product, HttpServletRequest request) {
        if (product.getVendorId() == null || product.getVendorId() <= 0) {
            return ResponseEntity.badRequest().body(Map.of("message", "Choose a valid store for this product"));
        }
        if (!canManageVendor(request, product.getVendorId())) return forbidden(request);
        return ResponseEntity.ok(repository.save(product));
    }

    @GetMapping
    public List<Product> all() {
        return repository.findAll();
    }

    @GetMapping("/vendor/{id}")
    public List<Product> byVendor(@PathVariable Long id) {
        return repository.findByVendorId(id);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> one(@PathVariable Long id) {
        return repository.findById(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(
            @PathVariable Long id,
            @RequestBody Product input,
            HttpServletRequest request) {
        return repository.findById(id).map(product -> {
            if (!canManageVendor(request, product.getVendorId())) return forbidden(request);
            product.setName(input.getName());
            product.setPrice(input.getPrice());
            product.setStockQuantity(input.getStockQuantity());
            return ResponseEntity.ok(repository.save(product));
        }).orElse(ResponseEntity.notFound().build());
    }

    private static boolean canManageVendor(HttpServletRequest request, Long requestedVendorId) {
        String role = (String) request.getAttribute("role");
        if ("ADMIN".equals(role)) return true;
        Object vendorId = request.getAttribute("vendorId");
        return "VENDOR".equals(role)
                && vendorId != null
                && requestedVendorId != null
                && vendorId.toString().equals(requestedVendorId.toString());
    }

    private static ResponseEntity<Map<String, String>> forbidden(HttpServletRequest request) {
        boolean authenticated = request.getAttribute("userId") != null;
        return ResponseEntity.status(authenticated ? 403 : 401)
                .body(Map.of("message", authenticated ? "You cannot manage this store's products" : "Sign in to continue"));
    }
}
