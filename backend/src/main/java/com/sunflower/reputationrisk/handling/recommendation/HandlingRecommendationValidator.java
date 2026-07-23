package com.sunflower.reputationrisk.handling.recommendation;

import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import java.util.*;

@Component @Profile({"local","mock-local"}) @ConditionalOnBean(HandlingRecommendationRepository.class)
public class HandlingRecommendationValidator {
    private final HandlingRecommendationRepository repo; public HandlingRecommendationValidator(HandlingRecommendationRepository repo){this.repo=repo;}
    @SuppressWarnings("unchecked") public List<String> validate(Map<String,Object> result,Map<String,Object> context){List<String> errors=new ArrayList<>();List<?> actions=result.get("recommendedActions") instanceof List<?> value?value:List.of();if(actions.size()<3)errors.add("至少需要三条建议动作");Set<Integer> orders=new HashSet<>();Set<String> allowed=new HashSet<>((Collection<String>)context.getOrDefault("allowlistedDepartments",List.of()));for(Object raw:actions){if(!(raw instanceof Map<?,?> map)){errors.add("动作格式无效");continue;}Object order=map.get("order");if(!(order instanceof Number)||!orders.add(((Number)order).intValue()))errors.add("动作顺序重复或无效");String dep=String.valueOf(map.get("executorDepartmentCode"));if(!allowed.contains(dep)||!repo.departmentEnabled(dep))errors.add("动作部门不在已确认路由白名单："+dep);Object deadline=map.get("deadlineMinutes");if(!(deadline instanceof Number n)||n.intValue()<1||n.intValue()>10080)errors.add("动作时限不合理");String content=String.valueOf(map);if(content.matches("(?s).*?(资金操作|账户操作|删帖|自动联系客户|自动发布).*"))errors.add("动作包含禁止的自动执行指令");}Map<String,Object> risk=(Map<String,Object>)context.getOrDefault("risk",Map.of());String current=String.valueOf(risk.get("currentRiskLevel")),potential=String.valueOf(risk.get("potentialRiskLevel"));if((Set.of("HIGH","CRITICAL").contains(current)||Set.of("HIGH","CRITICAL").contains(potential))&&!Boolean.TRUE.equals(result.get("manualReviewRequired")))errors.add("高风险必须人工确认");return errors;}
}
