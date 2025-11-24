package com.example.coupon.infrastructure.lock;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Component
public class RedisDistributedLock {

    private final RedisTemplate<String, String> redisTemplate;
    private final String lockKeyPrefix;
    private final long expireTime;
    private final long waitTime;

    // Lua script to release lock atomically
    private static final String RELEASE_LOCK_SCRIPT = "\n" +
            "if redis.call('get', KEYS[1]) == ARGV[1] then\n" +
            "    return redis.call('del', KEYS[1])\n" +
            "else\n" +
            "    return 0\n" +
            "end\n";

    private final DefaultRedisScript<Long> releaseLockScript;

    public RedisDistributedLock(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.lockKeyPrefix = "coupon-service:lock:";
        this.expireTime = 3000; // 3 seconds
        this.waitTime = 1000; // 1 second
        this.releaseLockScript = new DefaultRedisScript<>(RELEASE_LOCK_SCRIPT, Long.class);
    }

    /**
     * Acquire a distributed lock
     * @param lockName lock identifier
     * @return lock token if acquired, null otherwise
     */
    public String acquireLock(String lockName) {
        String lockKey = lockKeyPrefix + lockName;
        String lockToken = generateLockToken();
        long startTime = System.currentTimeMillis();

        try {
            while (System.currentTimeMillis() - startTime < waitTime) {
                // Try to acquire lock
                Boolean acquired = redisTemplate.opsForValue()
                        .setIfAbsent(lockKey, lockToken, expireTime, TimeUnit.MILLISECONDS);

                if (Boolean.TRUE.equals(acquired)) {
                    return lockToken;
                }

                // Wait a bit before trying again
                Thread.sleep(100);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        return null;
    }

    /**
     * Release a distributed lock
     * @param lockName lock identifier
     * @param lockToken lock token
     * @return true if released successfully, false otherwise
     */
    public boolean releaseLock(String lockName, String lockToken) {
        if (lockToken == null) {
            return false;
        }

        String lockKey = lockKeyPrefix + lockName;
        try {
            Long result = redisTemplate.execute(
                    releaseLockScript,
                    Collections.singletonList(lockKey),
                    lockToken
            );
            return result != null && result == 1;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Generate a unique lock token
     * @return unique token
     */
    private String generateLockToken() {
        return Thread.currentThread().getId() + "-" + System.currentTimeMillis() + "-" + System.nanoTime();
    }
}
