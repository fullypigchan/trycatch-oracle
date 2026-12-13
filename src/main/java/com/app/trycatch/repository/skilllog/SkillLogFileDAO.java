package com.app.trycatch.repository.skilllog;

import com.app.trycatch.domain.skilllog.SkillLogFileVO;
import com.app.trycatch.dto.skilllog.SkillLogDTO;
import com.app.trycatch.dto.skilllog.SkillLogFileDTO;
import com.app.trycatch.mapper.skilllog.SkillLogFileMapper;
import com.app.trycatch.mapper.skilllog.SkillLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class SkillLogFileDAO {
    private final SkillLogFileMapper skillLogFileMapper;

//    추가
    public void save(SkillLogFileVO skillLogFileVO) {
        skillLogFileMapper.insert(skillLogFileVO);
    }

//    목록
    public List<SkillLogFileDTO> findAllBySkillLogId(Long id) {
        return skillLogFileMapper.selectAllBySkillLogId(id);
    }

//    여러 글의 파일 (빈 목록이면 쿼리 생략)
    public List<SkillLogFileDTO> findAllBySkillLogIds(List<Long> skillLogIds) {
        if (skillLogIds == null || skillLogIds.isEmpty()) return new ArrayList<>();
        return skillLogFileMapper.selectAllBySkillLogIds(skillLogIds);
    }

//    삭제
    public void delete(Long id) {
        skillLogFileMapper.delete(id);
    }
}
