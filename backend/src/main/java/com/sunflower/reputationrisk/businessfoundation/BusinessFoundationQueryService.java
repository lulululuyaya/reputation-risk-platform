package com.sunflower.reputationrisk.businessfoundation;

import com.sunflower.reputationrisk.businessfoundation.api.DepartmentRouteResponse;
import com.sunflower.reputationrisk.businessfoundation.api.EffectiveRiskRuleSetResponse;
import com.sunflower.reputationrisk.businessfoundation.api.IssueRouteResponse;
import com.sunflower.reputationrisk.businessfoundation.api.RiskRuleItemResponse;
import com.sunflower.reputationrisk.businessfoundation.api.RoutingConditionResponse;
import com.sunflower.reputationrisk.businessfoundation.query.IssueDepartmentRouteRow;
import com.sunflower.reputationrisk.businessfoundation.time.BusinessClock;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.IssueDefinition;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskRuleItem;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskRuleSet;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.IssueDefinitionMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.IssueDepartmentMappingMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RiskRuleItemMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RiskRuleSetMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@Profile({"local", "mock-local"})
public class BusinessFoundationQueryService {
    private final IssueDefinitionMapper issueDefinitionMapper;
    private final IssueDepartmentMappingMapper issueDepartmentMappingMapper;
    private final RiskRuleSetMapper riskRuleSetMapper;
    private final RiskRuleItemMapper riskRuleItemMapper;
    private final BusinessClock businessClock;

    public BusinessFoundationQueryService(IssueDefinitionMapper issueDefinitionMapper,
                                          IssueDepartmentMappingMapper issueDepartmentMappingMapper,
                                          RiskRuleSetMapper riskRuleSetMapper,
                                          RiskRuleItemMapper riskRuleItemMapper,
                                          BusinessClock businessClock) {
        this.issueDefinitionMapper = issueDefinitionMapper;
        this.issueDepartmentMappingMapper = issueDepartmentMappingMapper;
        this.riskRuleSetMapper = riskRuleSetMapper;
        this.riskRuleItemMapper = riskRuleItemMapper;
        this.businessClock = businessClock;
    }

    public Optional<IssueRouteResponse> findIssueRoute(String issueCode) {
        if (issueCode == null || issueCode.isBlank()) {
            return Optional.empty();
        }
        IssueDefinition issue = issueDefinitionMapper.findByIssueCode(issueCode.trim());
        if (issue == null) {
            return Optional.empty();
        }
        List<IssueDepartmentRouteRow> rows = issueDepartmentMappingMapper.findEnabledRoutesByIssueCode(issue.getIssueCode());
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        IssueDepartmentRouteRow first = rows.getFirst();
        return Optional.of(new IssueRouteResponse(
                issue.getIssueCode(), issue.getIssueName(), issue.getIssueDescription(),
                first.businessCategoryCode(), first.businessCategoryName(), rows.stream().map(this::toRoute).toList()));
    }

    public Optional<EffectiveRiskRuleSetResponse> findCurrentEffectiveRiskRuleSet() {
        RiskRuleSet ruleSet = riskRuleSetMapper.findEffectiveAt(businessClock.now());
        if (ruleSet == null) {
            return Optional.empty();
        }
        List<RiskRuleItemResponse> items = riskRuleItemMapper.findEnabledByRuleSetId(ruleSet.getId()).stream()
                .map(this::toRuleItem)
                .toList();
        return Optional.of(new EffectiveRiskRuleSetResponse(
                ruleSet.getRuleSetCode(), ruleSet.getVersionNo(), ruleSet.getStatus(), ruleSet.getEffectiveFrom(),
                ruleSet.getEffectiveTo(), ruleSet.getChangeReason(), items));
    }

    private DepartmentRouteResponse toRoute(IssueDepartmentRouteRow row) {
        RoutingConditionResponse condition = row.conditionCode() == null ? null : new RoutingConditionResponse(
                row.conditionCode(), row.conditionParams());
        return new DepartmentRouteResponse(row.unitCode(), row.unitName(), row.unitType(), row.mappingRole(), condition);
    }

    private RiskRuleItemResponse toRuleItem(RiskRuleItem item) {
        return new RiskRuleItemResponse(item.getItemCode(), item.getItemType(), item.getItemName(), item.getRiskLevelCode(),
                item.getScoreMin(), item.getScoreMax(), item.getObservationHours(), item.getTriggerField(),
                item.getTriggerOperator(), item.getTriggerValue(), item.getActionCode());
    }
}
