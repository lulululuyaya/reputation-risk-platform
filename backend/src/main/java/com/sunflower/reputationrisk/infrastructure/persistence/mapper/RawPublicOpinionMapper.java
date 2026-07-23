package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.RawPublicOpinion;
import org.apache.ibatis.annotations.Param;

public interface RawPublicOpinionMapper {
    int insert(RawPublicOpinion rawPublicOpinion);
    RawPublicOpinion findById(@Param("id") Long id);
    RawPublicOpinion findByPlatformIdAndSourceContentId(
            @Param("platformId") Long platformId,
            @Param("sourceContentId") String sourceContentId);
}
