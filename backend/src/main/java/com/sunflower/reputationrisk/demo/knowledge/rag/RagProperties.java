package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@ConfigurationProperties(prefix = "rag")
@Component
public class RagProperties {
    private boolean enabled;
    private String vectorStoreType = "simple";
    private String storeDirectory = "./runtime/rag";
    private int topK = 8;
    private double similarityThreshold = .35d;
    private double vectorWeight = .65d;
    private double ruleWeight = .35d;
    public boolean isEnabled(){ return enabled; } public void setEnabled(boolean enabled){this.enabled=enabled;}
    public String getVectorStoreType(){return vectorStoreType;} public void setVectorStoreType(String value){this.vectorStoreType=value;}
    public String getStoreDirectory(){return storeDirectory;} public void setStoreDirectory(String value){this.storeDirectory=value;}
    public int getTopK(){return topK;} public void setTopK(int value){this.topK=value;}
    public double getSimilarityThreshold(){return similarityThreshold;} public void setSimilarityThreshold(double value){this.similarityThreshold=value;}
    public double getVectorWeight(){return vectorWeight;} public void setVectorWeight(double value){this.vectorWeight=value;}
    public double getRuleWeight(){return ruleWeight;} public void setRuleWeight(double value){this.ruleWeight=value;}
}
