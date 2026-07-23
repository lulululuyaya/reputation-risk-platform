package com.sunflower.reputationrisk.demo.knowledge.rag;

import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.io.File;
import java.time.Instant;
import java.util.*;

@Service @Profile({"local","mock-local"})
public class KnowledgeVectorIndexService {
    private final KnowledgeDocumentAssembler assembler; private final KnowledgeVectorIndexRepository audit; private final ObjectProvider<VectorStore> stores; private final ObjectProvider<EmbeddingModel> embeddings; private final DistributedIdGenerator ids; private final RagProperties properties;
    public KnowledgeVectorIndexService(KnowledgeDocumentAssembler assembler,KnowledgeVectorIndexRepository audit,ObjectProvider<VectorStore> stores,ObjectProvider<EmbeddingModel> embeddings,DistributedIdGenerator ids,RagProperties properties){this.assembler=assembler;this.audit=audit;this.stores=stores;this.embeddings=embeddings;this.ids=ids;this.properties=properties;}
    public Map<String,Object> rebuild(){VectorStore store=stores.getIfAvailable();EmbeddingModel embedding=embeddings.getIfAvailable();if(!properties.isEnabled()||store==null||embedding==null)return Map.of("available",false,"created",0,"skipped",0,"failed",0,"reason","EmbeddingModel 或 VectorStore 未启用；未写入索引。");int created=0,skipped=0,failed=0;String model=embedding.getClass().getSimpleName();for(KnowledgeVectorDocument doc:assembler.allPublished()){if(audit.indexed(doc.documentId(),properties.getVectorStoreType(),doc.fingerprint())){skipped++;continue;}try{store.add(List.of(doc.document()));long id=ids.nextId();audit.indexed(id,PublicIdCodec.encode("KVI",null,id),doc,model,properties.getVectorStoreType());created++;}catch(Exception e){long id=ids.nextId();audit.failed(id,PublicIdCodec.encode("KVI",null,id),doc,model,properties.getVectorStoreType(),stable(e));failed++;}}save(store);return Map.of("available",true,"created",created,"skipped",skipped,"failed",failed,"indexedAt",Instant.now().toString(),"vectorStoreType",properties.getVectorStoreType(),"embeddingModel",model);}
    public Map<String,Object> status(){VectorStore store=stores.getIfAvailable();EmbeddingModel embedding=embeddings.getIfAvailable();long cases=0,sops=0,indexed=0,failed=0,stale=0;Object last=null;for(Map<String,Object> row:audit.status()){long count=((Number)row.get("amount")).longValue();long knowledgeCount=((Number)row.get("knowledge_amount")).longValue();String type=String.valueOf(row.get("knowledge_type")),status=String.valueOf(row.get("index_status"));if("INDEXED".equals(status)){indexed+=count;if("CASE".equals(type))cases+=knowledgeCount;if("SOP".equals(type))sops+=knowledgeCount;}if("FAILED".equals(status))failed+=count;if("STALE".equals(status))stale+=count;if(row.get("last_indexed_at")!=null)last=row.get("last_indexed_at");}Map<String,Object> out=new LinkedHashMap<>();out.put("vectorStoreType",properties.getVectorStoreType());out.put("embeddingModel",embedding==null?null:embedding.getClass().getSimpleName());out.put("indexedCaseCount",cases);out.put("indexedSopCount",sops);out.put("indexedDocumentCount",indexed);out.put("failedDocumentCount",failed);out.put("staleDocumentCount",stale);out.put("lastRebuildAt",last);out.put("indexReady",properties.isEnabled()&&store!=null&&embedding!=null&&indexed>0);out.put("demoMode","DEMO_SIMPLE_VECTOR_STORE");out.put("productionReady",false);return out;}
    private void save(VectorStore store){if(store instanceof SimpleVectorStore simple){File file=RagVectorStoreConfiguration.vectorFile(properties);File parent=file.getParentFile();if(parent!=null&&!parent.exists())parent.mkdirs();simple.save(file);}}
    private String stable(Exception e){String message=e.getMessage();return message==null?e.getClass().getSimpleName():message.substring(0,Math.min(message.length(),1000));}
}
