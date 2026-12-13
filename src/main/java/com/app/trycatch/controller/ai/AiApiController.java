package com.app.trycatch.controller.ai;

import com.app.trycatch.dto.ai.AiChatRequestDTO;
import com.app.trycatch.dto.ai.AiChatResponseDTO;
import com.app.trycatch.dto.ai.AiRecommendDTO;
import com.app.trycatch.dto.member.IndividualMemberDTO;
import com.app.trycatch.dto.member.MemberDTO;
import com.app.trycatch.service.ai.AiClient;
import com.app.trycatch.service.ai.AiRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * 브라우저용 AI API. AI 서버 주소·토큰은 서버에만 있고, 브라우저는 이 컨트롤러만 호출한다.
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiApiController {
    private static final int CHAT_LIMIT_PER_HOUR = 20;   // 세션당 상담봇 호출 제한(LLM 비용 보호)
    private static final int MAX_QUESTION_LENGTH = 500;
    private static final int MAX_HISTORY = 10;

    private final AiClient aiClient;
    private final AiRateLimiter aiRateLimiter;
    private final HttpSession session;

    /** 마이페이지 원픽 공고 AI 추천 (개인회원 로그인 필요). 실패 시 204 → 화면은 기존 인기 공고 유지 */
    @GetMapping("/recommend")
    public ResponseEntity<AiRecommendDTO> recommend() {
        Long memberId = sessionMemberId();
        if (memberId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        return aiClient.recommend(memberId)
                .filter(r -> r.items() != null && !r.items().isEmpty())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /** 체험 공고 상담봇 (비로그인 허용, 세션·IP당 시간당 20회 + 전체 시간당 300회) */
    @PostMapping("/chat")
    public ResponseEntity<AiChatResponseDTO> chat(@RequestBody AiChatRequestDTO request, HttpServletRequest httpRequest) {
        String question = request.question() == null ? "" : request.question().strip();
        if (question.isEmpty() || question.length() > MAX_QUESTION_LENGTH) {
            return ResponseEntity.badRequest().build();
        }
        // getRemoteAddr(): server.forward-headers-strategy=native(SERVER_FORWARD_HEADERS_STRATEGY) 설정 시
        // Caddy가 넣은 X-Forwarded-For 기준 실제 클라이언트 IP. 세션 쿠키 없이 호출해도 IP·전체 한도로 막힌다.
        if (!tryAcquireChatQuota() || !aiRateLimiter.tryAcquire(httpRequest.getRemoteAddr())) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .body(new AiChatResponseDTO("질문이 많아 잠시 쉬어갈게요. 1시간 뒤에 다시 물어봐 주세요.", List.of()));
        }
        List<AiChatRequestDTO.Turn> history = request.history() == null ? List.of()
                : request.history().stream()
                    .filter(t -> t != null && ("user".equals(t.role()) || "assistant".equals(t.role())) && t.content() != null)
                    .skip(Math.max(0, request.history().size() - MAX_HISTORY))
                    .map(t -> new AiChatRequestDTO.Turn(t.role(), t.content().length() > 2000 ? t.content().substring(0, 2000) : t.content()))
                    .toList();
        return aiClient.chat(new AiChatRequestDTO(question, history))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body(new AiChatResponseDTO("지금은 상담봇이 응답할 수 없어요. 잠시 후 다시 시도해 주세요.", List.of())));
    }

    @SuppressWarnings("unchecked")
    private boolean tryAcquireChatQuota() {
        long now = System.currentTimeMillis();
        synchronized (session.getId().intern()) {
            Deque<Long> calls = (Deque<Long>) session.getAttribute("aiChatCalls");
            if (calls == null) calls = new ArrayDeque<>();
            while (!calls.isEmpty() && now - calls.peekFirst() > 3_600_000L) calls.pollFirst();
            if (calls.size() >= CHAT_LIMIT_PER_HOUR) return false;
            calls.addLast(now);
            session.setAttribute("aiChatCalls", calls);
            return true;
        }
    }

    private Long sessionMemberId() {
        Object member = session.getAttribute("member");
        if (member instanceof IndividualMemberDTO individual) return individual.getId();
        if (member instanceof MemberDTO m) return m.getId();
        return null;
    }
}
