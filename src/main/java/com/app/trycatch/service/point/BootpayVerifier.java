package com.app.trycatch.service.point;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;

/**
 * Bootpay 서버 측 영수증 검증 (REST API v2).
 * BOOTPAY_REST_APPLICATION_ID + BOOTPAY_PRIVATE_KEY 환경변수가 모두 있을 때만 활성화된다.
 * 미설정이면 isEnabled()=false → PointService 는 금액·중복 검증만 수행한다.
 */
@Slf4j
@Component
public class BootpayVerifier {
    private static final int STATUS_PAID = 1; // Bootpay receipt status: 1 = 결제 완료

    private final RestClient restClient;
    private final String applicationId;
    private final String privateKey;
    private final boolean enabled;

    public BootpayVerifier(@Value("${bootpay.rest-application-id:}") String applicationId,
                           @Value("${bootpay.private-key:}") String privateKey) {
        this.applicationId = applicationId;
        this.privateKey = privateKey;
        this.enabled = !applicationId.isBlank() && !privateKey.isBlank();
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3_000);
        factory.setReadTimeout(10_000);
        this.restClient = RestClient.builder()
                .baseUrl("https://api.bootpay.co.kr/v2")
                .requestFactory(factory)
                .build();
        if (!enabled) log.warn("Bootpay 서버 검증 미설정(BOOTPAY_REST_APPLICATION_ID/BOOTPAY_PRIVATE_KEY) → 금액·중복 검증만 수행");
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 영수증이 결제 완료 상태이고, 주문번호·결제금액이 기대값과 일치하면 true.
     * 네트워크 오류 등 확인할 수 없으면 false (충전하지 않음).
     */
    public boolean verify(String receiptId, String expectedOrderId, int expectedPrice) {
        try {
            JsonNode token = restClient.post()
                    .uri("/request/token")
                    .body(Map.of("application_id", applicationId, "private_key", privateKey))
                    .retrieve()
                    .body(JsonNode.class);
            String accessToken = token == null ? null : token.path("access_token").asText(null);
            if (accessToken == null) {
                log.warn("Bootpay 토큰 발급 실패");
                return false;
            }

            JsonNode receipt = restClient.get()
                    .uri("/receipt/{receiptId}", receiptId)
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(JsonNode.class);
            if (receipt == null) return false;

            boolean paid = receipt.path("status").asInt(-1) == STATUS_PAID;
            boolean orderMatches = expectedOrderId.equals(receipt.path("order_id").asText(null));
            boolean priceMatches = receipt.path("price").asInt(-1) == expectedPrice;
            if (!(paid && orderMatches && priceMatches)) {
                log.warn("Bootpay 영수증 불일치 receiptId={} paid={} orderMatches={} priceMatches={}",
                        receiptId, paid, orderMatches, priceMatches);
            }
            return paid && orderMatches && priceMatches;
        } catch (RestClientException e) {
            log.warn("Bootpay 영수증 조회 실패 receiptId={}: {}", receiptId, e.getMessage());
            return false;
        }
    }
}
