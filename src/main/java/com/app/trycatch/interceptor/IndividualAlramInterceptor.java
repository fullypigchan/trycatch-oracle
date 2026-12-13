package com.app.trycatch.interceptor;

import com.app.trycatch.dto.alarm.AlramDTO;
import com.app.trycatch.dto.member.IndividualMemberDTO;
import com.app.trycatch.service.Alarm.IndividualAlramService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;

import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class IndividualAlramInterceptor implements HandlerInterceptor {
    private final IndividualAlramService individualAlramService;

    // 화면을 렌더링하는 요청에만 알림 조회 (JSON/AJAX·리다이렉트 응답은 DB 왕복을 하지 않음)
    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView modelAndView) throws Exception {
        String viewName = modelAndView == null ? null : modelAndView.getViewName();
        if (modelAndView == null || modelAndView.getView() instanceof RedirectView
                || (viewName != null && viewName.startsWith("redirect:"))) {
            return;
        }
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("member") instanceof IndividualMemberDTO member)) {
            return;
        }

        Long memberId = member.getId();
        // 알림 3종을 쿼리 1번으로 가져와 타입별로 나눔 (각 목록은 created_datetime desc 순서 유지)
        List<AlramDTO> alrams = individualAlramService.findHeaderAlrams(memberId);
        request.setAttribute("qnaAlrams", filterByType(alrams, "qna"));
        request.setAttribute("applyAlrams", filterByType(alrams, "experience_apply"));
        request.setAttribute("skillLogAlrams", filterByType(alrams, "skill_log"));
    }

    private List<AlramDTO> filterByType(List<AlramDTO> alrams, String type) {
        return alrams.stream()
                .filter(alram -> type.equals(alram.getNotificationType()))
                .collect(Collectors.toList());
    }
}
