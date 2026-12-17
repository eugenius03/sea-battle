package com.chnu.seabattle.service.strategy;

import com.chnu.seabattle.converter.MoveConverter;
import com.chnu.seabattle.dto.move.MoveRequest;
import com.chnu.seabattle.entity.Match;
import com.chnu.seabattle.entity.Move;
import com.chnu.seabattle.entity.MoveType;
import com.chnu.seabattle.exception.GameRuleViolationException;
import com.chnu.seabattle.service.MoveService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

@ExtendWith(MockitoExtension.class)
class StandardAttackStrategyTest {

    @Mock
    private MoveService moveService;
    @Mock
    private MoveConverter moveConverter;

    private final UUID shooterId = UUID.randomUUID();
    private final MoveRequest request = new MoveRequest(3, 3, MoveType.STANDARD);

    private Match matchWithMove(MoveType type) {
        Match match = new Match();
        match.setMoves(new ArrayList<>(List.of(
                Move.builder().shooterId(shooterId).moveType(type).targetX(3).targetY(3).build())));
        return match;
    }

    @ParameterizedTest
    @EnumSource(value = MoveType.class, names = {"STANDARD", "ATTACK_DRONE"})
    void rejectsCellAlreadyFiredAt(MoveType earlier) {
        StandardAttackStrategy strategy = new StandardAttackStrategy(moveService, moveConverter);
        Match match = matchWithMove(earlier);

        assertThrows(GameRuleViolationException.class, () -> strategy.execute(match, shooterId, request));
    }

    @Test
    void allowsCellOnlyScannedBySurveillanceDrone() {
        StandardAttackStrategy strategy = new StandardAttackStrategy(moveService, moveConverter);
        Match match = matchWithMove(MoveType.SURVEILLANCE_DRONE);

        assertDoesNotThrow(() -> strategy.validate(match, shooterId, request));
    }
}
