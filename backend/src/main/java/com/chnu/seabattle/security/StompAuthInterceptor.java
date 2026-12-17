package com.chnu.seabattle.security;

import com.chnu.seabattle.constants.ErrorConstants;
import com.chnu.seabattle.entity.MatchPlayer;
import com.chnu.seabattle.entity.User;
import com.chnu.seabattle.enums.EventTopic;
import com.chnu.seabattle.exception.BadRequestException;
import com.chnu.seabattle.repository.UserRepository;
import com.chnu.seabattle.service.MatchPlayerService;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {

    static final String H_INVITE_TOKEN = "X-Invite-Token";
    static final String ALLOWED_DESTINATIONS = "allowedDestinations";
    private static final String USER_DESTINATION_PREFIX = "/user";

    private final MatchPlayerService matchPlayerService;
    private final UserRepository userRepository;

    @Override
    public Message<?> preSend(@NonNull Message<?> message, @NonNull MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) return message;

        SimpMessageType type = accessor.getMessageType();

        if (type == SimpMessageType.CONNECT) {
            handleConnect(accessor);
        } else if (type == SimpMessageType.SUBSCRIBE) {
            handleSubscribe(accessor);
        } else if (type == SimpMessageType.MESSAGE) {
            throw new BadRequestException(ErrorConstants.WS_SEND_DENIED);
        }

        return message;
    }

    private void handleConnect(StompHeaderAccessor accessor) {
        Principal principal = accessor.getUser();
        Map<String, Object> attrs = accessor.getSessionAttributes();
        if (principal == null || attrs == null) {
            throw new BadRequestException(ErrorConstants.WS_AUTH_REQUIRED);
        }

        User user = userRepository.findByUsername(principal.getName())
                .orElseThrow(() -> new BadRequestException(ErrorConstants.USER_NOT_FOUND));

        String inviteToken = accessor.getFirstNativeHeader(H_INVITE_TOKEN);
        if (inviteToken == null) {
            connectToMatchmaking(attrs, user);
        } else {
            connectToMatch(accessor, attrs, user, inviteToken);
        }
    }

    private void connectToMatchmaking(Map<String, Object> attrs, User user) {
        String userId = user.getId().toString();

        attrs.put("userId", userId);
        attrs.put(ALLOWED_DESTINATIONS, Set.of(EventTopic.MATCHMAKING.forId(userId)));
    }

    private void connectToMatch(StompHeaderAccessor accessor, Map<String, Object> attrs,
                                User user, String inviteToken) {
        MatchPlayer player = matchPlayerService
                .findByMatchInviteTokenAndUserId(inviteToken, user.getId())
                .orElseThrow(() -> new BadRequestException(ErrorConstants.NOT_A_MATCH_PLAYER));

        accessor.setUser(new UsernamePasswordAuthenticationToken(player.getId().toString(), null, List.of()));

        attrs.put("inviteToken", inviteToken);
        attrs.put("matchPlayerId", player.getId());
        attrs.put(ALLOWED_DESTINATIONS, Set.of(
                EventTopic.PRESENCE.forId(inviteToken),
                EventTopic.STATUS.forId(inviteToken),
                USER_DESTINATION_PREFIX + EventTopic.PRIVATE.forId(inviteToken)
        ));
    }

    private void handleSubscribe(StompHeaderAccessor accessor) {
        Map<String, Object> attrs = accessor.getSessionAttributes();
        String destination = accessor.getDestination();

        if (attrs == null || destination == null || !(attrs.get(ALLOWED_DESTINATIONS) instanceof Set<?> allowed)
                || !allowed.contains(destination)) {
            throw new BadRequestException(ErrorConstants.WS_SUBSCRIPTION_DENIED);
        }
    }
}
