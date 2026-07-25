package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.*;

@Service @Profile({"local","mock-local"})
public class KnowledgeVectorSearchService {
    private static final Logger log=LoggerFactory.getLogger(KnowledgeVectorSearchService.class);
    private final ObjectProvider<VectorStore> stores; private final RagProperties properties;
    public KnowledgeVectorSearchService(ObjectProvider<VectorStore> stores,RagProperties properties){this.stores=stores;this.properties=properties;}
    public VectorSearchResult search(String query,Map<String,Object> filters){VectorStore store=safeStore();if(!properties.isEnabled()||store==null||query==null||query.isBlank())return new VectorSearchResult(List.of(),0,0,store==null&&properties.isEnabled());try{List<Document> candidates=store.similaritySearch(SearchRequest.builder().query(query).topK(properties.candidateTopK()).similarityThreshold(properties.getSimilarityThreshold()).build());List<Map<String,Object>> filtered=candidates.stream().filter(d->matches(d,filters)).map(this::hit).toList();log.debug("RAG vector search candidateChunkCount={}, filteredChunkCount={}",candidates.size(),filtered.size());return new VectorSearchResult(filtered,candidates.size(),filtered.size(),false);}catch(Exception exception){log.warn("RAG vector search unavailable; falling back to MySQL: {}",exception.getClass().getSimpleName());return new VectorSearchResult(List.of(),0,0,true);}}
    public boolean available(){return properties.isEnabled()&&safeStore()!=null;}
    private VectorStore safeStore(){try{return stores.getIfAvailable();}catch(Exception exception){log.warn("RAG vector store initialization unavailable; falling back to MySQL: {}",exception.getClass().getSimpleName());return null;}}
    public record VectorSearchResult(List<Map<String,Object>> hits,int candidateChunkCount,int filteredChunkCount,boolean failed){}
    private Map<String,Object> hit(Document d){Map<String,Object> out=new LinkedHashMap<>();out.put("knowledgeType",d.getMetadata().get("knowledgeType"));out.put("knowledgePublicId",d.getMetadata().get("knowledgePublicId"));out.put("vectorScore",d.getScore()==null?0d:d.getScore());out.put("matchedChunk",d.getMetadata().get("chunkType"));out.put("documentId",d.getId());out.put("matchingReason","向量语义命中 "+d.getMetadata().get("chunkType"));return out;}
    private boolean matches(Document d,Map<String,Object> filters){Map<String,Object> m=d.getMetadata();return equal(filters,"issueCode",m.get("issueCode"))&&equal(filters,"businessCategory",m.get("businessCategoryCode"))&&equal(filters,"departmentCode",m.get("primaryDepartmentCode"))&&risk(filters,m);}
    private boolean equal(Map<String,Object> f,String key,Object value){Object filter=f.get(key);return filter==null||String.valueOf(filter).isBlank()||String.valueOf(filter).equals(String.valueOf(value));}
    private boolean risk(Map<String,Object> f,Map<String,Object> m){Object requested=f.get("riskLevels");if(!(requested instanceof Collection<?> values)||values.isEmpty())return true;Object raw=m.get("riskLevels");if(raw instanceof Collection<?> actual)return actual.stream().anyMatch(values::contains);Set<String> actual=Set.of(String.valueOf(raw).split("\\|"));return values.stream().map(String::valueOf).anyMatch(actual::contains);}
}
