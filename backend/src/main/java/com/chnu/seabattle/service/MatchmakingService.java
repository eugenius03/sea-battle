package com.chnu.seabattle.service;

import com.chnu.seabattle.dto.ws.MatchmakingStatusResponse;
import com.chnu.seabattle.entity.Match;
import com.chnu.seabattle.entity.MatchType;
import com.chnu.seabattle.repository.redis.MatchmakingQueueRedisRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MatchmakingService {

    private static final List<MatchType> QUEUE_TYPES = List.of(MatchType.CLASSIC, MatchType.DRONES);

    private final MatchmakingQueueRedisRepository queueRepository;
    private final MatchService matchService;
    private final ApplicationEventPublisher eventPublisher;

    public void joinQueue(UUID userId, MatchType matchType) {
        List<MatchType> otherTypes = QUEUE_TYPES.stream().filter(type -> type != matchType).toList();
        String opponentIdStr = queueRepository.pairOrEnqueue(userId, matchType, otherTypes, System.currentTimeMillis());

        if (opponentIdStr != null) {
            UUID opponentId = UUID.fromString(opponentIdStr);
            notifyMatchFound(userId, opponentId, matchType);
        } else {
            Long position = queueRepository.getPosition(userId, matchType);
            eventPublisher.publishEvent(new MatchmakingStatusResponse(userId.toString(), position != null ? position : 1L, null));
        }
    }

    public void leaveQueue(UUID userId) {
        removeFromQueues(userId);
        updateQueuePositions();
    }

    private void notifyMatchFound(UUID player1Id, UUID player2Id, MatchType matchType) {
        Match match = matchService.createMatch(player1Id, player2Id, matchType);
        String inviteToken = match.getInviteToken();
        eventPublisher.publishEvent(new MatchmakingStatusResponse(player1Id.toString(), null, inviteToken));
        eventPublisher.publishEvent(new MatchmakingStatusResponse(player2Id.toString(), null, inviteToken));

        updateQueuePositions();
    }

    private void removeFromQueues(UUID userId) {
        QUEUE_TYPES.forEach(type -> queueRepository.remove(userId, type));
    }

    private void updateQueuePositions() {
        for (MatchType type : QUEUE_TYPES) {
            long position = 1;
            for (String waitingUserId : queueRepository.getWaitingPlayers(type)) {
                eventPublisher.publishEvent(new MatchmakingStatusResponse(waitingUserId, position++, null));
            }
        }
    }
}
