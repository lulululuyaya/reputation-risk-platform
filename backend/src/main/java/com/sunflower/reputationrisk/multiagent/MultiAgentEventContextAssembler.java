package com.sunflower.reputationrisk.multiagent;

import com.sunflower.reputationrisk.demo.knowledge.rag.KnowledgeHybridSearchService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import java.util.*;

@Service @Profile({"local","mock-local"})
public class MultiAgentEventContextAssembler {
    private final MultiAgentRepository repo; private final KnowledgeHybridSearchService knowledge;
    public MultiAgentEventContextAssembler(MultiAgentRepository repo,KnowledgeHybridSearchService knowledge){this.repo=repo;this.knowledge=knowledge;}
    public Map<String,Object> assemble(String eventCode){
        Map<String,Object> event=required(repo.event(eventCode)); long id=((Number)event.get("id")).longValue();
        Map<String,Object> out=new LinkedHashMap<>(); out.put("event",withoutInternal(event)); out.put("primaryContents",repo.contents(id)); out.put("commentSummaries",repo.comments(id)); out.put("m2Analyses",summarize(repo.analyses(id))); out.put("m4Risk",repo.risk(id)); out.put("manualReview",repo.review(id)); out.put("confirmedRouting",repo.routing(id)); out.put("workOrders",repo.workOrders(id)); out.put("observation",repo.observation(id)); out.put("enabledIssueCodes",repo.enabledIssueCodes());
        Map<String,Object> query=new LinkedHashMap<>();query.put("eventCode",eventCode);query.put("eventTitle",event.get("event_title"));query.put("eventSummary",event.get("event_summary"));query.put("issueCode",event.get("issue_code"));query.put("businessCategory",event.get("business_topic_code"));List<Object> levels=new ArrayList<>();if(event.get("current_risk_level")!=null)levels.add(event.get("current_risk_level"));if(event.get("potential_risk_level")!=null)levels.add(event.get("potential_risk_level"));query.put("riskLevels",levels);out.put("knowledge",knowledge.search(query));out.put("eventIdInternal",id);return out;
    }
    private Map<String,Object> summarize(List<Map<String,Object>> rows){Map<String,Long> sentiments=new TreeMap<>(),categories=new TreeMap<>(),issues=new TreeMap<>(),risks=new TreeMap<>();List<String> types=new ArrayList<>();boolean fallback=false;for(Map<String,Object> r:rows){count(sentiments,r,"sentiment_code");count(categories,r,"business_category_code");count(issues,r,"issue_code");count(risks,r,"risk_level_code");if(r.get("risk_type_code")!=null)types.add(String.valueOf(r.get("risk_type_code")));fallback|="FALLBACK".equals(r.get("analysis_status"));}return Map.of("count",rows.size(),"sentiments",sentiments,"businessCategories",categories,"issueCodes",issues,"riskLevels",risks,"riskTypes",types.stream().distinct().toList(),"hasFallback",fallback);}
    private void count(Map<String,Long> map,Map<String,Object> row,String key){Object v=row.get(key);if(v!=null&&!String.valueOf(v).isBlank())map.merge(String.valueOf(v),1L,Long::sum);}
    private Map<String,Object> withoutInternal(Map<String,Object> in){Map<String,Object> out=new LinkedHashMap<>(in);out.remove("id");return out;}
    private Map<String,Object> required(Map<String,Object> value){if(value==null)throw new NoSuchElementException("事件不存在");return value;}
}
