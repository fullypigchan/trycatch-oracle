package com.app.trycatch.controller.skilllog;

import com.app.trycatch.common.search.Search;
import com.app.trycatch.dto.member.IndividualMemberDTO;
import com.app.trycatch.dto.member.MemberDTO;
import com.app.trycatch.dto.skilllog.*;
import com.app.trycatch.service.skilllog.SkillLogCommentService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/skill-log/comments/**")
@RequiredArgsConstructor
@Slf4j
public class SkillLogCommentAPIController {
    private final SkillLogCommentService skillLogCommentService;
    private final HttpSession session;

    /** 세션의 로그인 회원 ID (클라이언트가 보낸 memberId는 신뢰하지 않는다) */
    private Long getLoginMemberId() {
        Object member = session.getAttribute("member");
        if (member instanceof IndividualMemberDTO individual) return individual.getId();
        if (member instanceof MemberDTO m) return m.getId();
        return null;
    }

//    추가
    @PostMapping("write")
    public ResponseEntity<Void> write(SkillLogCommentDTO skillLogCommentDTO, @RequestParam(value = "file", required = false) MultipartFile multipartFile){
        Long memberId = getLoginMemberId();
        if (memberId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        skillLogCommentDTO.setMemberId(memberId);
        skillLogCommentService.write(skillLogCommentDTO, multipartFile);
        return ResponseEntity.ok().build();
    }

//    목록
    @GetMapping("comment-list/{page}")
    public SkillLogCommentWithPagingDTO commentList(@PathVariable int page, Long id, Long memberId) {
        return skillLogCommentService.getListInSkillLog(page, id, memberId);
    }
    @GetMapping("nested-comment-list/{page}")
    public SkillLogNestedCommentWithPagingDTO commentList(@PathVariable int page, Long skillLogId, Long commentId, Long memberId) {
        return skillLogCommentService.getListInSkillLogAndParentComment(page, skillLogId, commentId);
    }

//    수정
    @PutMapping("{id}")
    public ResponseEntity<Void> update(@PathVariable Long id, SkillLogCommentDTO skillLogCommentDTO, @RequestParam(value = "file", required = false) MultipartFile multipartFile){
        Long memberId = getLoginMemberId();
        if (memberId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        if (!skillLogCommentService.isOwner(id, memberId)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        skillLogCommentDTO.setId(id);
        skillLogCommentDTO.setMemberId(memberId);
        skillLogCommentService.update(skillLogCommentDTO, multipartFile);
        return ResponseEntity.ok().build();
    }

//    삭제
    @DeleteMapping("{skillLogCommentId}")
    public ResponseEntity<Void> delete(@PathVariable Long skillLogCommentId){
        Long memberId = getLoginMemberId();
        if (memberId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        if (!skillLogCommentService.isOwner(skillLogCommentId, memberId)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        skillLogCommentService.delete(skillLogCommentId);
        return ResponseEntity.ok().build();
    }

//    좋아요
    @GetMapping("like")
    public ResponseEntity<Integer> like(SkillLogCommentLikesDTO skillLogCommentLikesDTO) {
        Long memberId = getLoginMemberId();
        if (memberId == null) return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        skillLogCommentLikesDTO.setMemberId(memberId);
        return ResponseEntity.ok(skillLogCommentService.like(skillLogCommentLikesDTO));
    }
}
