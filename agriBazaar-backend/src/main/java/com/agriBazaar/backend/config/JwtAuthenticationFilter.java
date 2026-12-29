package com.agriBazaar.backend.config;

import com.agriBazaar.backend.entities.User;
import com.agriBazaar.backend.repositories.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RequiredArgsConstructor
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final AuthUtil authUtil;
    private final UserRepository userRepository;
    private final AdminHostPolicy adminHostPolicy;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String authHeader=request.getHeader("Authorization");

        if(authHeader==null || !authHeader.startsWith("Bearer ")){
            filterChain.doFilter(request,response);
            return;
        }

        String token=authHeader.substring(7);
        if (token.length() > 4096) {
            filterChain.doFilter(request,response);
            return;
        }
        try {
            Claims claims = authUtil.parseToken(token);
            Long userId = Long.valueOf(claims.get("userId", String.class));
            Long version = claims.get("authVersion", Long.class);
            if (version != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                User user = userRepository.findById(userId).orElse(null);
                if (user != null && !user.isBlocked() && user.getAuthVersion() == version
                        && user.getUsername().equals(claims.getSubject())
                        && adminHostPolicy.permits(user, request.getServerName())) {
                    var authentication = new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
        } catch (io.jsonwebtoken.JwtException | IllegalArgumentException e) {
            log.debug("Rejected invalid JWT: {}", e.getClass().getSimpleName());
            SecurityContextHolder.clearContext();
        }
        filterChain.doFilter(request,response);
    }
}
