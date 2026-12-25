package com.marketgrid.user.controller;

import com.marketgrid.user.dto.LoginRequest;
import com.marketgrid.user.dto.RegisterRequest;
import com.marketgrid.user.entity.User;
import com.marketgrid.user.repository.UserRepository;
import com.marketgrid.user.security.JwtService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private static final Set<String> ROLES = Set.of("CUSTOMER", "VENDOR", "ADMIN");

    private final UserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UserController(UserRepository repository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest request) {
        if (repository.findByEmail(request.email()).isPresent()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email already registered"));
        }

        User user = new User();
        user.setName(request.name());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("CUSTOMER");
        repository.save(user);
        return ResponseEntity.ok(Map.of("message", "User registered", "userId", user.getId()));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest request) {
        return repository.findByEmail(request.email())
                .filter(user -> passwordEncoder.matches(request.password(), user.getPassword()))
                .<ResponseEntity<?>>map(user -> ResponseEntity.ok(Map.of(
                        "token", jwtService.generate(user.getId(), user.getEmail(), user.getRole(), user.getVendorId()),
                        "userId", user.getId(),
                        "role", user.getRole())))
                .orElseGet(() -> ResponseEntity.status(401).body(Map.of("message", "Invalid credentials")));
    }

    @GetMapping
    public ResponseEntity<?> listUsers(HttpServletRequest request) {
        if (!isAdmin(request)) return forbidden(request);
        List<UserResponse> users = repository.findAll().stream().map(UserResponse::from).toList();
        return ResponseEntity.ok(users);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getUser(@PathVariable Long id, HttpServletRequest request) {
        if (!isAdmin(request) && !id.equals(userId(request))) return forbidden(request);
        var user = repository.findById(id);
        if (user.isEmpty()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(UserResponse.from(user.get()));
    }

    @PutMapping("/{id}/role")
    public ResponseEntity<?> updateRole(
            @PathVariable Long id,
            @Valid @RequestBody RoleUpdateRequest update,
            HttpServletRequest request) {
        if (!isAdmin(request)) return forbidden(request);
        if (id.equals(userId(request))) {
            return ResponseEntity.badRequest().body(Map.of("message", "Use another administrator to change your own role"));
        }

        String role = update.role().trim().toUpperCase(Locale.ROOT);
        if (!ROLES.contains(role)) {
            return ResponseEntity.badRequest().body(Map.of("message", "Role must be CUSTOMER, VENDOR, or ADMIN"));
        }
        if ("VENDOR".equals(role) && (update.vendorId() == null || update.vendorId() <= 0)) {
            return ResponseEntity.badRequest().body(Map.of("message", "A vendor account must be linked to a store"));
        }

        var user = repository.findById(id);
        if (user.isEmpty()) return ResponseEntity.notFound().build();
        User updated = user.get();
        updated.setRole(role);
        updated.setVendorId("VENDOR".equals(role) ? update.vendorId() : null);
        return ResponseEntity.ok(UserResponse.from(repository.save(updated)));
    }

    private static Long userId(HttpServletRequest request) {
        Object value = request.getAttribute("userId");
        if (value == null) return null;
        try {
            return Long.valueOf(value.toString());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static boolean isAdmin(HttpServletRequest request) {
        return "ADMIN".equals(request.getAttribute("role"));
    }

    private static ResponseEntity<Map<String, String>> forbidden(HttpServletRequest request) {
        if (userId(request) != null) {
            return ResponseEntity.status(403).body(Map.of("message", "You do not have permission to manage this account"));
        }
        return ResponseEntity.status(401).body(Map.of("message", "Sign in to continue"));
    }

    public record RoleUpdateRequest(@NotBlank String role, Long vendorId) {}

    public record UserResponse(Long id, String name, String email, String role, Long vendorId, LocalDateTime createdAt) {
        static UserResponse from(User user) {
            return new UserResponse(
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getRole(),
                    user.getVendorId(),
                    user.getCreatedAt());
        }
    }
}
