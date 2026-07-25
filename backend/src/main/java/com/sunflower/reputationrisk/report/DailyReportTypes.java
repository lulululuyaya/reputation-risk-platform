package com.sunflower.reputationrisk.report;
import java.time.*; import java.util.*;
final class DailyReportTypes { private DailyReportTypes(){} }
record DailyReportSnapshot(LocalDate reportDate,LocalDateTime periodStart,LocalDateTime periodEnd,LocalDateTime dataAsOf,long newContentCount,long newEventCount,long activeEventCount,Map<String,Long> riskLevelCounts,Map<String,Long> eventStatusCounts,Map<String,Long> platformCounts,Map<String,Long> businessCategoryCounts,Map<String,Long> issueCounts,ReviewRouting reviewRouting,WorkOrders workOrders,Observation observation,List<KeyEvent> keyEvents){
 record ReviewRouting(long pendingReviewCount,long reviewedCount,long adjustedRiskCount,long pendingRoutingCount,long confirmedRoutingCount,Map<String,Long> primaryDepartmentCounts){}
 record WorkOrders(long newCount,long pendingAcceptanceCount,long processingCount,long completedCount,long cancelledCount,Map<String,Long> primaryDepartmentCounts){}
 record Observation(long enteredCount,long closedCount,long reopenedCount,long currentlyObservingKeyEventCount){}
 record KeyEvent(String eventCode,String title,String currentRiskLevel,String potentialRiskLevel,String riskSource,boolean humanReviewed,String status,long contentCount,String businessCategory,String issueCode,String primaryDepartment,String workOrderStatusSummary,LocalDateTime dataAsOf){}
}
record DailyReportNarrative(String executiveSummary,String riskOverview,List<String> keyFindings,String handlingOverview,List<String> attentionItems,List<String> nextDayWatchList,List<String> warnings){}
record DailyReportRow(long id,String reportCode,LocalDate reportDate,LocalDateTime periodStart,LocalDateTime periodEnd,String title,String status,String generationMode,String metricsJson,String contentJson,String narrativeText,String modelName,String promptVersion,LocalDateTime generatedAt,String errorCode,String pdfStatus,String pdfFileName,String pdfStoragePath,Long pdfSizeBytes,String pdfSha256,LocalDateTime pdfGeneratedAt,String pdfErrorCode){}
