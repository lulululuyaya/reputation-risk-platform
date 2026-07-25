package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository @Profile({"local","mock-local"})
public class KnowledgeVectorIndexRepository {
    private final JdbcTemplate jdbc; public KnowledgeVectorIndexRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public boolean indexed(String documentId,String store,String fingerprint){Long n=jdbc.queryForObject("SELECT COUNT(*) FROM knowledge_vector_index WHERE document_id=? AND vector_store_type=? AND content_fingerprint=? AND index_status='INDEXED'",Long.class,documentId,store,fingerprint);return n!=null&&n>0;}
    public void indexed(long id,String publicId,KnowledgeVectorDocument doc,String model,String store){jdbc.update("INSERT INTO knowledge_vector_index (id,public_id,knowledge_type,knowledge_public_id,version_public_id,document_id,chunk_type,chunk_order,content_fingerprint,embedding_model,vector_store_type,index_status,indexed_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,'INDEXED',CURRENT_TIMESTAMP(3)) ON DUPLICATE KEY UPDATE knowledge_type=VALUES(knowledge_type),knowledge_public_id=VALUES(knowledge_public_id),version_public_id=VALUES(version_public_id),chunk_type=VALUES(chunk_type),chunk_order=VALUES(chunk_order),content_fingerprint=VALUES(content_fingerprint),embedding_model=VALUES(embedding_model),index_status='INDEXED',indexed_at=CURRENT_TIMESTAMP(3),failure_reason=NULL",id,publicId,doc.knowledgeType(),doc.knowledgePublicId(),doc.versionPublicId(),doc.documentId(),doc.chunkType(),doc.chunkOrder(),doc.fingerprint(),model,store);}
    public void failed(long id,String publicId,KnowledgeVectorDocument doc,String model,String store,String reason){jdbc.update("INSERT INTO knowledge_vector_index (id,public_id,knowledge_type,knowledge_public_id,version_public_id,document_id,chunk_type,chunk_order,content_fingerprint,embedding_model,vector_store_type,index_status,failure_reason) VALUES (?,?,?,?,?,?,?,?,?,?,?,'FAILED',?) ON DUPLICATE KEY UPDATE index_status='FAILED',failure_reason=VALUES(failure_reason)",id,publicId,doc.knowledgeType(),doc.knowledgePublicId(),doc.versionPublicId(),doc.documentId(),doc.chunkType(),doc.chunkOrder(),doc.fingerprint(),model,store,reason);}
    public List<Map<String,Object>> status(String store){return jdbc.query("SELECT knowledge_type,index_status,COUNT(*) amount,COUNT(DISTINCT knowledge_public_id) knowledge_amount,MAX(indexed_at) last_indexed_at FROM knowledge_vector_index WHERE vector_store_type=? GROUP BY knowledge_type,index_status",(rs,row)->{Map<String,Object> result=new LinkedHashMap<>();result.put("knowledge_type",rs.getString(1));result.put("index_status",rs.getString(2));result.put("amount",rs.getLong(3));result.put("knowledge_amount",rs.getLong(4));result.put("last_indexed_at",rs.getTimestamp(5));return result;},store);}
}
