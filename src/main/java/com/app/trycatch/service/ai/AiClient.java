package com.app.trycatch.service.ai;

import com.app.trycatch.dto.ai.AiChatRequestDTO;
import com.app.trycatch.dto.ai.AiChatResponseDTO;
import com.app.trycatch.dto.ai.AiRecommendDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * TRY-CATCH AI 서버(FastAPI) 호출 클라이언트.
 * - 내부 인증: X-Internal-Token 헤더 (토큰·주소는 환경변수 AI_BASE_URL, INTERNAL_AI_TOKEN)
 * - AI 서버 장애·미설정 시 예외를 던지지 않고 Optional.empty() → 화면은 기존 기능으로 동작
 */
@Slf4j
@Service
public class AiClient {
    private final RestClient restClient;
    private final boolean enabled;

    public AiClient(@Value("${AI_BASE_URL:}") String baseUrl,
                    @Value("${INTERNAL_AI_TOKEN:}") String token) {
        this.enabled = !baseUrl.isBlank() && !token.isBlank();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2_000);
        factory.setReadTimeout(30_000); // Claude 응답 생성 시간 고려
        this.restClient = RestClient.builder()
                .baseUrl(enabled ? baseUrl : "http://localhost")
                .requestFactory(factory)
                .defaultHeader("X-Internal-Token", token)
                .build();
        if (!enabled) log.warn("AI 서버 미설정(AI_BASE_URL/INTERNAL_AI_TOKEN) → AI 기능 비활성화");
    }

    /** 마이페이지 '딱! 맞는 원픽 공고' 맞춤 추천 */
    public Optional<AiRecommendDTO> recommend(Long memberId) {
        if (!enabled) return Optional.empty();
        try {
            return Optional.ofNullable(restClient.get()
                    .uri("/recommend/{memberId}", memberId)
                    .retrieve()
                    .body(AiRecommendDTO.class));
        } catch (RestClientException e) {
            log.warn("AI 추천 실패 memberId={}: {}", memberId, e.getMessage());
            return Optional.empty();
        }
    }

    /** 체험 공고 RAG 상담봇 */
    public Optional<AiChatResponseDTO> chat(AiChatRequestDTO request) {
        if (!enabled) return Optional.empty();
        try {
            return Optional.ofNullable(restClient.post()
                    .uri("/chat")
                    .body(request)
                    .retrieve()
                    .body(AiChatResponseDTO.class));
        } catch (RestClientException e) {
            log.warn("AI 상담봇 실패: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** 공고 등록/수정 후 벡터 색인 갱신. 화면 응답을 막지 않도록 비동기로 보냄 */
    public void reindexProgramAsync(Long programId) {
        if (!enabled || programId == null) return;
        CompletableFuture.runAsync(() -> {
            try {
                restClient.post().uri("/index/programs/{id}", programId).retrieve().toBodilessEntity();
            } catch (RestClientException e) {
                log.warn("AI 색인 갱신 실패 programId={}: {}", programId, e.getMessage());
            }
        });
    }
}
