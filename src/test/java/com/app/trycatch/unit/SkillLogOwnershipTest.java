package com.app.trycatch.unit;

import com.app.trycatch.dto.skilllog.SkillLogDTO;
import com.app.trycatch.repository.experience.ExperienceProgramDAO;
import com.app.trycatch.repository.experience.ExperienceProgramFileDAO;
import com.app.trycatch.repository.file.FileDAO;
import com.app.trycatch.repository.skilllog.SkillLogCommentDAO;
import com.app.trycatch.repository.skilllog.SkillLogCommentFileDAO;
import com.app.trycatch.repository.skilllog.SkillLogCommentLikesDAO;
import com.app.trycatch.repository.skilllog.SkillLogDAO;
import com.app.trycatch.repository.skilllog.SkillLogFileDAO;
import com.app.trycatch.repository.skilllog.SkillLogLikesDAO;
import com.app.trycatch.repository.skilllog.TagDAO;
import com.app.trycatch.service.skilllog.SkillLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * SkillLogService.isWriter() ownership tests — no DB, no Spring context.
 *
 * isWriter() is the guard used by SkillLogController before allowing edit/delete.
 * Testing it in isolation confirms the authorization logic is correct.
 */
@Tag("unit")
@ExtendWith(MockitoExtension.class)
class SkillLogOwnershipTest {

    @Mock SkillLogDAO skillLogDAO;
    @Mock TagDAO tagDAO;
    @Mock SkillLogLikesDAO skillLogLikesDAO;
    @Mock SkillLogFileDAO skillLogFileDAO;
    @Mock FileDAO fileDAO;
    @Mock ExperienceProgramDAO experienceProgramDAO;
    @Mock ExperienceProgramFileDAO experienceProgramFileDAO;
    @Mock SkillLogCommentDAO skillLogCommentDAO;
    @Mock SkillLogCommentFileDAO skillLogCommentFileDAO;
    @Mock SkillLogCommentLikesDAO skillLogCommentLikesDAO;

    private SkillLogService skillLogService;

    @BeforeEach
    void setUp() {
        skillLogService = new SkillLogService(
                skillLogDAO, tagDAO, skillLogLikesDAO, skillLogFileDAO, fileDAO,
                experienceProgramDAO, experienceProgramFileDAO,
                skillLogCommentDAO, skillLogCommentFileDAO, skillLogCommentLikesDAO
        );
    }

    @Test
    @DisplayName("isWriter with null skill-log id → false (no DB call)")
    void isWriter_nullId_returnsFalse() {
        assertThat(skillLogService.isWriter(null, 1L)).isFalse();
        verifyNoInteractions(skillLogDAO);
    }

    @Test
    @DisplayName("isWriter with null memberId → false (no DB call)")
    void isWriter_nullMemberId_returnsFalse() {
        assertThat(skillLogService.isWriter(1L, null)).isFalse();
        verifyNoInteractions(skillLogDAO);
    }

    @Test
    @DisplayName("isWriter when skill-log does not exist → false")
    void isWriter_skillLogNotFound_returnsFalse() {
        when(skillLogDAO.findById(99L)).thenReturn(Optional.empty());

        assertThat(skillLogService.isWriter(99L, 1L)).isFalse();
    }

    @Test
    @DisplayName("isWriter when memberId matches log owner → true")
    void isWriter_ownerMatches_returnsTrue() {
        SkillLogDTO log = new SkillLogDTO();
        log.setId(10L);
        log.setMemberId(5L);
        when(skillLogDAO.findById(10L)).thenReturn(Optional.of(log));

        assertThat(skillLogService.isWriter(10L, 5L)).isTrue();
    }

    @Test
    @DisplayName("isWriter when memberId does not match log owner → false")
    void isWriter_ownerMismatch_returnsFalse() {
        SkillLogDTO log = new SkillLogDTO();
        log.setId(10L);
        log.setMemberId(5L);
        when(skillLogDAO.findById(10L)).thenReturn(Optional.of(log));

        // requester is 7, but owner is 5
        assertThat(skillLogService.isWriter(10L, 7L)).isFalse();
    }
}
