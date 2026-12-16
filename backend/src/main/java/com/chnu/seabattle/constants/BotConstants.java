package com.chnu.seabattle.constants;

import com.chnu.seabattle.entity.MatchType;
import com.chnu.seabattle.entity.ShipType;

import java.time.Duration;
import java.util.Arrays;

public final class BotConstants {

    private BotConstants() {
    }

    public static final String BOT_USERNAME = "SERVER_BOT";
    public static final Duration TURN_DELAY = Duration.ofMillis(1000);
    public static final int BOOST_VALUE = Arrays.stream(ShipType.values()).map(
            shipType -> {
                int value = shipType.allowedCount() * shipType.getSize();
                if (!shipType.equals(ShipType.SINGLE_DECK)) {
                    return value * 2;
                }
                return value;
            }
    ).mapToInt(Integer::intValue).sum();

    public record Difficulty(double randomShotChance, int topCells, boolean useDrones) {
    }

    public static final Difficulty EASY = new Difficulty(0.40, 6, false);
    public static final Difficulty MEDIUM = new Difficulty(0.15, 3, true);
    public static final Difficulty HARD = new Difficulty(0.0, 1, true);

    public static Difficulty difficultyFor(MatchType matchType) {
        if (matchType == MatchType.BOT_EASY) {
            return EASY;
        }
        return matchType == MatchType.BOT_MEDIUM ? MEDIUM : HARD;
    }

    public static boolean isReservedUsername(String username) {
        return username != null && BOT_USERNAME.equalsIgnoreCase(username.trim());
    }
}
