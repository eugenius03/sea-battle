package com.chnu.seabattle.repository.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

@Repository
@RequiredArgsConstructor
public class LoginRateLimitRedisRepository {

    private static final String KEY_PREFIX = "auth:login-rate:";
    private static final Duration WINDOW = Duration.ofMinutes(10);
    private static final int MAX_ATTEMPTS = 5;

    /**
     * Fixed window counter that starts at the first attempt. The attempt is counted before the password
     * is checked, so parallel requests cannot all pass the check. Returns 0 when the attempt is allowed,
     * otherwise the seconds left until the window ends.
     * KEYS: [1] counter key. ARGV: [1] window (ms), [2] max attempts.
     */
    private static final DefaultRedisScript<Long> RESERVE_SCRIPT = new DefaultRedisScript<>(
            """
                    local attempts = redis.call('INCR', KEYS[1])
                    if attempts == 1 then
                        redis.call('PEXPIRE', KEYS[1], ARGV[1])
                    end
                    if attempts <= tonumber(ARGV[2]) then
                        return 0
                    end
                    return math.ceil(redis.call('PTTL', KEYS[1]) / 1000)
                    """,
            Long.class
    );

    private final StringRedisTemplate redisTemplate;

    public Duration reserve(String username, String ip) {
        Long seconds = redisTemplate.execute(
                RESERVE_SCRIPT,
                List.of(key(username, ip)),
                String.valueOf(WINDOW.toMillis()),
                String.valueOf(MAX_ATTEMPTS)
        );
        return Duration.ofSeconds(seconds != null ? seconds : 0);
    }

    public void clear(String username, String ip) {
        redisTemplate.delete(key(username, ip));
    }

    private static String key(String username, String ip) {
        return KEY_PREFIX + ip + ":" + username.toLowerCase(Locale.ROOT);
    }
}
