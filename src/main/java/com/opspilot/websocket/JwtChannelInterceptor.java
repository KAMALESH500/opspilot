package com.opspilot.websocket;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

import java.util.List;

/** Authenticates STOMP CONNECT frames using the same JWT as the REST API ("Authorization: Bearer ..."). */
@Component
public class JwtChannelInterceptor implements ChannelInterceptor {
    private final JwtDecoder decoder;

    public JwtChannelInterceptor(JwtDecoder decoder) { this.decoder = decoder; }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) return message;

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header == null || !header.startsWith("Bearer ")) throw new MessagingException("Missing bearer token");
            try {
                Jwt jwt = decoder.decode(header.substring(7));
                String role = jwt.getClaimAsString("role");
                accessor.setUser(new UsernamePasswordAuthenticationToken(
                        jwt.getSubject(), null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
            } catch (JwtException e) {
                throw new MessagingException("Invalid or expired token");
            }
        } else if (accessor.getUser() == null
                && (StompCommand.SUBSCRIBE.equals(accessor.getCommand()) || StompCommand.SEND.equals(accessor.getCommand()))) {
            throw new MessagingException("Not authenticated");
        }
        return message;
    }
}
