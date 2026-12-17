package com.chnu.seabattle.controller;

import com.chnu.seabattle.constants.ErrorConstants;
import com.chnu.seabattle.converter.ShipConverter;
import com.chnu.seabattle.dto.game.FireResponse;
import com.chnu.seabattle.dto.game.GameInfoResponse;
import com.chnu.seabattle.dto.move.MoveRequest;
import com.chnu.seabattle.dto.ship.ShipRequest;
import com.chnu.seabattle.dto.ship.ShipResponse;
import com.chnu.seabattle.entity.Match;
import com.chnu.seabattle.entity.MatchPlayer;
import com.chnu.seabattle.entity.MatchStatus;
import com.chnu.seabattle.entity.Orientation;
import com.chnu.seabattle.exception.ResourceNotFoundException;
import com.chnu.seabattle.service.GameActionService;
import com.chnu.seabattle.service.GameService;
import com.chnu.seabattle.service.MatchPlayerService;
import com.chnu.seabattle.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.hibernate.validator.constraints.Range;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/game")
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;
    private final GameActionService gameActionService;
    private final MatchPlayerService matchPlayerService;
    private final UserService userService;
    private final ShipConverter shipConverter;

    private UUID currentUserId() {
        return userService.getAuthenticatedUser().getId();
    }

    private MatchPlayer resolveMatchPlayer(String inviteToken) {
        return matchPlayerService.findByMatchInviteTokenAndUserId(inviteToken, currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException(ErrorConstants.PLAYER_NOT_FOUND));
    }

    @PostMapping("/{inviteToken}/place-ship")
    public Long placeShip(
            @PathVariable String inviteToken,
            @RequestBody @Valid ShipRequest shipRequest
    ) {
        return gameActionService.placeShip(inviteToken, currentUserId(), shipRequest).getId();
    }

    @PostMapping("/{inviteToken}/generate-random-ships")
    public List<ShipResponse> generateRandomShips(@PathVariable String inviteToken) {
        return gameActionService.generateRandomShips(inviteToken, currentUserId())
                .stream().map(shipConverter::toResponse).toList();
    }

    @PostMapping("/{inviteToken}/move-ship/{shipId}")
    public Long moveShip(
            @PathVariable String inviteToken,
            @PathVariable Long shipId,
            @RequestParam @Range(message = "Coordinates out of bounds", min = 0, max = 9) int startX,
            @RequestParam @Range(message = "Coordinates out of bounds", min = 0, max = 9) int startY,
            @RequestParam Orientation orientation
    ) {
        gameActionService.moveShip(inviteToken, currentUserId(), shipId, startX, startY, orientation);
        return shipId;
    }

    @PostMapping("/{inviteToken}/mark-ready")
    public void markReady(@PathVariable String inviteToken) {
        gameActionService.markReady(inviteToken, currentUserId());
    }

    @PostMapping("/{inviteToken}/fire")
    public FireResponse fire(
            @PathVariable String inviteToken,
            @Valid @RequestBody MoveRequest moveRequest
    ) {
        return gameActionService.fire(inviteToken, currentUserId(), moveRequest);
    }

    @GetMapping("{inviteToken}/info")
    public GameInfoResponse info(@PathVariable String inviteToken) {
        MatchPlayer matchPlayer = resolveMatchPlayer(inviteToken);
        Match match = matchPlayer.getMatch();

        if (MatchStatus.IN_PROGRESS.equals(match.getStatus())) {
            gameService.handleReconnect(match, matchPlayer);
        }

        return gameService.getMatchInfo(match, matchPlayer);
    }
}