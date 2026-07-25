package com.sunflower.reputationrisk.demo.knowledge.rag;

import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chroma.vectorstore.ChromaApi;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class KnowledgeVectorIndexServiceTest {
    @Test
    void chromaRebuildUsesIndependentAuditTypeAndIsIdempotent() {
        RagProperties properties=properties("chroma");
        KnowledgeVectorDocument document=document();
        KnowledgeDocumentAssembler assembler=mock(KnowledgeDocumentAssembler.class);
        KnowledgeVectorIndexRepository audit=mock(KnowledgeVectorIndexRepository.class);
        VectorStore store=mock(VectorStore.class);
        EmbeddingModel embedding=mock(EmbeddingModel.class);
        ChromaApi api=mock(ChromaApi.class);
        DistributedIdGenerator ids=new DistributedIdGenerator(1);
        when(assembler.allPublished()).thenReturn(List.of(document));
        when(audit.indexed(document.documentId(),"chroma",document.fingerprint())).thenReturn(false,true);
        when(api.getCollection(any(),any(),any())).thenReturn(new ChromaApi.Collection("collection-id","reputation_risk_knowledge_v1",Map.of()));
        KnowledgeVectorIndexService service=new KnowledgeVectorIndexService(assembler,audit,provider(store),provider(embedding),provider(api),ids,properties);

        Map<String,Object> first=service.rebuild();
        Map<String,Object> second=service.rebuild();

        assertThat(first).containsEntry("available",true).containsEntry("created",1).containsEntry("vectorStoreType","chroma");
        assertThat(second).containsEntry("created",0).containsEntry("skipped",1);
        verify(audit).indexed(anyLong(),any(),eq(document),any(),eq("chroma"));
    }

    @Test
    void unavailableChromaStopsBeforeCreatingPerDocumentFailures() {
        RagProperties properties=properties("chroma");
        KnowledgeDocumentAssembler assembler=mock(KnowledgeDocumentAssembler.class);
        KnowledgeVectorIndexRepository audit=mock(KnowledgeVectorIndexRepository.class);
        KnowledgeVectorIndexService service=new KnowledgeVectorIndexService(assembler,audit,provider(null),provider(mock(EmbeddingModel.class)),provider(null),new DistributedIdGenerator(1),properties);

        assertThat(service.rebuild()).containsEntry("available",false).containsEntry("failed",0);
        verify(assembler,never()).allPublished();
        verify(audit,never()).failed(anyLong(),any(),any(),any(),any(),any());
    }

    @Test
    void simpleRebuildStillSavesJsonStore() {
        RagProperties properties=properties("simple");
        KnowledgeDocumentAssembler assembler=mock(KnowledgeDocumentAssembler.class);
        when(assembler.allPublished()).thenReturn(List.of());
        SimpleVectorStore store=mock(SimpleVectorStore.class);
        KnowledgeVectorIndexService service=new KnowledgeVectorIndexService(assembler,mock(KnowledgeVectorIndexRepository.class),provider(store),provider(mock(EmbeddingModel.class)),provider(null),new DistributedIdGenerator(1),properties);

        assertThat(service.rebuild()).containsEntry("available",true);
        verify(store).save(RagVectorStoreConfiguration.vectorFile(properties));
    }

    private static RagProperties properties(String type){RagProperties value=new RagProperties();value.setEnabled(true);value.setVectorStoreType(type);return value;}
    private static KnowledgeVectorDocument document(){return KnowledgeVectorDocument.of("CASE","CASE-001","CVER-001","CASE_HANDLING",4,"处置内容",Map.of("knowledgeType","CASE","knowledgePublicId","CASE-001","chunkType","CASE_HANDLING"));}
    @SuppressWarnings("unchecked") private static <T> ObjectProvider<T> provider(T value){ObjectProvider<T> provider=mock(ObjectProvider.class);when(provider.getIfAvailable()).thenReturn(value);return provider;}
}
