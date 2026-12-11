package com.app.trycatch.dto.ai;

import java.util.List;

/** 브라우저 → Spring → AI 서버 POST /chat 요청 */
public record AiChatRequestDTO(String question, List<Turn> history) {

    public record Turn(String role, String content) {}
}
