package com.sunflower.reputationrisk.event.aggregation;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

@Service
@Profile({"local", "mock-local", "event-aggregation"})
class SpringAiEventSemanticEmbeddingService implements EventSemanticEmbeddingService {
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final ObjectProvider<EmbeddingModel> embeddings;
    private final DistributedIdGenerator ids;
    private final EventAggregationProperties properties;
    private volatile String degradationReason;

    SpringAiEventSemanticEmbeddingService(JdbcTemplate jdbc, ObjectMapper json, ObjectProvider<EmbeddingModel> embeddings,
                                          DistributedIdGenerator ids, EventAggregationProperties properties) {
        this.jdbc = jdbc; this.json = json; this.embeddings = embeddings; this.ids = ids; this.properties = properties;
    }

    @Override public OptionalDouble similarity(EventAggregationContent left, EventAggregationContent right) {
        if (!enabled()) { degradationReason = "EMBEDDING_DISABLED"; return OptionalDouble.empty(); }
        try {
            float[] a = embedding(left), b = embedding(right);
            return OptionalDouble.of(cosine(a, b));
        } catch (RuntimeException exception) {
            degradationReason = stable(exception);
            return OptionalDouble.empty();
        }
    }

    @Override public String modelName() {
        String configured = properties.getEmbeddingModel();
        if (configured != null && !configured.isBlank()) return configured;
        EmbeddingModel model = embeddings.getIfAvailable();
        return model == null ? null : model.getClass().getSimpleName();
    }

    @Override public String degradationReason() { return degradationReason; }
    @Override public boolean enabled() { return properties.isEmbeddingEnabled() && embeddings.getIfAvailable() != null; }

    private float[] embedding(EventAggregationContent content) {
        String text = EventTextFingerprint.textForEmbedding(content);
        String fingerprint = EventTextFingerprint.sha256(text);
        String model = modelName();
        Optional<float[]> cached = cached(content.contentId(), model, fingerprint);
        if (cached.isPresent()) return cached.get();
        float[] vector = embeddings.getObject().embed(text);
        persist(content, model, fingerprint, vector);
        return vector;
    }

    private Optional<float[]> cached(long contentId, String model, String fingerprint) {
        List<String> values = jdbc.queryForList("SELECT CAST(vector_json AS CHAR) FROM event_content_embedding "
                + "WHERE content_id=? AND embedding_model=? AND text_fingerprint=? LIMIT 1", String.class, contentId, model, fingerprint);
        if (values.isEmpty()) return Optional.empty();
        try {
            double[] doubles = json.readValue(values.getFirst(), double[].class);
            float[] floats = new float[doubles.length];
            for (int index = 0; index < doubles.length; index++) floats[index] = (float) doubles[index];
            return Optional.of(floats);
        } catch (Exception exception) {
            return Optional.empty();
        }
    }

    private void persist(EventAggregationContent content, String model, String fingerprint, float[] vector) {
        try {
            long id = ids.nextId();
            double[] doubles = new double[vector.length];
            for (int index = 0; index < vector.length; index++) doubles[index] = vector[index];
            jdbc.update("INSERT INTO event_content_embedding (id, public_id, content_id, embedding_model, embedding_version, "
                            + "text_fingerprint, vector_dimension, vector_json, is_simulated, data_version) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, CAST(? AS JSON), 1, ?) "
                            + "ON DUPLICATE KEY UPDATE vector_dimension=VALUES(vector_dimension), vector_json=VALUES(vector_json), updated_at=CURRENT_TIMESTAMP(3)",
                    id, PublicIdCodec.encode("EMB", null, id), content.contentId(), model, model, fingerprint, vector.length,
                    json.writeValueAsString(doubles), content.dataVersion());
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("cannot serialize event embedding vector", exception);
        }
    }

    private double cosine(float[] left, float[] right) {
        if (left.length == 0 || right.length == 0 || left.length != right.length) return 0d;
        double dot = 0d, a = 0d, b = 0d;
        for (int index = 0; index < left.length; index++) {
            dot += left[index] * right[index]; a += left[index] * left[index]; b += right[index] * right[index];
        }
        if (a == 0d || b == 0d) return 0d;
        return Math.max(0d, Math.min(1d, dot / (Math.sqrt(a) * Math.sqrt(b))));
    }

    private String stable(Exception exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName()
                : message.substring(0, Math.min(message.length(), 512));
    }
}
