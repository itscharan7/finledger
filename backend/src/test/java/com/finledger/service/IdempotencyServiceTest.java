package com.finledger.service;

import com.finledger.service.idempotency.IdempotencyService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock private RedisTemplate<String, String> redisTemplate;
    @Mock private ValueOperations<String, String> valueOperations;

    @Test
    void tryReserve_firstTimeKeySeen_returnsTrue() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(eq("idempotency:key-1"), eq("PROCESSING"), any(Duration.class)))
                .thenReturn(true);

        IdempotencyService service = new IdempotencyService(redisTemplate);
        boolean result = service.tryReserve("key-1");

        assertThat(result).isTrue();
    }

    @Test
    void tryReserve_duplicateKey_returnsFalse() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(eq("idempotency:key-1"), eq("PROCESSING"), any(Duration.class)))
                .thenReturn(false);

        IdempotencyService service = new IdempotencyService(redisTemplate);
        boolean result = service.tryReserve("key-1");

        assertThat(result).isFalse();
    }

    @Test
    void release_deletesTheReservationKey() {
        IdempotencyService service = new IdempotencyService(redisTemplate);
        service.release("key-1");

        verify(redisTemplate).delete("idempotency:key-1");
    }
}
