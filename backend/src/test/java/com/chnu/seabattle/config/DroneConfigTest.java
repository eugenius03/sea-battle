package com.chnu.seabattle.config;

import com.chnu.seabattle.entity.MatchType;
import com.chnu.seabattle.entity.MoveType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("DroneConfig Tests")
class DroneConfigTest {

    @Test
    @DisplayName("CLASSIC matches have no drones, other match types use the configured limit")
    void limitDependsOnMatchType() {
        DroneConfig config = new DroneConfig();
        ReflectionTestUtils.setField(config, "attackMaxUsages", 2);

        assertEquals(0, config.limitFor(MatchType.CLASSIC, MoveType.ATTACK_DRONE));
        assertEquals(2, config.limitFor(MatchType.DRONES, MoveType.ATTACK_DRONE));
        assertEquals(2, config.limitFor(MatchType.BOT_HARD, MoveType.ATTACK_DRONE));
    }
}
