package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.OrganizationUnit;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface OrganizationUnitMapper {
    OrganizationUnit findByUnitCode(@Param("unitCode") String unitCode);
    List<OrganizationUnit> findEnabled();
}
