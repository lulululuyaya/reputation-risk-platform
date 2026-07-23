package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.businessfoundation.query.IssueDepartmentRouteRow;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface IssueDepartmentMappingMapper {
    List<IssueDepartmentRouteRow> findEnabledRoutesByIssueCode(@Param("issueCode") String issueCode);
}
