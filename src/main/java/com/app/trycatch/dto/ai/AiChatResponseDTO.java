package com.app.trycatch.dto.ai;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.util.List;

/** AI 서버 POST /chat 응답 (answer + 근거 공고 링크) */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AiChatResponseDTO(String answer, List<Source> sources) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Source(Long programId, String title, String company, String url) {}
}
