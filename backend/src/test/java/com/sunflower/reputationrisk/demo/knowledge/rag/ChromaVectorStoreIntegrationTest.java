package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.chroma.vectorstore.ChromaApi;
import org.springframework.ai.chroma.vectorstore.ChromaVectorStore;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@EnabledIfEnvironmentVariable(named="RUN_CHROMA_INTEGRATION_TEST",matches="true")
class ChromaVectorStoreIntegrationTest {
    @Test
    void writesSearchesMetadataAndReopensPersistedCollection() throws Exception {
        String baseUrl=System.getenv().getOrDefault("CHROMA_BASE_URL","http://localhost:8000");
        String collection="reputation_risk_knowledge_it";
        EmbeddingModel embedding=embedding();
        ChromaApi api=ChromaApi.builder().baseUrl(baseUrl).restClientBuilder(RestClient.builder()).build();
        ChromaVectorStore first=store(api,embedding,collection);
        first.afterPropertiesSet();
        first.add(List.of(
                Document.builder().id("CASE-IT:CVER-1:CASE_HANDLING:1").text("分期手续费争议处置").metadata("knowledgeType","CASE").metadata("chunkType","CASE_HANDLING").build(),
                Document.builder().id("SOP-IT:SVER-1:SOP_STEP:1").text("网点排队流程").metadata("knowledgeType","SOP").metadata("chunkType","SOP_STEP").build()));

        ChromaVectorStore reopened=store(ChromaApi.builder().baseUrl(baseUrl).restClientBuilder(RestClient.builder()).build(),embedding,collection);
        reopened.afterPropertiesSet();
        List<Document> hits=reopened.similaritySearch(SearchRequest.builder().query("分期手续费怎么处理").topK(1).similarityThreshold(0d).build());

        assertThat(hits).hasSize(1);
        assertThat(hits.getFirst().getId()).isEqualTo("CASE-IT:CVER-1:CASE_HANDLING:1");
        assertThat(hits.getFirst().getMetadata()).containsEntry("knowledgeType","CASE").containsEntry("chunkType","CASE_HANDLING");
        assertThat(api.countEmbeddings("SpringAiTenant","SpringAiDatabase",collection)).isGreaterThanOrEqualTo(2);
    }

    private static ChromaVectorStore store(ChromaApi api,EmbeddingModel embedding,String collection){return ChromaVectorStore.builder(api,embedding).tenantName("SpringAiTenant").databaseName("SpringAiDatabase").collectionName(collection).initializeSchema(true).build();}
    private static EmbeddingModel embedding(){EmbeddingModel model=mock(EmbeddingModel.class);when(model.embed(any(Document.class))).thenAnswer(invocation->vector(((Document)invocation.getArgument(0)).getText()));when(model.embed(any(List.class),any(),any())).thenAnswer(invocation->((List<Document>)invocation.getArgument(0)).stream().map(document->vector(document.getText())).toList());when(model.embed(any(String.class))).thenAnswer(invocation->vector(invocation.getArgument(0)));when(model.dimensions()).thenReturn(3);return model;}
    private static float[] vector(String text){return text.contains("分期")||text.contains("手续费")?new float[]{1f,0f,0f}:new float[]{0f,1f,0f};}
}
