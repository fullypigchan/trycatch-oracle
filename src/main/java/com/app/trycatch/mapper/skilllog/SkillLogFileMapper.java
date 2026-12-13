package com.app.trycatch.mapper.skilllog;

import com.app.trycatch.domain.skilllog.SkillLogFileVO;
import com.app.trycatch.dto.skilllog.SkillLogFileDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SkillLogFileMapper {
//    추가
    public void insert(SkillLogFileVO skillLogFileVO);

//    목록
    public List<SkillLogFileDTO> selectAllBySkillLogId(Long id);
//    여러 글의 파일 (목록 N+1 제거)
    public List<SkillLogFileDTO> selectAllBySkillLogIds(@Param("skillLogIds") List<Long> skillLogIds);

//    삭제
    public void delete(Long id);
}
