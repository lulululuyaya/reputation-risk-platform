package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.File;

@Configuration
@EnableConfigurationProperties(RagProperties.class)
@ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "true")
public class RagVectorStoreConfiguration {
    @Bean
    @ConditionalOnBean(EmbeddingModel.class)
    VectorStore knowledgeVectorStore(EmbeddingModel embeddingModel, RagProperties properties) {
        if (!"simple".equalsIgnoreCase(properties.getVectorStoreType())) {
            throw new IllegalStateException("M7-B currently supports only RAG_VECTOR_STORE_TYPE=simple; Chroma remains optional.");
        }
        SimpleVectorStore store = SimpleVectorStore.builder(embeddingModel).build();
        File file = vectorFile(properties);
        if (file.isFile()) store.load(file);
        return store;
    }
    static File vectorFile(RagProperties properties) { return new File(properties.getStoreDirectory(), "knowledge-simple-vector-store.json"); }
}
