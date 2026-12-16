package com.chnu.seabattle.repository.redis;

import com.chnu.seabattle.entity.MatchType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class MatchmakingQueueRedisRepository {

    private static final String QUEUE_KEY = "matchmaking:queue";

    /**
     * KEYS[1] is the queue to join, the remaining keys are the other queues.
     * Atomically removes the user from the other queues, then pops and returns the longest waiting
     * opponent of KEYS[1], or enqueues the user (NX keeps the original waiting time) and returns nil.
     */
    private static final DefaultRedisScript<String> PAIR_AND_ENQUEUE_SCRIPT = new DefaultRedisScript<>(
            """
                    for i = 2, #KEYS do
                        redis.call('ZREM', KEYS[i], ARGV[1])
                    end
                    local front = redis.call('ZRANGE', KEYS[1], 0, 0)
                    if #front > 0 then
                        local opponent = front[1]
                        if opponent ~= ARGV[1] then
                            redis.call('ZREM', KEYS[1], opponent)
                            return opponent
                        end
                    end
                    redis.call('ZADD', KEYS[1], 'NX', ARGV[2], ARGV[1])
                    return nil
                    """,
            String.class
    );

    private final StringRedisTemplate redisTemplate;

    public String pairOrEnqueue(UUID userId, MatchType matchType, List<MatchType> otherTypes, long timestamp) {
        List<String> keys = new ArrayList<>();
        keys.add(queueKey(matchType));
        otherTypes.forEach(type -> keys.add(queueKey(type)));
        return redisTemplate.execute(
                PAIR_AND_ENQUEUE_SCRIPT,
                keys,
                userId.toString(),
                String.valueOf(timestamp)
        );
    }

    public void remove(UUID userId, MatchType matchType) {
        redisTemplate.opsForZSet().remove(queueKey(matchType), userId.toString());
    }

    public Long getPosition(UUID userId, MatchType matchType) {
        Long rank = redisTemplate.opsForZSet().rank(queueKey(matchType), userId.toString());
        return rank != null ? rank + 1 : null;
    }

    public Set<String> getWaitingPlayers(MatchType matchType) {
        Set<String> players = redisTemplate.opsForZSet().range(queueKey(matchType), 0, -1);
        return players != null ? players : Set.of();
    }

    private String queueKey(MatchType matchType) {
        return QUEUE_KEY + ":" + matchType;
    }
}
