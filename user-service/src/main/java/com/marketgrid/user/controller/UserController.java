package com.marketgrid.user.controller;

import com.marketgrid.user.dto.*;
import com.marketgrid.user.entity.User;
import com.marketgrid.user.repository.UserRepository;
import com.marketgrid.user.security.JwtService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController @RequestMapping("/api/users")
public class UserController {
 private final UserRepository repo; private final PasswordEncoder encoder; private final JwtService jwt;
 public UserController(UserRepository repo,PasswordEncoder encoder,JwtService jwt){this.repo=repo;this.encoder=encoder;this.jwt=jwt;}

 @PostMapping("/register")
 public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest r){
   if(repo.findByEmail(r.email()).isPresent()) return ResponseEntity.badRequest().body(Map.of("message","Email already registered"));
   User u=new User();u.setName(r.name());u.setEmail(r.email());u.setPassword(encoder.encode(r.password()));u.setRole("CUSTOMER");repo.save(u);
   return ResponseEntity.ok(Map.of("message","User registered","userId",u.getId()));
 }
 @PostMapping("/login")
 public ResponseEntity<?> login(@Valid @RequestBody LoginRequest r){
   return repo.findByEmail(r.email()).map(u->{
     if(!encoder.matches(r.password(),u.getPassword())) return ResponseEntity.status(401).body(Map.of("message","Invalid credentials"));
     return ResponseEntity.ok(Map.of("token",jwt.generate(u.getId(),u.getEmail(),u.getRole(),u.getVendorId()),"userId",u.getId(),"role",u.getRole()));
   }).orElseGet(()->ResponseEntity.status(401).body(Map.of("message","Invalid credentials")));
 }
 @GetMapping("/{id}") public ResponseEntity<?> get(@PathVariable Long id){return repo.findById(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());}
}
