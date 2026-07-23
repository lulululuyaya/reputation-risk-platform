package com.sunflower.reputationrisk.multiagent;

import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGateway;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MultiAgentModelClientBeanBoundaryTest {
    @Test
    void multiAgentSpecificClientDoesNotReplaceTheSharedHttpModelGateway() {
        assertThat(ModelGateway.class.isAssignableFrom(MultiAgentModelClient.class)).isFalse();
    }
}
