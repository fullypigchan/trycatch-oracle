package com.app.trycatch.interceptor;

import com.app.trycatch.dto.alarm.CorpAlramDTO;
import com.app.trycatch.dto.member.CorpMemberDTO;
import com.app.trycatch.service.Alarm.CorporateAlramService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.view.RedirectView;

import java.util.List;

@Component
@RequiredArgsConstructor
public class CorporateAlarmInterceptor implements HandlerInterceptor {
    private final CorporateAlramService corporateAlramService;

    // 화면을 렌더링하는 요청에만 알림 조회 (JSON/AJAX·리다이렉트 응답은 DB 왕복을 하지 않음)
    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView modelAndView) throws Exception {
        String viewName = modelAndView == null ? null : modelAndView.getViewName();
        if (modelAndView == null || modelAndView.getView() instanceof RedirectView
                || (viewName != null && viewName.startsWith("redirect:"))) {
            return;
        }
        HttpSession session = request.getSession(false);
        if (session == null || !(session.getAttribute("member") instanceof CorpMemberDTO member)) {
            return;
        }

        Long corpId = member.getId();
        // 목록 1번 조회로 안읽음 여부까지 판단 (별도 count 쿼리 생략)
        List<CorpAlramDTO> corpAlrams = corporateAlramService.list(corpId);
        request.setAttribute("corpAlrams", corpAlrams);
        request.setAttribute("hasUnreadCorpAlrams", hasUnread(corpAlrams));
    }

    // selectUnreadCountByCorpId와 같은 조건(notification_is_read = false)을 이미 조회한 목록에서 판단
    private boolean hasUnread(List<CorpAlramDTO> alrams) {
        return alrams.stream().anyMatch(alram -> Boolean.FALSE.equals(alram.getNotificationIsRead()));
    }
}
