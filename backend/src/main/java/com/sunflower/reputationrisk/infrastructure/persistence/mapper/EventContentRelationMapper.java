package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.EventContentRelation;
import org.apache.ibatis.annotations.Param;

public interface EventContentRelationMapper {
    int insert(EventContentRelation eventContentRelation);
    EventContentRelation findById(@Param("id") Long id);
}
