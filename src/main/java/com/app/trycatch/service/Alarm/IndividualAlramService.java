package com.app.trycatch.service.Alarm;

import com.app.trycatch.dto.alarm.AlramDTO;
import com.app.trycatch.repository.alarm.IndividualAlramDAO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class IndividualAlramService {
    private final IndividualAlramDAO individualAlramDAO;


    @Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
    public List<AlramDTO> findQnaAlrams(Long memberId) {
        return individualAlramDAO.findQnaAlramsByMemberId(memberId);
    }


    @Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
    public List<AlramDTO> findApplyAlrams(Long memberId) {
        return individualAlramDAO.findApplyAlramsByMemberId(memberId);
    }


    @Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
    public List<AlramDTO> findSkillLogAlrams(Long memberId) {
        return individualAlramDAO.findSkillLogAlramsByMemberId(memberId);
    }

    // 헤더용: 3종 알림을 쿼리 1번으로 (notification_type별 목록은 created_datetime desc 순서 유지)
    @Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
    public List<AlramDTO> findHeaderAlrams(Long memberId) {
        return individualAlramDAO.findHeaderAlramsByMemberId(memberId);
    }

    public void saveNotification(AlramDTO alramDTO) {
        individualAlramDAO.save(alramDTO);
    }

    public void readAll(Long memberId) {
        individualAlramDAO.setReadByMemberId(memberId);
    }
}
