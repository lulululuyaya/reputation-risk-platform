package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.springframework.ai.chroma.vectorstore.ChromaApi;
import org.springframework.ai.chroma.vectorstore.ChromaVectorStore;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.io.File;

@Configuration
@EnableConfigurationProperties(RagProperties.class)
@ConditionalOnProperty(prefix = "rag", name = "enabled", havingValue = "true")
public class RagVectorStoreConfiguration {
    @Bean
    Object ragVectorStoreTypeValidator(RagProperties properties) {
        String type=properties.getVectorStoreType().toLowerCase(java.util.Locale.ROOT);
        if(!java.util.Set.of("simple","chroma").contains(type))throw new IllegalStateException("Unsupported RAG vector store type: "+properties.getVectorStoreType()+". Supported values: simple, chroma.");
        return new Object();
    }
    @Bean
    @ConditionalOnBean(EmbeddingModel.class)
    @ConditionalOnProperty(prefix="rag",name="vector-store-type",havingValue="simple")
    VectorStore simpleKnowledgeVectorStore(EmbeddingModel embeddingModel, RagProperties properties) {
        SimpleVectorStore store = SimpleVectorStore.builder(embeddingModel).build();
        File file = vectorFile(properties);
        if (file.isFile()) store.load(file);
        return store;
    }
    @Bean
    @ConditionalOnProperty(prefix="rag",name="vector-store-type",havingValue="chroma",matchIfMissing=true)
    ChromaApi knowledgeChromaApi(RagProperties properties){RagProperties.Chroma chroma=properties.getChroma();SimpleClientHttpRequestFactory requests=new SimpleClientHttpRequestFactory();requests.setConnectTimeout(chroma.getConnectTimeoutMillis());requests.setReadTimeout(chroma.getReadTimeoutMillis());return ChromaApi.builder().baseUrl(chroma.getBaseUrl()).restClientBuilder(RestClient.builder().requestFactory(requests)).build();}
    @Bean
    @Lazy
    @ConditionalOnBean(EmbeddingModel.class)
    @ConditionalOnProperty(prefix="rag",name="vector-store-type",havingValue="chroma",matchIfMissing=true)
    VectorStore chromaKnowledgeVectorStore(EmbeddingModel embeddingModel,RagProperties properties,ChromaApi knowledgeChromaApi){RagProperties.Chroma chroma=properties.getChroma();return ChromaVectorStore.builder(knowledgeChromaApi,embeddingModel).tenantName(chroma.getTenantName()).databaseName(chroma.getDatabaseName()).collectionName(chroma.getCollectionName()).initializeSchema(chroma.isInitializeSchema()).build();}
    static File vectorFile(RagProperties properties) { return new File(properties.getStoreDirectory(), "knowledge-simple-vector-store.json"); }
}
