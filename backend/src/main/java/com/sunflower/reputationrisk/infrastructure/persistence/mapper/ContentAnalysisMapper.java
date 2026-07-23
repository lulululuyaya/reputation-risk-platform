package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.ContentAnalysis;
import org.apache.ibatis.annotations.Param;

public interface ContentAnalysisMapper {
    int insert(ContentAnalysis contentAnalysis);
    ContentAnalysis findById(@Param("id") Long id);
}
