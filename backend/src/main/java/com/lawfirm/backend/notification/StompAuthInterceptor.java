package com.lawfirm.backend.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.core.convert.converter.Converter;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.stereotype.Component;

/**
 * Browsers cannot set headers on a WebSocket handshake, so the access token arrives in the STOMP
 * CONNECT frame. Clients may only subscribe to their own queue and may not send anything.
 */
@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {

    static final String NOTIFICATION_QUEUE = "/user/queue/notifications";

    private final JwtDecoder jwtDecoder;
    private final Converter<Jwt, AbstractAuthenticationToken> jwtConverter;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        if (command == StompCommand.CONNECT || command == StompCommand.STOMP) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header == null || !header.startsWith("Bearer ")) {
                throw new AccessDeniedException("Missing access token");
            }
            AbstractAuthenticationToken auth = jwtConverter.convert(jwtDecoder.decode(header.substring(7)));
            accessor.setUser(auth);
        } else if (command == StompCommand.SUBSCRIBE && !NOTIFICATION_QUEUE.equals(accessor.getDestination())) {
            throw new AccessDeniedException("Destination not allowed");
        } else if (command == StompCommand.SEND) {
            throw new AccessDeniedException("Sending is not allowed");
        }
        return message;
    }
}
