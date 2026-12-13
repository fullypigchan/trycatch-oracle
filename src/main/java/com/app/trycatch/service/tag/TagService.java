package com.app.trycatch.service.tag;

import com.app.trycatch.repository.skilllog.TagDAO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = Exception.class)
public class TagService {
    private final TagDAO tagDAO;

    @Transactional(propagation = Propagation.SUPPORTS, readOnly = true)
    @Cacheable("allTags")   // 60초 TTL (config/CacheConfig)
    public List<String> selectAll(){
        return tagDAO.findAll();
    }
}
