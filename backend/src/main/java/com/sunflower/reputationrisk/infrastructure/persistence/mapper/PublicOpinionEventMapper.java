package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.PublicOpinionEvent;
import org.apache.ibatis.annotations.Param;

public interface PublicOpinionEventMapper {
    int insert(PublicOpinionEvent publicOpinionEvent);
    PublicOpinionEvent findById(@Param("id") Long id);
    PublicOpinionEvent findByEventCode(@Param("eventCode") String eventCode);
}
