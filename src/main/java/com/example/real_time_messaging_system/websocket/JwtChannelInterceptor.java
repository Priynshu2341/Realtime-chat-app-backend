package com.example.real_time_messaging_system.websocket;

import com.example.real_time_messaging_system.security.CustomUserDetailsService;
import com.example.real_time_messaging_system.security.JwtUtility;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtChannelInterceptor implements ChannelInterceptor {

    private final JwtUtility jwtUtility;
    private final CustomUserDetailsService customUserDetailsService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {

        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        // Only intercept the CONNECT frame
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {

            String authHeader = accessor.getFirstNativeHeader("Authorization");

            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                log.warn("⚠️ WebSocket missing Authorization header");
                throw new MessagingException("Missing Authorization header");
            }

            String token = authHeader.substring(7);

            try {
                String email = jwtUtility.getUsernameFromToken(token);

                UserDetails user = customUserDetailsService.loadUserByUsername(email);

                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                user,
                                null,
                                user.getAuthorities()
                        );

                // Attach the user to the WebSocket session
                accessor.setUser(authentication);

                log.info("✅ WebSocket authenticated for user: {}", email);

            } catch (ExpiredJwtException e) {
                log.error("❌ WebSocket auth failed: Token Expired");
                // Throwing an exception sends an ERROR frame to the frontend
                throw new MessagingException("Token Expired");

            } catch (MalformedJwtException | io.jsonwebtoken.security.SignatureException e) {
                log.error("❌ WebSocket auth failed: Invalid Token");
                throw new MessagingException("Invalid Token");

            } catch (Exception e) {
                log.error("❌ WebSocket auth failed: Unknown error", e);
                throw new MessagingException("Authentication Failed");
            }
        }

        return message;
    }
}