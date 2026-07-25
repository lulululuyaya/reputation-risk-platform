package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.springframework.ai.document.Document;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;

public record KnowledgeVectorDocument(String knowledgeType, String knowledgePublicId, String versionPublicId,
                                      String documentId, String chunkType, int chunkOrder, String fingerprint,
                                      Document document) {
    static KnowledgeVectorDocument of(String type, String publicId, String version, String chunk, int order,
                                     String text, Map<String, Object> metadata) {
        String id = publicId + ":" + version + ":" + chunk + ":" + order;
        String fingerprint=sha256(text);
        Map<String,Object> storedMetadata=new LinkedHashMap<>(metadata);
        storedMetadata.put("fingerprint",fingerprint);
        return new KnowledgeVectorDocument(type, publicId, version, id, chunk, order, fingerprint,
                Document.builder().id(id).text(text).metadata(storedMetadata).build());
    }
    private static String sha256(String text) {
        try { byte[] bytes=MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)); StringBuilder value=new StringBuilder(); for(byte b:bytes)value.append(String.format("%02x",b)); return value.toString(); }
        catch (Exception e) { throw new IllegalStateException("无法生成知识文档指纹", e); }
    }
}
