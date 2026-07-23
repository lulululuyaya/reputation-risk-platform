package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.BusinessCategory;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface BusinessCategoryMapper {
    BusinessCategory findByCategoryCode(@Param("categoryCode") String categoryCode);
    List<BusinessCategory> findEnabled();
}
