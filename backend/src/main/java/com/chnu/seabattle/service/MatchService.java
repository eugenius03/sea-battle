package com.chnu.seabattle.service;

import com.chnu.seabattle.constants.ErrorConstants;
import com.chnu.seabattle.converter.MoveConverter;
import com.chnu.seabattle.converter.ShipConverter;
import com.chnu.seabattle.dto.match.MatchHistoryResponse;
import com.chnu.seabattle.dto.match.MatchInviteResponse;
import com.chnu.seabattle.dto.match.MatchParticipantResponse;
import com.chnu.seabattle.dto.match.MatchResponse;
import com.chnu.seabattle.dto.ws.MatchStatusMessage;
import com.chnu.seabattle.dto.ws.PresenceEventType;
import com.chnu.seabattle.dto.ws.PresenceMessage;
import com.chnu.seabattle.dto.ws.RematchMessage;
import com.chnu.seabattle.entity.Match;
import com.chnu.seabattle.entity.MatchPlayer;
import com.chnu.seabattle.entity.MatchStatus;
import com.chnu.seabattle.entity.MatchType;
import com.chnu.seabattle.entity.Move;
import com.chnu.seabattle.enums.MatchResult;
import com.chnu.seabattle.exception.BadRequestException;
import com.chnu.seabattle.exception.GameRuleViolationException;
import com.chnu.seabattle.exception.ResourceNotFoundException;
import com.chnu.seabattle.repository.MatchRepository;
import com.chnu.seabattle.repository.UserRepository;
import com.chnu.seabattle.util.MatchUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class MatchService extends AbstractBaseService<Match, Long> {

    private final MatchRepository matchRepository;
    private final MatchPlayerService matchPlayerService;
    private final ApplicationEventPublisher eventPublisher;
    private final ShipConverter shipConverter;
    private final MoveConverter moveConverter;
    private final UserRepository userRepository;

    @Override
    protected MatchRepository getRepository() {
        return matchRepository;
    }

    private String generateInviteToken() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private MatchPlayer createMatchPlayer(Match match, UUID userId) {
        MatchPlayer matchPlayer = new MatchPlayer();
        matchPlayer.setUserId(userId);
        matchPlayer.setMatch(match);
        matchPlayer.setLastSeenAt(Instant.now());
        matchPlayer.setConnected(true);

        return matchPlayerService.create(matchPlayer);
    }

    @Transactional
    public Match createMatch(UUID userId, MatchType matchType) {
        Match match = buildMatch(matchType);
        match = create(match);

        MatchPlayer matchPlayer = createMatchPlayer(match, userId);

        match.getPlayers().add(matchPlayer);
        log.info("Match created with inviteToken: {} by userId: {}", match.getInviteToken(), userId);
        return update(match);
    }

    @Transactional
    public Match createMatch(UUID player1Id, UUID player2Id, MatchType matchType) {
        Match match = buildMatch(matchType);

        match = create(match);

        MatchPlayer matchPlayer1 = createMatchPlayer(match, player1Id);
        MatchPlayer matchPlayer2 = createMatchPlayer(match, player2Id);

        match.getPlayers().addAll(List.of(matchPlayer1, matchPlayer2));
        match.setStatus(MatchStatus.PLANNING);
        return update(match);
    }

    public List<String> findInProgressInviteTokensOnTurnOf(UUID userId) {
        return matchRepository.findInviteTokensByStatusAndTurnOfUser(MatchStatus.IN_PROGRESS, userId);
    }

    public void lock(String inviteToken) {
        matchRepository.lockByInviteToken(inviteToken)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorConstants.MATCH_NOT_FOUND));
    }

    public Optional<Match> findByInviteTokenForGame(String inviteToken) {
        return matchRepository.findByInviteTokenForGame(inviteToken);
    }

    public Optional<Match> findByInviteTokenForUpdate(String inviteToken) {
        return matchRepository.findByInviteTokenForUpdate(inviteToken);
    }

    public List<Match> findAllByPlayersUserIdAndStatusOrderByCreatedAtDesc(UUID userId, MatchStatus status, Pageable pageable) {
        return matchRepository.findAllByPlayersUserIdAndStatusOrderByCreatedAtDesc(userId, status, pageable);
    }

    public List<MatchHistoryResponse> getMatchHistory(UUID userId, Pageable pageable) {
        List<Match> matches = matchRepository.findAllByPlayersUserIdAndStatusOrderByCreatedAtDesc(userId, MatchStatus.FINISHED, pageable);
        return matches.stream().map(match ->
                MatchHistoryResponse.builder()
                        .id(match.getInviteToken())
                        .durationSeconds(Duration.between(match.getCreatedAt(), match.getFinishedAt()).toSeconds())
                        .playedAt(match.getCreatedAt())
                        .result(MatchUtils.isWinner(match, userId) ? MatchResult.WON : MatchResult.LOST)
                        .build()
        ).toList();
    }

    @Cacheable(value = "match-replays", key = "#inviteToken")
    @Transactional(readOnly = true)
    public MatchResponse getMatch(String inviteToken) {

        Match match = matchRepository.findByInviteToken(inviteToken)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorConstants.MATCH_NOT_FOUND));

        if (!match.getStatus().equals(MatchStatus.FINISHED)) {
            throw new BadRequestException(String.format(ErrorConstants.INVALID_MATCH_STATE, match.getStatus()));
        }

        List<MatchParticipantResponse> participants = match.getPlayers().stream().map(player ->
                        MatchParticipantResponse.builder()
                                .playerId(player.getId())
                                .ships(player.getShips().stream().map(shipConverter::toResponse).toList())
                                .isWinner(player.getId().equals(match.getWinnerId()))
                                .username(userRepository.findById(player.getUserId()).orElseThrow(
                                        () -> new ResourceNotFoundException(ErrorConstants.USER_NOT_FOUND)
                                ).getUsername())
                                .build())
                .toList();

        return MatchResponse.builder()
                .inviteToken(match.getInviteToken())
                .players(participants)
                .moves(match.getMoves().stream()
                        .sorted(Comparator.comparing(Move::getCreatedAt))
                        .map(moveConverter::toReplayResponse)
                        .toList())
                .status(match.getStatus())
                .createdAt(match.getCreatedAt())
                .finishedAt(match.getFinishedAt())
                .build();
    }

    @Transactional
    public Match joinMatch(UUID userId, String inviteToken) {
        lock(inviteToken);
        Match match = matchRepository.findByInviteToken(inviteToken)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorConstants.MATCH_NOT_FOUND));

        return doJoinMatch(match, userId, inviteToken);
    }

    @Transactional(readOnly = true)
    public MatchType getMatchType(String inviteToken) {
        return matchRepository.findTypeByInviteToken(inviteToken)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorConstants.MATCH_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public void requireRematchAllowed(String inviteToken, UUID userId) {
        resolveRematchPlayers(inviteToken, userId);
    }

    @Transactional
    public Optional<MatchInviteResponse> processRematch(String inviteToken, UUID userId, MatchType matchType) {
        lock(inviteToken);
        RematchPlayers players = resolveRematchPlayers(inviteToken, userId);
        MatchPlayer requester = players.requester();
        MatchPlayer opponent = players.opponent();

        Match oldMatch = requester.getMatch();
        if (oldMatch.getRematchInviteToken() != null) {
            return Optional.of(new MatchInviteResponse(oldMatch.getRematchInviteToken(), userId));
        }

        requester.setWantsRematch(true);

        eventPublisher.publishEvent(new PresenceMessage(inviteToken, requester.getId(), PresenceEventType.REMATCH_REQUESTED));
        if (!opponent.isWantsRematch()) {
            return Optional.empty();
        }

        Match newMatch = buildMatch(matchType);
        MatchPlayer p1 = createMatchPlayer(newMatch, requester.getUserId());
        newMatch.getPlayers().add(p1);
        update(newMatch);

        Match joinedMatch = doJoinMatch(newMatch, opponent.getUserId(), newMatch.getInviteToken());
        oldMatch.setRematchInviteToken(joinedMatch.getInviteToken());

        eventPublisher.publishEvent(new RematchMessage(inviteToken, requester.getId(), PresenceEventType.REMATCH_AGREED, joinedMatch.getInviteToken()));
        log.info("Players {} and {} agreed on rematch new match {} created",
                requester.getUserId(), opponent.getUserId(), newMatch.getInviteToken()
        );
        return Optional.of(new MatchInviteResponse(
                joinedMatch.getInviteToken(),
                requester.getUserId()
        ));
    }

    private RematchPlayers resolveRematchPlayers(String inviteToken, UUID userId) {
        Match oldMatch = matchRepository.findByInviteToken(inviteToken)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorConstants.MATCH_NOT_FOUND));

        MatchUtils.requireStatuses(oldMatch, MatchStatus.FINISHED);

        if (oldMatch.getPlayers().size() != 2) {
            throw new GameRuleViolationException(ErrorConstants.ONLY_TWO_PLAYERS);
        }

        MatchPlayer requester = null;
        MatchPlayer opponent = null;

        for (MatchPlayer player : oldMatch.getPlayers()) {
            if (player.getUserId().equals(userId)) {
                requester = player;
            } else {
                opponent = player;
            }
        }

        if (requester == null) {
            throw new GameRuleViolationException(ErrorConstants.NOT_A_PLAYER_IN_MATCH);
        }

        if (opponent == null) {
            throw new GameRuleViolationException(ErrorConstants.PLAYER_NOT_FOUND);
        }

        return new RematchPlayers(requester, opponent);
    }

    private record RematchPlayers(MatchPlayer requester, MatchPlayer opponent) {
    }

    private Match buildMatch(MatchType matchType) {
        Match match = new Match();
        match.setStatus(MatchStatus.WAITING);
        match.setType(matchType);
        match.setInviteToken(generateInviteToken());
        return create(match);
    }

    private Match doJoinMatch(Match match, UUID userId, String inviteToken) {
        MatchUtils.requireStatuses(match, MatchStatus.WAITING);

        if (matchPlayerService.findByMatchInviteTokenAndUserId(inviteToken, userId).isPresent()) {
            throw new GameRuleViolationException(ErrorConstants.PLAYER_ALREADY_IN_MATCH);
        }

        if (match.getPlayers().size() == 2) {
            throw new GameRuleViolationException(ErrorConstants.MATCH_NOT_JOINABLE);
        }

        MatchPlayer matchPlayer = createMatchPlayer(match, userId);
        match.getPlayers().add(matchPlayer);

        if (match.getPlayers().size() == 2) {
            match.setStatus(MatchStatus.PLANNING);
            UUID opponentId = MatchUtils.getOpponentPlayerId(match, matchPlayer.getId());

            eventPublisher.publishEvent(new PresenceMessage(inviteToken, opponentId, PresenceEventType.OPPONENT_CONNECTED));
            eventPublisher.publishEvent(new MatchStatusMessage(inviteToken, MatchStatus.PLANNING, null, null));
        }

        log.info("Player {} joined match {}", userId, inviteToken);
        return match;
    }
}