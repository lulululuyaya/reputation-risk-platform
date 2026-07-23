package com.sunflower.reputationrisk.businessfoundation;

import com.sunflower.reputationrisk.businessfoundation.api.EffectiveRiskRuleSetResponse;
import com.sunflower.reputationrisk.businessfoundation.api.IssueRouteResponse;
import com.sunflower.reputationrisk.businessfoundation.query.IssueDepartmentRouteRow;
import com.sunflower.reputationrisk.businessfoundation.time.BusinessClock;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.IssueDefinition;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskRuleItem;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskRuleSet;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.IssueDefinitionMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.IssueDepartmentMappingMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RiskRuleItemMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RiskRuleSetMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BusinessFoundationQueryServiceTest {

    @Test
    void returnsCompleteAuditableRouteForIssueCode() {
        IssueDefinitionMapper issueDefinitionMapper = mock(IssueDefinitionMapper.class);
        IssueDepartmentMappingMapper mappingMapper = mock(IssueDepartmentMappingMapper.class);
        RiskRuleSetMapper ruleSetMapper = mock(RiskRuleSetMapper.class);
        RiskRuleItemMapper ruleItemMapper = mock(RiskRuleItemMapper.class);
        BusinessClock businessClock = mock(BusinessClock.class);
        BusinessFoundationQueryService service = new BusinessFoundationQueryService(
                issueDefinitionMapper, mappingMapper, ruleSetMapper, ruleItemMapper, businessClock);

        IssueDefinition issue = new IssueDefinition();
        issue.setIssueCode("ISSUE_09");
        issue.setIssueName("催收管理");
        issue.setIssueDescription("催收沟通频率、方式和合规性");
        when(issueDefinitionMapper.findByIssueCode("ISSUE_09")).thenReturn(issue);
        when(mappingMapper.findEnabledRoutesByIssueCode("ISSUE_09")).thenReturn(List.of(
                row("OU-COLLECTION", "催收管理部", "PRIMARY", "", null),
                row("OU-CONSUMER-PROTECTION", "消费者权益保护部", "ASSIST", "", null),
                row("OU-LEGAL-COMPLIANCE", "法务合规部", "CONDITIONAL", "RISK_AT_LEAST_HIGH", "{\"minimumRiskLevel\":\"HIGH\"}"),
                row("OU-OPINION-MGMT", "舆情管理部", "CC", "", null)
        ));

        IssueRouteResponse route = service.findIssueRoute(" ISSUE_09 ").orElseThrow();

        assertThat(route.issueCode()).isEqualTo("ISSUE_09");
        assertThat(route.businessCategoryCode()).isEqualTo("COLLECTION_METHOD");
        assertThat(route.routes()).extracting("mappingRole")
                .containsExactly("PRIMARY", "ASSIST", "CONDITIONAL", "CC");
        assertThat(route.routes().get(2).condition().conditionCode()).isEqualTo("RISK_AT_LEAST_HIGH");
        assertThat(route.routes().get(2).condition().conditionParams()).contains("HIGH");
    }

    @Test
    void queriesRiskRuleSetAtBusinessClockTime() {
        IssueDefinitionMapper issueDefinitionMapper = mock(IssueDefinitionMapper.class);
        IssueDepartmentMappingMapper mappingMapper = mock(IssueDepartmentMappingMapper.class);
        RiskRuleSetMapper ruleSetMapper = mock(RiskRuleSetMapper.class);
        RiskRuleItemMapper ruleItemMapper = mock(RiskRuleItemMapper.class);
        BusinessClock businessClock = mock(BusinessClock.class);
        BusinessFoundationQueryService service = new BusinessFoundationQueryService(
                issueDefinitionMapper, mappingMapper, ruleSetMapper, ruleItemMapper, businessClock);

        LocalDateTime businessNow = LocalDateTime.of(2026, 7, 21, 10, 0);
        when(businessClock.now()).thenReturn(businessNow);
        RiskRuleSet ruleSet = new RiskRuleSet();
        ruleSet.setId(7L);
        ruleSet.setRuleSetCode("RISK_BASELINE");
        ruleSet.setVersionNo(1);
        ruleSet.setStatus("PUBLISHED");
        ruleSet.setEffectiveFrom(LocalDateTime.of(2026, 1, 1, 0, 0));
        ruleSet.setChangeReason("baseline");
        when(ruleSetMapper.findEffectiveAt(businessNow)).thenReturn(ruleSet);
        RiskRuleItem item = new RiskRuleItem();
        item.setItemCode("RISK_BOUNDARY_LOW");
        item.setItemType("RISK_LEVEL_BOUNDARY");
        item.setItemName("低风险分值边界");
        item.setRiskLevelCode("LOW");
        item.setScoreMin(BigDecimal.ZERO);
        item.setScoreMax(new BigDecimal("39"));
        when(ruleItemMapper.findEnabledByRuleSetId(7L)).thenReturn(List.of(item));

        EffectiveRiskRuleSetResponse response = service.findCurrentEffectiveRiskRuleSet().orElseThrow();

        assertThat(response.ruleSetCode()).isEqualTo("RISK_BASELINE");
        assertThat(response.versionNo()).isEqualTo(1);
        assertThat(response.items()).singleElement().satisfies(result -> {
            assertThat(result.itemType()).isEqualTo("RISK_LEVEL_BOUNDARY");
            assertThat(result.scoreMax()).isEqualByComparingTo("39");
        });
        verify(ruleSetMapper).findEffectiveAt(businessNow);
    }

    @Test
    void rejectsBlankOrUnknownIssueCodeWithoutQueryingRoutes() {
        IssueDefinitionMapper issueDefinitionMapper = mock(IssueDefinitionMapper.class);
        IssueDepartmentMappingMapper mappingMapper = mock(IssueDepartmentMappingMapper.class);
        BusinessFoundationQueryService service = new BusinessFoundationQueryService(
                issueDefinitionMapper, mappingMapper, mock(RiskRuleSetMapper.class), mock(RiskRuleItemMapper.class), mock(BusinessClock.class));

        assertThat(service.findIssueRoute(" ")).isEmpty();
        when(issueDefinitionMapper.findByIssueCode("ISSUE_UNKNOWN")).thenReturn(null);
        assertThat(service.findIssueRoute("ISSUE_UNKNOWN")).isEmpty();
        verify(issueDefinitionMapper).findByIssueCode("ISSUE_UNKNOWN");
    }

    private IssueDepartmentRouteRow row(String unitCode, String unitName, String role, String conditionCode, String conditionParams) {
        return new IssueDepartmentRouteRow("COLLECTION_METHOD", "催收方式", unitCode, unitName,
                "MIDDLE_DEPARTMENT", role, conditionCode, conditionParams);
    }
}
