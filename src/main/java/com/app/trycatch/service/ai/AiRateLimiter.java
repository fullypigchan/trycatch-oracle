package com.app.trycatch.service.ai;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 상담봇 LLM 비용 보호용 인메모리 호출 제한 (1시간 고정 윈도우).
 * - IP당 시간당 PER_IP_LIMIT회: 세션 쿠키 없이 호출해도 우회 불가
 * - 전체 시간당 GLOBAL_LIMIT회: 여러 IP로 분산해도 비용 상한
 * 서버 1대 구성이므로 인메모리로 충분하다(재시작 시 초기화).
 */
@Component
public class AiRateLimiter {
    private static final long WINDOW_MILLIS = 3_600_000L;
    private static final int PER_IP_LIMIT = 20;
    private static final int GLOBAL_LIMIT = 300;
    private static final int MAX_TRACKED_IPS = 10_000;

    private final ConcurrentHashMap<String, Window> perIp = new ConcurrentHashMap<>();
    private Window global = new Window(0);

    /** 허용되면 카운트를 1 올리고 true, 한도 초과면 false */
    public synchronized boolean tryAcquire(String clientIp) {
        long now = System.currentTimeMillis();
        if (now - global.start >= WINDOW_MILLIS) global = new Window(now);
        if (perIp.size() > MAX_TRACKED_IPS) perIp.values().removeIf(w -> now - w.start >= WINDOW_MILLIS);

        Window ipWindow = perIp.compute(clientIp == null ? "unknown" : clientIp,
                (k, w) -> (w == null || now - w.start >= WINDOW_MILLIS) ? new Window(now) : w);

        if (global.count >= GLOBAL_LIMIT || ipWindow.count >= PER_IP_LIMIT) return false;
        global.count++;
        ipWindow.count++;
        return true;
    }

    private static final class Window {
        private final long start;
        private int count;

        private Window(long start) {
            this.start = start;
        }
    }
}
