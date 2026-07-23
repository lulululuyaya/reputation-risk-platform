package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.SourcePlatform;
import org.apache.ibatis.annotations.Param;

public interface SourcePlatformMapper {
    int insert(SourcePlatform sourcePlatform);
    SourcePlatform findById(@Param("id") Long id);
    SourcePlatform findByPlatformCode(@Param("platformCode") String platformCode);
}
