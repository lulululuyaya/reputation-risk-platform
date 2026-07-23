package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.MetricSnapshot;
import org.apache.ibatis.annotations.Param;

public interface MetricSnapshotMapper {
    int insert(MetricSnapshot metricSnapshot);
    MetricSnapshot findById(@Param("id") Long id);
}
