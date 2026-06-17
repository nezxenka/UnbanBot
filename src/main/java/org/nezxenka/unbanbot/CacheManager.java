package org.nezxenka.unbanbot;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.util.concurrent.TimeUnit;

public class CacheManager {

    private final Cache<String, String> uuidCache;
    private final Cache<String, Boolean> banStatusCache;

    public CacheManager(ConfigManager config) {
        this.uuidCache = Caffeine.newBuilder()
                .expireAfterWrite(config.getUuidCacheExpireMinutes(), TimeUnit.MINUTES)
                .maximumSize(config.getUuidCacheMaxSize())
                .build();

        this.banStatusCache = Caffeine.newBuilder()
                .expireAfterWrite(config.getBanCacheExpireMinutes(), TimeUnit.MINUTES)
                .maximumSize(config.getBanCacheMaxSize())
                .build();
    }

    public String getUUID(String nickname) {
        return uuidCache.getIfPresent(nickname.toLowerCase());
    }

    public void putUUID(String nickname, String uuid) {
        uuidCache.put(nickname.toLowerCase(), uuid);
    }

    public Boolean getBanStatus(String uuid) {
        return banStatusCache.getIfPresent(uuid);
    }

    public void putBanStatus(String uuid, boolean isBanned) {
        banStatusCache.put(uuid, isBanned);
    }

    public void invalidateBanStatus(String uuid) {
        banStatusCache.invalidate(uuid);
    }

    public void invalidateUUID(String nickname) {
        uuidCache.invalidate(nickname.toLowerCase());
    }
}