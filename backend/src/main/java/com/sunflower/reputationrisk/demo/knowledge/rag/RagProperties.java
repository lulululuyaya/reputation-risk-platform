package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@ConfigurationProperties(prefix = "rag")
@Component
public class RagProperties {
    private boolean enabled;
    private String vectorStoreType = "chroma";
    private String storeDirectory = "./runtime/rag";
    private Chroma chroma = new Chroma();
    private int finalTopK = 8;
    private int candidateMultiplier = 3;
    private int minimumCandidateTopK = 12;
    private double similarityThreshold = .35d;
    private double vectorWeight = .65d;
    private double ruleWeight = .35d;
    public boolean isEnabled(){ return enabled; } public void setEnabled(boolean enabled){this.enabled=enabled;}
    public String getVectorStoreType(){return vectorStoreType;} public void setVectorStoreType(String value){this.vectorStoreType=value;}
    public String getStoreDirectory(){return storeDirectory;} public void setStoreDirectory(String value){this.storeDirectory=value;}
    public Chroma getChroma(){return chroma;} public void setChroma(Chroma value){this.chroma=value;}
    public int getFinalTopK(){return finalTopK;} public void setFinalTopK(int value){this.finalTopK=value;}
    public int getCandidateMultiplier(){return candidateMultiplier;} public void setCandidateMultiplier(int value){this.candidateMultiplier=value;}
    public int getMinimumCandidateTopK(){return minimumCandidateTopK;} public void setMinimumCandidateTopK(int value){this.minimumCandidateTopK=value;}
    public int candidateTopK(){return Math.max(finalTopK*candidateMultiplier,minimumCandidateTopK);}
    public double getSimilarityThreshold(){return similarityThreshold;} public void setSimilarityThreshold(double value){this.similarityThreshold=value;}
    public double getVectorWeight(){return vectorWeight;} public void setVectorWeight(double value){this.vectorWeight=value;}
    public double getRuleWeight(){return ruleWeight;} public void setRuleWeight(double value){this.ruleWeight=value;}
    public static class Chroma {
        private String baseUrl="http://localhost:8000";
        private String tenantName="SpringAiTenant";
        private String databaseName="SpringAiDatabase";
        private String collectionName="reputation_risk_knowledge_v1";
        private boolean initializeSchema=true;
        private int embeddingDimensions=1536;
        private int connectTimeoutMillis=2000;
        private int readTimeoutMillis=5000;
        public String getBaseUrl(){return baseUrl;} public void setBaseUrl(String value){this.baseUrl=value;}
        public String getTenantName(){return tenantName;} public void setTenantName(String value){this.tenantName=value;}
        public String getDatabaseName(){return databaseName;} public void setDatabaseName(String value){this.databaseName=value;}
        public String getCollectionName(){return collectionName;} public void setCollectionName(String value){this.collectionName=value;}
        public boolean isInitializeSchema(){return initializeSchema;} public void setInitializeSchema(boolean value){this.initializeSchema=value;}
        public int getEmbeddingDimensions(){return embeddingDimensions;} public void setEmbeddingDimensions(int value){this.embeddingDimensions=value;}
        public int getConnectTimeoutMillis(){return connectTimeoutMillis;} public void setConnectTimeoutMillis(int value){this.connectTimeoutMillis=value;}
        public int getReadTimeoutMillis(){return readTimeoutMillis;} public void setReadTimeoutMillis(int value){this.readTimeoutMillis=value;}
    }
}
