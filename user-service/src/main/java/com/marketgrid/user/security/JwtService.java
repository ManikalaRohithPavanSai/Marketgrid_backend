package com.marketgrid.user.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {
    private final String secret = "${jwt.secret:MarketGridSuperSecretKeyForDemoOnlyChangeMe123456789}";
    public String generate(Long userId,String email,String role,Long vendorId) {
        var key=Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder().subject(email).claim("userId",userId).claim("role",role)
            .claim("vendorId",vendorId).issuedAt(new Date())
            .expiration(new Date(System.currentTimeMillis()+86400000))
            .signWith(key).compact();
    }
}
