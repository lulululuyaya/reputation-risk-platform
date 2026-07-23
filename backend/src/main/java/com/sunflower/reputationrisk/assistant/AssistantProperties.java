package com.sunflower.reputationrisk.assistant;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Explicit switches for the assistant MVP. Model access remains opt-in. */
@ConfigurationProperties(prefix = "assistant")
public class AssistantProperties {
    private boolean enabled = true;
    private boolean modelEnabled = false;
    private boolean knowledgeEnabled = true;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isModelEnabled() {
        return modelEnabled;
    }

    public void setModelEnabled(boolean modelEnabled) {
        this.modelEnabled = modelEnabled;
    }

    public boolean isKnowledgeEnabled() {
        return knowledgeEnabled;
    }

    public void setKnowledgeEnabled(boolean knowledgeEnabled) {
        this.knowledgeEnabled = knowledgeEnabled;
    }
}
