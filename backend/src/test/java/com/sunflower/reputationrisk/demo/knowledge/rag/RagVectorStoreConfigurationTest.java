package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chroma.vectorstore.ChromaApi;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class RagVectorStoreConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(EmbeddingModel.class, () -> mock(EmbeddingModel.class))
            .withUserConfiguration(RagVectorStoreConfiguration.class);

    @Test
    void selectsSimpleVectorStore() {
        runner.withPropertyValues("rag.enabled=true", "rag.vector-store-type=simple")
                .run(context -> assertThat(context.getBean(VectorStore.class)).isInstanceOf(SimpleVectorStore.class));
    }

    @Test
    void registersLazyChromaVectorStoreAndApi() {
        runner.withPropertyValues("rag.enabled=true", "rag.vector-store-type=chroma")
                .run(context -> {
                    assertThat(context.getBeanFactory().containsBeanDefinition("chromaKnowledgeVectorStore")).isTrue();
                    assertThat(context).hasSingleBean(ChromaApi.class);
                    assertThat(context.getBeanFactory().getBeanDefinition("chromaKnowledgeVectorStore").isLazyInit()).isTrue();
                });
    }

    @Test
    void disabledRagDoesNotRegisterKnowledgeVectorStore() {
        runner.withPropertyValues("rag.enabled=false", "rag.vector-store-type=chroma")
                .run(context -> assertThat(context).doesNotHaveBean(VectorStore.class).doesNotHaveBean(ChromaApi.class));
    }

    @Test
    void unknownStoreTypeFailsWithSupportedValues() {
        runner.withPropertyValues("rag.enabled=true", "rag.vector-store-type=abc")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .hasMessageContaining("Unsupported RAG vector store type: abc. Supported values: simple, chroma."));
    }
}
