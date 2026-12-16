package com.chnu.seabattle.service;

import com.chnu.seabattle.constants.ErrorConstants;
import com.chnu.seabattle.dto.game.FireResponse;
import com.chnu.seabattle.dto.move.MoveRequest;
import com.chnu.seabattle.dto.ship.ShipRequest;
import com.chnu.seabattle.entity.MatchPlayer;
import com.chnu.seabattle.entity.Orientation;
import com.chnu.seabattle.entity.Ship;
import com.chnu.seabattle.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class GameActionService {

    private final MatchService matchService;
    private final MatchPlayerService matchPlayerService;
    private final GameService gameService;

    public Ship placeShip(String inviteToken, UUID userId, ShipRequest shipRequest) {
        return gameService.placeShip(lockedPlayer(inviteToken, userId), shipRequest);
    }

    public List<Ship> generateRandomShips(String inviteToken, UUID userId) {
        return gameService.generateRandomShips(lockedPlayer(inviteToken, userId));
    }

    public void moveShip(String inviteToken, UUID userId, Long shipId, int x, int y, Orientation orientation) {
        gameService.moveShip(lockedPlayer(inviteToken, userId), shipId, x, y, orientation);
    }

    public void markReady(String inviteToken, UUID userId) {
        gameService.markReady(lockedPlayer(inviteToken, userId));
    }

    public FireResponse fire(String inviteToken, UUID userId, MoveRequest moveRequest) {
        return gameService.executeMove(lockedPlayer(inviteToken, userId), moveRequest);
    }

    private MatchPlayer lockedPlayer(String inviteToken, UUID userId) {
        matchService.lock(inviteToken);
        return matchPlayerService.findByMatchInviteTokenAndUserId(inviteToken, userId)
                .orElseThrow(() -> new ResourceNotFoundException(ErrorConstants.PLAYER_NOT_FOUND));
    }
}
