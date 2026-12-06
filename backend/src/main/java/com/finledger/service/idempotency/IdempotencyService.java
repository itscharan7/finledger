package com.finledger.service.idempotency;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Fast-path duplicate-request check backed by Redis.
 *
 * Flow for every money-moving request:
 *   1. tryReserve(key) - atomically sets a Redis key only if it doesn't already
 *      exist (SET NX). If it already existed, this is a retry of a request
 *      we've seen before -> caller returns the original result instead of
 *      re-processing.
 *   2. If the key was successfully reserved, proceed to process the
 *      transaction. The DB-level UNIQUE constraint on transactions.idempotency_key
 *      is the final backstop in case Redis is unavailable or the key expired -
 *      so correctness never depends on Redis alone.
 *
 * TTL is set generously (24h) - long enough to absorb realistic client retry
 * windows, short enough not to grow Redis memory unbounded.
 */
@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final RedisTemplate<String, String> redisTemplate;

    private static final String KEY_PREFIX = "idempotency:";
    private static final Duration TTL = Duration.ofHours(24);

    /**
     * Attempts to reserve this idempotency key.
     * @return true if this is the FIRST time we've seen this key (caller should process it)
     *         false if this key was already reserved/processed (caller should look up the existing result)
     */
    public boolean tryReserve(String idempotencyKey) {
        String redisKey = KEY_PREFIX + idempotencyKey;
        Boolean wasSet = redisTemplate.opsForValue().setIfAbsent(redisKey, "PROCESSING", TTL);
        return Boolean.TRUE.equals(wasSet);
    }

    public void release(String idempotencyKey) {
        // Called if processing fails before a DB row is committed, so a genuine
        // retry (not a duplicate) isn't permanently blocked by a stuck Redis key.
        redisTemplate.delete(KEY_PREFIX + idempotencyKey);
    }
}
