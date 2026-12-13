package com.app.trycatch.unit;

import com.app.trycatch.common.enumeration.experience.ExperienceProgramStatus;
import com.app.trycatch.domain.experience.ApplyVO;
import com.app.trycatch.dto.experience.ExperienceProgramDTO;
import com.app.trycatch.dto.member.IndividualMemberDTO;
import com.app.trycatch.controller.experience.ApplyController;
import com.app.trycatch.mapper.experience.ExperienceProgramMapper;
import com.app.trycatch.repository.experience.ApplyDAO;
import com.app.trycatch.service.Alarm.CorporateAlramService;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * ApplyController.apply() unit tests — no Spring MVC context, direct instantiation.
 *
 * Key invariants:
 *  - Only RECRUITING programs accept applications; CLOSED/CANCELLED/DRAFT are rejected
 *  - Program not found → error response
 *  - DuplicateKeyException (uk_program_member) → "already applied" message, not 500
 *  - Successful apply triggers a corp notification
 */
@Tag("unit")
@ExtendWith(MockitoExtension.class)
class ApplyControllerTest {

    @Mock ApplyDAO applyDAO;
    @Mock ExperienceProgramMapper experienceProgramMapper;
    @Mock CorporateAlramService corporateAlramService;
    @Mock HttpSession session;

    private ApplyController applyController;

    @BeforeEach
    void setUp() {
        applyController = new ApplyController(applyDAO, experienceProgramMapper, corporateAlramService, session);
    }

    @Test
    @DisplayName("apply: program not found → returns error")
    void apply_programNotFound_returnsError() {
        stubLoggedInMember(1L);
        when(experienceProgramMapper.selectById(100L)).thenReturn(Optional.empty());

        Map<String, Object> result = applyController.apply(100L);

        assertThat(result).containsEntry("success", false);
        verify(applyDAO, never()).save(any());
    }

    @Test
    @DisplayName("apply: program is CLOSED → returns error (closed program validation)")
    void apply_closedProgram_returnsError() {
        stubLoggedInMember(1L);
        ExperienceProgramDTO program = programWithStatus(ExperienceProgramStatus.CLOSED, 10L);
        when(experienceProgramMapper.selectById(100L)).thenReturn(Optional.of(program));

        Map<String, Object> result = applyController.apply(100L);

        assertThat(result).containsEntry("success", false);
        assertThat(result.get("message").toString()).contains("모집중인 프로그램이 아닙니다");
        verify(applyDAO, never()).save(any());
    }

    @Test
    @DisplayName("apply: program is RECRUITING → saves apply and notifies corp")
    void apply_recruitingProgram_applySavedAndCorpNotified() {
        stubLoggedInMember(2L);
        ExperienceProgramDTO program = programWithStatus(ExperienceProgramStatus.RECRUITING, 10L);
        program.setExperienceProgramTitle("Tech Internship");
        when(experienceProgramMapper.selectById(100L)).thenReturn(Optional.of(program));

        Map<String, Object> result = applyController.apply(100L);

        assertThat(result).containsEntry("success", true);
        verify(applyDAO).save(any(ApplyVO.class));
        verify(corporateAlramService).notify(eq(10L), any(), any(), any());
    }

    @Test
    @DisplayName("apply: duplicate apply (uk_program_member violation) → user-friendly message, not 500")
    void apply_duplicateApply_returnsAlreadyAppliedMessage() {
        stubLoggedInMember(2L);
        ExperienceProgramDTO program = programWithStatus(ExperienceProgramStatus.RECRUITING, 10L);
        when(experienceProgramMapper.selectById(100L)).thenReturn(Optional.of(program));
        doThrow(new DuplicateKeyException("uk_program_member")).when(applyDAO).save(any());

        Map<String, Object> result = applyController.apply(100L);

        assertThat(result).containsEntry("success", false);
        assertThat(result.get("message").toString()).contains("이미 지원한");
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private void stubLoggedInMember(Long memberId) {
        IndividualMemberDTO member = new IndividualMemberDTO();
        member.setId(memberId);
        when(session.getAttribute("member")).thenReturn(member);
    }

    private ExperienceProgramDTO programWithStatus(ExperienceProgramStatus status, Long corpId) {
        ExperienceProgramDTO dto = new ExperienceProgramDTO();
        dto.setId(100L);
        dto.setExperienceProgramStatus(status);
        dto.setCorpId(corpId);
        dto.setExperienceProgramTitle("Program");
        return dto;
    }
}
