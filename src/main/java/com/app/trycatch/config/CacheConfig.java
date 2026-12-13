package com.app.trycatch.config;

import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 자주 바뀌지 않는 조회(사이드바 인기/최신 글, 태그 목록)용 짧은 TTL 메모리 캐시.
 * DB(TiDB, 도쿄)까지 왕복이 ~120ms라 쿼리 1개를 줄이면 그만큼 응답이 빨라진다.
 *
 * order를 트랜잭션 어드바이스(LOWEST_PRECEDENCE)보다 바깥으로 둬서
 * 캐시 히트 시 @Transactional 시작(SET autocommit=0 / COMMIT / SET autocommit=1 = 왕복 3번)도 건너뛴다.
 */
@Configuration
@EnableCaching(order = Ordered.LOWEST_PRECEDENCE - 1)
public class CacheConfig {
    public static final long TTL_MS = 60_000;

    private final ConcurrentMapCacheManager cacheManager = new ConcurrentMapCacheManager();

    @Bean
    public CacheManager cacheManager() {
        return cacheManager;
    }

    /** 단순 TTL: 60초마다 전체 비움 (최대 60초 지연 반영 허용 데이터만 캐시할 것) */
    @Scheduled(fixedRate = TTL_MS, initialDelay = TTL_MS)
    public void evictAll() {
        cacheManager.getCacheNames().forEach(name -> {
            var cache = cacheManager.getCache(name);
            if (cache != null) cache.clear();
        });
    }
}
