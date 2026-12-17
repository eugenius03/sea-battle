package com.chnu.seabattle.security;

import com.chnu.seabattle.entity.MatchPlayer;
import com.chnu.seabattle.entity.User;
import com.chnu.seabattle.exception.BadRequestException;
import com.chnu.seabattle.repository.UserRepository;
import com.chnu.seabattle.service.MatchPlayerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StompAuthInterceptorTest {

    private static final String TOKEN = "room";

    @Mock
    private MatchPlayerService matchPlayerService;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private StompAuthInterceptor interceptor;

    private final Map<String, Object> session = new HashMap<>();
    private final UUID userId = UUID.randomUUID();
    private final UUID playerId = UUID.randomUUID();
    private final MessageChannel channel = mock(MessageChannel.class);

    @BeforeEach
    void setUp() {
        User user = new User();
        user.setId(userId);
        org.mockito.Mockito.lenient().when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));
    }

    private StompHeaderAccessor frame(StompCommand command, String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setSessionAttributes(session);
        accessor.setLeaveMutable(true);
        if (destination != null) {
            accessor.setDestination(destination);
        }
        return accessor;
    }

    private void send(StompHeaderAccessor accessor) {
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
        interceptor.preSend(message, channel);
    }

    private StompHeaderAccessor connect(StompCommand command, String inviteToken) {
        StompHeaderAccessor accessor = frame(command, null);
        accessor.setUser(new UsernamePasswordAuthenticationToken("alice", null, null));
        if (inviteToken != null) {
            accessor.setNativeHeader("X-Invite-Token", inviteToken);
        }
        return accessor;
    }

    private void connectToMatch() {
        MatchPlayer player = new MatchPlayer();
        player.setId(playerId);
        when(matchPlayerService.findByMatchInviteTokenAndUserId(TOKEN, userId)).thenReturn(Optional.of(player));
        send(connect(StompCommand.CONNECT, TOKEN));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/topic/match/room/presence", "/topic/match/room/status", "/user/queue/match/room"})
    void matchSessionMaySubscribeToItsOwnDestinations(String destination) {
        connectToMatch();

        send(frame(StompCommand.SUBSCRIBE, destination));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/topic/**", "/topic/match/other/status", "/queue/match/room",
            "/user/queue/match/other", "/topic/matchmaking/someone"})
    void matchSessionMayNotSubscribeElsewhere(String destination) {
        connectToMatch();
        StompHeaderAccessor subscribe = frame(StompCommand.SUBSCRIBE, destination);

        assertThrows(BadRequestException.class, () -> send(subscribe));
    }

    @Test
    void matchSessionTakesPlayerFromLoginNotFromHeaders() {
        MatchPlayer player = new MatchPlayer();
        player.setId(playerId);
        when(matchPlayerService.findByMatchInviteTokenAndUserId(TOKEN, userId)).thenReturn(Optional.of(player));
        StompHeaderAccessor accessor = connect(StompCommand.CONNECT, TOKEN);
        accessor.setNativeHeader("X-Match-Player-Id", UUID.randomUUID().toString());

        send(accessor);

        assertEquals(playerId.toString(), accessor.getUser().getName());
        assertEquals(playerId, session.get("matchPlayerId"));
        assertEquals(TOKEN, session.get("inviteToken"));
    }

    @Test
    void outsiderMayNotConnectToMatch() {
        when(matchPlayerService.findByMatchInviteTokenAndUserId(TOKEN, userId)).thenReturn(Optional.empty());
        StompHeaderAccessor accessor = connect(StompCommand.CONNECT, TOKEN);

        assertThrows(BadRequestException.class, () -> send(accessor));
    }

    @Test
    void matchmakingSessionMaySubscribeOnlyToOwnTopicWhateverTheHeaderSays() {
        StompHeaderAccessor accessor = connect(StompCommand.STOMP, null);
        accessor.setNativeHeader("X-User-Id", UUID.randomUUID().toString());
        send(accessor);

        assertEquals(userId.toString(), session.get("userId"));
        send(frame(StompCommand.SUBSCRIBE, "/topic/matchmaking/" + userId));
        StompHeaderAccessor other = frame(StompCommand.SUBSCRIBE, "/topic/matchmaking/" + UUID.randomUUID());
        assertThrows(BadRequestException.class, () -> send(other));
    }

    @Test
    void anonymousMayNotConnect() {
        StompHeaderAccessor accessor = frame(StompCommand.CONNECT, null);

        assertThrows(BadRequestException.class, () -> send(accessor));
    }

    @Test
    void subscribeWithoutConnectIsRejected() {
        StompHeaderAccessor subscribe = frame(StompCommand.SUBSCRIBE, "/topic/match/room/status");

        assertThrows(BadRequestException.class, () -> send(subscribe));
    }

    @ParameterizedTest
    @ValueSource(strings = {"SEND", "MESSAGE"})
    void clientsMayNotPublish(String command) {
        connectToMatch();
        StompHeaderAccessor publish = frame(StompCommand.valueOf(command), "/topic/match/room/status");

        assertThrows(BadRequestException.class, () -> send(publish));
    }
}
