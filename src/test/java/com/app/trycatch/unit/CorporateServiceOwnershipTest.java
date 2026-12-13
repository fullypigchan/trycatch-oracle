package com.app.trycatch.unit;

import com.app.trycatch.common.enumeration.experience.ApplyStatus;
import com.app.trycatch.dto.experience.ApplyDTO;
import com.app.trycatch.dto.experience.ExperienceProgramDTO;
import com.app.trycatch.repository.corporate.CorpInviteDAO;
import com.app.trycatch.repository.corporate.CorpTeamMemberDAO;
import com.app.trycatch.repository.corporate.CorpWelfareRelDAO;
import com.app.trycatch.repository.experience.AddressProgramDAO;
import com.app.trycatch.repository.experience.ApplyDAO;
import com.app.trycatch.repository.experience.ChallengerDAO;
import com.app.trycatch.repository.experience.ExperienceProgramDAO;
import com.app.trycatch.repository.experience.ExperienceProgramFileDAO;
import com.app.trycatch.repository.experience.FeedbackDAO;
import com.app.trycatch.repository.file.CorpLogoFileDAO;
import com.app.trycatch.repository.file.FileDAO;
import com.app.trycatch.repository.member.AddressDAO;
import com.app.trycatch.repository.member.CorpMemberDAO;
import com.app.trycatch.repository.member.MemberDAO;
import com.app.trycatch.repository.qna.QnaDAO;
import com.app.trycatch.repository.skilllog.SkillLogDAO;
import com.app.trycatch.service.Alarm.IndividualAlramService;
import com.app.trycatch.service.corporate.CorporateService;
import com.app.trycatch.service.mail.MailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * CorporateService ownership / authorization tests — no DB, no Spring context.
 *
 * Key invariants under test:
 *  - A corp cannot access or change applicants that belong to another corp's program
 *  - acceptApplicants / rejectApplicants enforce corp ownership before any state change
 *  - Only APPLIED-status applicants transition; already-processed ones are skipped
 */
@Tag("unit")
@ExtendWith(MockitoExtension.class)
class CorporateServiceOwnershipTest {

    // The service has many dependencies — mock them all
    @Mock CorpMemberDAO corpMemberDAO;
    @Mock MemberDAO memberDAO;
    @Mock AddressDAO addressDAO;
    @Mock AddressProgramDAO addressProgramDAO;
    @Mock ExperienceProgramDAO experienceProgramDAO;
    @Mock CorpInviteDAO corpInviteDAO;
    @Mock CorpTeamMemberDAO corpTeamMemberDAO;
    @Mock FileDAO fileDAO;
    @Mock CorpLogoFileDAO corpLogoFileDAO;
    @Mock ExperienceProgramFileDAO experienceProgramFileDAO;
    @Mock QnaDAO qnaDAO;
    @Mock CorpWelfareRelDAO corpWelfareRelDAO;
    @Mock ApplyDAO applyDAO;
    @Mock ChallengerDAO challengerDAO;
    @Mock FeedbackDAO feedbackDAO;
    @Mock SkillLogDAO skillLogDAO;
    @Mock MailService mailService;
    @Mock IndividualAlramService individualAlramService;

    private CorporateService corporateService;

    @BeforeEach
    void setUp() {
        corporateService = new CorporateService(
                corpMemberDAO, memberDAO, addressDAO, addressProgramDAO,
                experienceProgramDAO, corpInviteDAO, corpTeamMemberDAO,
                fileDAO, corpLogoFileDAO, experienceProgramFileDAO,
                qnaDAO, corpWelfareRelDAO, applyDAO, challengerDAO,
                feedbackDAO, skillLogDAO, mailService, individualAlramService
        );
    }

    // ── acceptApplicants — ownership enforcement ───────────────────────────────

    @Test
    @DisplayName("acceptApplicants: apply not found → IllegalArgumentException")
    void acceptApplicants_applyNotFound_throwsException() {
        when(applyDAO.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> corporateService.acceptApplicants(List.of(99L), 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("지원 내역을 찾을 수 없습니다");

        verify(applyDAO, never()).setStatus(any(), any());
    }

    @Test
    @DisplayName("acceptApplicants: apply belongs to a different corp → IllegalArgumentException")
    void acceptApplicants_applyBelongsToDifferentCorp_throwsException() {
        ApplyDTO apply = applyWithStatus(10L, ApplyStatus.APPLIED, 100L);
        when(applyDAO.findById(10L)).thenReturn(Optional.of(apply));

        ExperienceProgramDTO program = programOwnedBy(99L); // owned by corp 99, not 1
        when(experienceProgramDAO.findById(100L)).thenReturn(Optional.of(program));

        assertThatThrownBy(() -> corporateService.acceptApplicants(List.of(10L), 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("다른 기업의 지원 내역");

        verify(applyDAO, never()).setStatus(any(), any());
    }

    @Test
    @DisplayName("acceptApplicants: own apply with APPLIED status → sets document_pass and creates challenger")
    void acceptApplicants_ownApply_applied_setsDocumentPass() {
        ApplyDTO apply = applyWithStatus(10L, ApplyStatus.APPLIED, 100L);
        when(applyDAO.findById(10L)).thenReturn(Optional.of(apply));

        ExperienceProgramDTO program = programOwnedBy(1L);
        program.setExperienceProgramTitle("Test Program");
        when(experienceProgramDAO.findById(100L)).thenReturn(Optional.of(program));
        when(experienceProgramDAO.findById(apply.getExperienceProgramId()))
                .thenReturn(Optional.of(program));

        corporateService.acceptApplicants(List.of(10L), 1L);

        verify(applyDAO).setStatus(10L, "document_pass");
        verify(challengerDAO).save(10L);
    }

    // ── rejectApplicants — ownership enforcement ───────────────────────────────

    @Test
    @DisplayName("rejectApplicants: apply belongs to a different corp → exception, no status change")
    void rejectApplicants_applyBelongsToDifferentCorp_throwsException() {
        ApplyDTO apply = applyWithStatus(20L, ApplyStatus.APPLIED, 200L);
        when(applyDAO.findById(20L)).thenReturn(Optional.of(apply));

        ExperienceProgramDTO program = programOwnedBy(42L); // wrong corp
        when(experienceProgramDAO.findById(200L)).thenReturn(Optional.of(program));

        assertThatThrownBy(() -> corporateService.rejectApplicants(List.of(20L), 1L))
                .isInstanceOf(IllegalArgumentException.class);

        verify(applyDAO, never()).setStatus(any(), any());
    }

    // ── acceptApplicants — already-processed applicants are skipped ────────────

    @Test
    @DisplayName("acceptApplicants: already-processed apply (DOCUMENT_PASS) is silently skipped")
    void acceptApplicants_alreadyProcessed_skipped() {
        ApplyDTO apply = applyWithStatus(30L, ApplyStatus.DOCUMENT_PASS, 300L);
        when(applyDAO.findById(30L)).thenReturn(Optional.of(apply));

        ExperienceProgramDTO program = programOwnedBy(1L);
        when(experienceProgramDAO.findById(300L)).thenReturn(Optional.of(program));

        corporateService.acceptApplicants(List.of(30L), 1L);

        // Status must NOT be changed again — it's already past APPLIED
        verify(applyDAO, never()).setStatus(any(), any());
        verify(challengerDAO, never()).save(any());
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private ApplyDTO applyWithStatus(Long applyId, ApplyStatus status, Long programId) {
        ApplyDTO dto = new ApplyDTO();
        dto.setId(applyId);
        dto.setApplyStatus(status);
        dto.setExperienceProgramId(programId);
        dto.setMemberId(999L);
        return dto;
    }

    private ExperienceProgramDTO programOwnedBy(Long corpId) {
        ExperienceProgramDTO dto = new ExperienceProgramDTO();
        dto.setId(100L);
        dto.setCorpId(corpId);
        dto.setExperienceProgramTitle("Program");
        return dto;
    }
}
