package com.sunflower.reputationrisk.analysis.integration;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContentAnalysisSchemaValidatorTest {

    @Test
    void acceptsTheM2PersistedOutputShape() {
        assertThatCode(() -> ContentAnalysisSchemaValidator.validate(valid())).doesNotThrowAnyException();
    }

    @Test
    void rejectsUnknownEnumAndUnexpectedFields() {
        Map<String, Object> invalidRisk = valid();
        invalidRisk.put("currentRiskLevel", "SEVERE");
        assertThatThrownBy(() -> ContentAnalysisSchemaValidator.validate(invalidRisk))
                .isInstanceOf(IllegalArgumentException.class);

        Map<String, Object> unexpected = valid();
        unexpected.put("department", "not allowed");
        assertThatThrownBy(() -> ContentAnalysisSchemaValidator.validate(unexpected))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private Map<String, Object> valid() {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("isRelevant", true);
        value.put("sentimentCode", "NEGATIVE");
        value.put("stanceCode", "OPPOSE");
        value.put("contentTypeCode", "COMPLAINT_RECORD");
        value.put("primaryBusinessCategoryCode", "INTEREST_FEE");
        value.put("issueCode", "FEE_NOTICE_DISPUTE");
        value.put("coreAppeal", "说明年费规则");
        value.put("riskTypeCodes", List.of("CONSUMER_RIGHTS"));
        value.put("currentRiskLevel", "LOW");
        value.put("potentialRiskLevel", "MEDIUM");
        value.put("needHandling", true);
        value.put("confidence", 0.9d);
        value.put("evidence", List.of());
        return value;
    }
}
