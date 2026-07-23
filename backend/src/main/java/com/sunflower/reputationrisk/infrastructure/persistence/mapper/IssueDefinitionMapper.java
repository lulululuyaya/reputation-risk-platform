package com.sunflower.reputationrisk.infrastructure.persistence.mapper;

import com.sunflower.reputationrisk.infrastructure.persistence.entity.IssueDefinition;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface IssueDefinitionMapper {
    IssueDefinition findByIssueCode(@Param("issueCode") String issueCode);
    IssueDefinition findAnyByIssueCode(@Param("issueCode") String issueCode);
    List<IssueDefinition> findEnabled();
}
