package com.app.trycatch.controller.experience;

import com.app.trycatch.common.enumeration.experience.ExperienceProgramStatus;
import com.app.trycatch.domain.experience.ApplyVO;
import com.app.trycatch.dto.experience.ExperienceProgramDTO;
import com.app.trycatch.dto.member.IndividualMemberDTO;
import com.app.trycatch.mapper.experience.ExperienceProgramMapper;
import com.app.trycatch.repository.experience.ApplyDAO;
import com.app.trycatch.service.Alarm.CorporateAlramService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/apply")
@RequiredArgsConstructor
public class ApplyController {
    private final ApplyDAO applyDAO;
    private final ExperienceProgramMapper experienceProgramMapper;
    private final CorporateAlramService corporateAlramService;
    private final HttpSession session;

    @PostMapping
    public Map<String, Object> apply(@RequestParam Long experienceProgramId) {
        Object member = session.getAttribute("member");
        if (!(member instanceof IndividualMemberDTO individualMember)) {
            return Map.of("success", false, "message", "로그인이 필요합니다.");
        }

        Long memberId = individualMember.getId();

        // 모집중인 프로그램에만 지원 가능 (마감·취소된 프로그램에도 지원이 들어가던 문제)
        ExperienceProgramDTO program = experienceProgramMapper.selectById(experienceProgramId).orElse(null);
        if (program == null || program.getExperienceProgramStatus() != ExperienceProgramStatus.RECRUITING) {
            return Map.of("success", false, "message", "모집중인 프로그램이 아닙니다.");
        }

        ApplyVO applyVO = ApplyVO.builder()
                .experienceProgramId(experienceProgramId)
                .memberId(memberId)
                .build();
        try {
            applyDAO.save(applyVO);
        } catch (DuplicateKeyException e) {
            // uk_program_member 위반 → 500 대신 안내 메시지
            return Map.of("success", false, "message", "이미 지원한 프로그램입니다.");
        }

        corporateAlramService.notify(
                program.getCorpId(),
                "experience_apply_received",
                "새로운 지원자",
                "[" + program.getExperienceProgramTitle() + "] 프로그램에 새로운 지원자가 있습니다."
        );

        return Map.of("success", true);
    }
}
