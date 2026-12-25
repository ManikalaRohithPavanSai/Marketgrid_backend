package com.marketgrid.vendor.controller;

import com.marketgrid.vendor.entity.Vendor;
import com.marketgrid.vendor.repository.VendorRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/vendors")
public class VendorController {
    private final VendorRepository repository;

    public VendorController(VendorRepository repository) {
        this.repository = repository;
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody Vendor vendor, HttpServletRequest request) {
        if (!isAdmin(request)) return forbidden(request);
        if (repository.findByEmail(vendor.getEmail()).isPresent()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Vendor email already exists"));
        }
        return ResponseEntity.ok(repository.save(vendor));
    }

    @GetMapping
    public Object all() {
        return repository.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> one(@PathVariable Long id) {
        return repository.findById(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(
            @PathVariable Long id,
            @RequestBody Vendor input,
            HttpServletRequest request) {
        if (!isAdmin(request)) return forbidden(request);
        return repository.findById(id).map(vendor -> {
            vendor.setName(input.getName());
            vendor.setContactNumber(input.getContactNumber());
            return ResponseEntity.ok(repository.save(vendor));
        }).orElse(ResponseEntity.notFound().build());
    }

    private static boolean isAdmin(HttpServletRequest request) {
        return "ADMIN".equals(request.getAttribute("role"));
    }

    private static ResponseEntity<Map<String, String>> forbidden(HttpServletRequest request) {
        boolean authenticated = request.getAttribute("userId") != null;
        return ResponseEntity.status(authenticated ? 403 : 401)
                .body(Map.of("message", authenticated ? "Administrator access required" : "Sign in to continue"));
    }
}
