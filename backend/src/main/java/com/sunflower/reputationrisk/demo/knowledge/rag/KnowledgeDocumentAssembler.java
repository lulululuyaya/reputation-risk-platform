package com.sunflower.reputationrisk.demo.knowledge.rag;

import com.sunflower.reputationrisk.demo.knowledge.KnowledgeGovernanceService;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.*;

/** Converts only currently published knowledge views to Spring AI Documents. */
@Service
@Profile({"local", "mock-local"})
public class KnowledgeDocumentAssembler {
    private final KnowledgeGovernanceService knowledge;
    public KnowledgeDocumentAssembler(KnowledgeGovernanceService knowledge) { this.knowledge = knowledge; }
    public List<KnowledgeVectorDocument> allPublished() {
        List<KnowledgeVectorDocument> result = new ArrayList<>();
        knowledge.cases().forEach(caseSummary -> result.addAll(caseDocuments(knowledge.caseDetail(text(caseSummary, "caseId")))));
        knowledge.sops().forEach(sopSummary -> result.addAll(sopDocuments(knowledge.sopDetail(text(sopSummary, "sopId")))));
        return result;
    }
    private List<KnowledgeVectorDocument> caseDocuments(Map<String,Object> value) {
        String id=text(value,"caseId"), version=text(value,"version"), title=text(value,"title"); Map<String,Object> c=map(value.get("content"));
        List<KnowledgeVectorDocument> out=new ArrayList<>();
        add(out,"CASE",id,version,"CASE_SUMMARY",1,"案例总览："+title+"。业务分类："+text(value,"businessCategory")+"。争议编码："+text(value,"issueCode"), metadata(value,"CASE_SUMMARY",1));
        add(out,"CASE",id,version,"CASE_BACKGROUND",2,join("事件背景与核心争议",c,"eventBackground","coreIssue","propagationProcess"),metadata(value,"CASE_BACKGROUND",2));
        add(out,"CASE",id,version,"CASE_RISK",3,join("风险演化",c,"riskEvolution","handlingObjective"),metadata(value,"CASE_RISK",3));
        add(out,"CASE",id,version,"CASE_HANDLING",4,join("处置措施与时间线",c,"handlingActions","handlingTimeline"),metadata(value,"CASE_HANDLING",4));
        add(out,"CASE",id,version,"CASE_RESULT",5,join("最终结果与效果",c,"finalResult","handlingEffect"),metadata(value,"CASE_RESULT",5));
        add(out,"CASE",id,version,"CASE_EXPERIENCE",6,join("有效经验及不足",c,"effectiveExperience","problemsAndLessons"),metadata(value,"CASE_EXPERIENCE",6));
        return out;
    }
    private List<KnowledgeVectorDocument> sopDocuments(Map<String,Object> value) {
        String id=text(value,"sopId"), version=text(value,"version"), name=text(value,"sopName"); List<KnowledgeVectorDocument> out=new ArrayList<>();
        add(out,"SOP",id,version,"SOP_SUMMARY",1,"SOP总览："+name+"。业务分类："+text(value,"businessCategory")+"。争议编码："+text(value,"issueCode"),metadata(value,"SOP_SUMMARY",1));
        add(out,"SOP",id,version,"SOP_CONDITION",2,"适用条件："+text(value,"triggerConditions")+"。排除条件："+text(value,"exclusionConditions"),metadata(value,"SOP_CONDITION",2));
        int order=1; for(Object raw:list(value.get("steps"))){Map<String,Object> step=map(raw);add(out,"SOP",id,version,"SOP_STEP",order,"SOP步骤"+order+"："+text(step,"step_name")+"。执行说明："+text(step,"operation_instruction"),metadata(value,"SOP_STEP",order));order++;}
        return out;
    }
    private void add(List<KnowledgeVectorDocument> out,String type,String id,String version,String chunk,int order,String content,Map<String,Object> metadata){if(content==null||content.replace("null","").isBlank())return;out.add(KnowledgeVectorDocument.of(type,id,version,chunk,order,content,metadata));}
    private Map<String,Object> metadata(Map<String,Object> value,String chunk,int order){Map<String,Object> m=new LinkedHashMap<>();Object category=value.get("businessCategory"),department=value.get("primaryDepartment");m.put("knowledgeType",value.containsKey("caseId")?"CASE":"SOP");m.put("knowledgePublicId",value.getOrDefault("caseId",value.get("sopId")));m.put("versionPublicId",value.get("version"));m.put("title",value.getOrDefault("title",value.get("sopName")));m.put("businessCategory",category);m.put("businessCategoryCode",category);m.put("issueCode",value.get("issueCode"));m.put("riskLevels",joined(value.containsKey("riskLevels")?value.get("riskLevels"):nonNull(value.get("currentRiskLevel"),value.get("potentialRiskLevel"))));m.put("riskTypes",joined(value.getOrDefault("riskTypes",List.of())));m.put("primaryDepartment",department);m.put("primaryDepartmentCode",department);m.put("status",value.get("status"));m.put("effectiveFrom",scalar(value.get("effectiveFrom")));m.put("effectiveTo",scalar(value.get("effectiveTo")));m.put("demoKnowledge",true);m.put("chunkType",chunk);m.put("chunkOrder",order);m.values().removeIf(Objects::isNull);return m;}
    private String joined(Object value){if(value instanceof Collection<?> values)return values.stream().map(String::valueOf).sorted().collect(java.util.stream.Collectors.joining("|"));return value==null?"":String.valueOf(value);}
    private Object scalar(Object value){return value instanceof String||value instanceof Number||value instanceof Boolean?value:value==null?null:String.valueOf(value);}
    private List<Object> nonNull(Object... values){return Arrays.stream(values).filter(Objects::nonNull).toList();}
    private String join(String heading,Map<String,Object> c,String... keys){StringBuilder v=new StringBuilder(heading).append("：");for(String k:keys){Object x=c.get(k);if(x!=null)v.append(x).append(' ');}return v.toString();}
    @SuppressWarnings("unchecked") private Map<String,Object> map(Object raw){return raw instanceof Map<?,?> m?(Map<String,Object>)m:Map.of();}
    @SuppressWarnings("unchecked") private List<Object> list(Object raw){return raw instanceof List<?> l?(List<Object>)l:List.of();}
    private String text(Map<String,Object> value,String key){Object raw=value.get(key);return raw==null?"":String.valueOf(raw);}
}
