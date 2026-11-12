package com.marketgrid.vendor.security;
import jakarta.servlet.*;import jakarta.servlet.http.*;import org.springframework.stereotype.Component;import org.springframework.web.filter.OncePerRequestFilter;import java.io.IOException;
@Component public class JwtFilter extends OncePerRequestFilter{private final JwtUtil jwt;public JwtFilter(JwtUtil j){jwt=j;}
protected void doFilterInternal(HttpServletRequest r,HttpServletResponse s,FilterChain c)throws ServletException,IOException{
String h=r.getHeader("Authorization");if(h!=null&&h.startsWith("Bearer ")&&jwt.valid(h.substring(7))){var x=jwt.parse(h.substring(7));r.setAttribute("userId",x.get("userId"));r.setAttribute("role",x.get("role"));r.setAttribute("vendorId",x.get("vendorId"));}c.doFilter(r,s);}}
