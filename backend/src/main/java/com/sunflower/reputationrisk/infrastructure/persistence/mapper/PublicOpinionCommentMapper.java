package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.PublicOpinionComment;
import org.apache.ibatis.annotations.Param;

public interface PublicOpinionCommentMapper {
    int insert(PublicOpinionComment publicOpinionComment);
    PublicOpinionComment findById(@Param("id") Long id);
    PublicOpinionComment findByPlatformIdAndSourceCommentId(
            @Param("platformId") Long platformId,
            @Param("sourceCommentId") String sourceCommentId);
}
