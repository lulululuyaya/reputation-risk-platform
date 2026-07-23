package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import java.util.*;

@Service @Profile({"local","mock-local"})
public class KnowledgeVectorSearchService {
    private final ObjectProvider<VectorStore> stores; private final RagProperties properties;
    public KnowledgeVectorSearchService(ObjectProvider<VectorStore> stores,RagProperties properties){this.stores=stores;this.properties=properties;}
    public List<Map<String,Object>> search(String query,Map<String,Object> filters){VectorStore store=stores.getIfAvailable();if(!properties.isEnabled()||store==null||query==null||query.isBlank())return List.of();try{return store.similaritySearch(SearchRequest.builder().query(query).topK(Math.max(properties.getTopK()*3,12)).similarityThreshold(properties.getSimilarityThreshold()).build()).stream().filter(d->matches(d,filters)).map(this::hit).toList();}catch(Exception ignored){return List.of();}}
    public boolean available(){return properties.isEnabled()&&stores.getIfAvailable()!=null;}
    private Map<String,Object> hit(Document d){Map<String,Object> out=new LinkedHashMap<>();out.put("knowledgeType",d.getMetadata().get("knowledgeType"));out.put("knowledgePublicId",d.getMetadata().get("knowledgePublicId"));out.put("vectorScore",d.getScore()==null?0d:d.getScore());out.put("matchedChunk",d.getMetadata().get("chunkType"));out.put("documentId",d.getId());out.put("matchingReason","向量语义命中 "+d.getMetadata().get("chunkType"));return out;}
    private boolean matches(Document d,Map<String,Object> filters){Map<String,Object> m=d.getMetadata();return equal(filters,"issueCode",m.get("issueCode"))&&equal(filters,"businessCategory",m.get("businessCategoryCode"))&&equal(filters,"departmentCode",m.get("primaryDepartmentCode"))&&risk(filters,m);}
    private boolean equal(Map<String,Object> f,String key,Object value){Object filter=f.get(key);return filter==null||String.valueOf(filter).isBlank()||String.valueOf(filter).equals(String.valueOf(value));}
    private boolean risk(Map<String,Object> f,Map<String,Object> m){Object requested=f.get("riskLevels");if(!(requested instanceof Collection<?> values)||values.isEmpty())return true;Object raw=m.get("riskLevels");return raw instanceof Collection<?> actual&&actual.stream().anyMatch(values::contains);}
}
