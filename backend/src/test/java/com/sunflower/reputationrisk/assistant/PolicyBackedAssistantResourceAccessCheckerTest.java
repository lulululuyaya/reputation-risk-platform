package com.sunflower.reputationrisk.assistant;

import com.sunflower.reputationrisk.assistant.api.AssistantPageType;
import com.sunflower.reputationrisk.auth.LocalAuthorizationPolicy;
import com.sunflower.reputationrisk.auth.LocalUser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PolicyBackedAssistantResourceAccessCheckerTest {
    private static final String EVENT_ID = "EVT-01J0000000000";
    private final LocalAuthorizationPolicy policy = mock(LocalAuthorizationPolicy.class);
    private final PolicyBackedAssistantResourceAccessChecker checker = new PolicyBackedAssistantResourceAccessChecker(policy);
    private final LocalUser user = new LocalUser("USR-1", "handler", "", "", "", "经办人", "OPERATIONS", "运营管理部",
            "DEPARTMENT", true, List.of("BUSINESS_HANDLER"), List.of("OPERATIONS"));

    @Test
    void usesTheSameEventScopePolicyAsEventDetail() {
        when(policy.canViewEvent(user, EVENT_ID)).thenReturn(true);

        assertThatCode(() -> checker.verifyReadable(AssistantPageType.EVENT_DETAIL, EVENT_ID, user)).doesNotThrowAnyException();

        verify(policy).canViewEvent(user, EVENT_ID);
    }

    @Test
    void deniesOutOfScopeAndUnauthenticatedResourcesBeforeToolsCanReadThem() {
        when(policy.canViewEvent(user, EVENT_ID)).thenReturn(false);

        assertThatThrownBy(() -> checker.verifyReadable(AssistantPageType.EVENT_DETAIL, EVENT_ID, user))
                .isInstanceOf(AssistantAccessDeniedException.class);
        assertThatThrownBy(() -> checker.verifyReadable(AssistantPageType.EVENT_DETAIL, EVENT_ID, null))
                .isInstanceOf(AssistantAccessDeniedException.class);
    }
}
