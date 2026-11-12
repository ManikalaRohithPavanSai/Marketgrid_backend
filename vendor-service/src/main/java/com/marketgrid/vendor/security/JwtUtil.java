package com.marketgrid.vendor.security;
import io.jsonwebtoken.*;import io.jsonwebtoken.security.Keys;import org.springframework.stereotype.Component;import java.nio.charset.StandardCharsets;import java.util.Date;
@Component public class JwtUtil{private final String secret="${jwt.secret:MarketGridSuperSecretKeyForDemoOnlyChangeMe123456789}";
private javax.crypto.SecretKey key(){return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));}
public Claims parse(String t){return Jwts.parser().verifyWith(key()).build().parseSignedClaims(t).getPayload();}
public boolean valid(String t){try{return parse(t).getExpiration().after(new Date());}catch(Exception e){return false;}}}
