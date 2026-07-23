package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.PublisherAccount;
import org.apache.ibatis.annotations.Param;

public interface PublisherAccountMapper {
    int insert(PublisherAccount publisherAccount);
    PublisherAccount findById(@Param("id") Long id);
    PublisherAccount findByPlatformIdAndSourceAccountId(
            @Param("platformId") Long platformId,
            @Param("sourceAccountId") String sourceAccountId);
}
