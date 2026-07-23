package com.sunflower.reputationrisk.businessfoundation;

import com.sunflower.reputationrisk.businessfoundation.api.ActiveRiskRuleSetResponse;
import com.sunflower.reputationrisk.businessfoundation.time.BusinessClock;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.*;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@Profile({"local", "mock-local"})
public class BusinessFoundationAdminService {
    private final OrganizationUnitMapper organizationUnits; private final BusinessCategoryMapper categories;
    private final IssueDefinitionMapper issues; private final RiskRuleSetMapper ruleSets;
    private final RiskLevelConfigMapper levels; private final RiskTriggerRuleMapper triggers;
    private final BusinessClock clock; private final BusinessFoundationIntegrityValidator validator;
    public BusinessFoundationAdminService(OrganizationUnitMapper organizationUnits, BusinessCategoryMapper categories,
            IssueDefinitionMapper issues, RiskRuleSetMapper ruleSets, RiskLevelConfigMapper levels,
            RiskTriggerRuleMapper triggers, BusinessClock clock, BusinessFoundationIntegrityValidator validator) {
        this.organizationUnits = organizationUnits; this.categories = categories; this.issues = issues; this.ruleSets = ruleSets;
        this.levels = levels; this.triggers = triggers; this.clock = clock; this.validator = validator;
    }
    public List<OrganizationUnit> organizationUnits() { return organizationUnits.findEnabled(); }
    public List<BusinessCategory> businessCategories() { return categories.findEnabled(); }
    public List<IssueDefinition> issues() { return issues.findEnabled(); }
    public Optional<ActiveRiskRuleSetResponse> activeRuleSet() {
        RiskRuleSet set = ruleSets.findEffectiveAt(clock.now());
        if (set == null) return Optional.empty();
        List<RiskLevelConfig> configs = levels.findByRuleSetId(set.getId()); validator.validateRiskLevels(configs);
        return Optional.of(new ActiveRiskRuleSetResponse(set.getRuleSetCode(), set.getVersionNo(), set.getStatus(), set.getRuleSource(),
                set.getEffectiveFrom(), set.getEffectiveTo(), set.getChangeReason(),
                configs.stream().map(item -> new ActiveRiskRuleSetResponse.RiskLevelResponse(item.getRiskLevel(), item.getMinScore(), item.getMaxScore(), item.getObservationHours(), item.getManualReviewRequired())).toList(),
                triggers.findEnabledByRuleSetId(set.getId()).stream().map(item -> new ActiveRiskRuleSetResponse.RiskTriggerResponse(item.getTriggerCode(), item.getScoreDelta(), item.getForcedMinLevel(), item.getManualReviewRequired(), item.getEnabled())).toList()));
    }
}
