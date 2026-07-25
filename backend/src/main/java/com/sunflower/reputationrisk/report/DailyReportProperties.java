package com.sunflower.reputationrisk.report;
import org.springframework.boot.context.properties.ConfigurationProperties;
import java.time.LocalDate;
@ConfigurationProperties("app.report.daily")
public class DailyReportProperties {
 private boolean enabled,modelEnabled=true; private String cron="0 30 7 * * *",zone="Asia/Shanghai"; private int keyEventLimit=10,recommendationLimit=5; private LocalDate earliestReportDate=LocalDate.of(2020,1,1); private final Pdf pdf=new Pdf();
 public boolean isEnabled(){return enabled;} public void setEnabled(boolean v){enabled=v;} public boolean isModelEnabled(){return modelEnabled;} public void setModelEnabled(boolean v){modelEnabled=v;} public String getCron(){return cron;} public void setCron(String v){cron=v;} public String getZone(){return zone;} public void setZone(String v){zone=v;} public int getKeyEventLimit(){return keyEventLimit;} public void setKeyEventLimit(int v){keyEventLimit=Math.max(1,Math.min(50,v));} public int getRecommendationLimit(){return recommendationLimit;} public void setRecommendationLimit(int v){recommendationLimit=Math.max(1,Math.min(20,v));} public LocalDate getEarliestReportDate(){return earliestReportDate;} public void setEarliestReportDate(LocalDate v){earliestReportDate=v;} public Pdf getPdf(){return pdf;}
 public static class Pdf { private boolean enabled=true; private String storageDirectory="./data/reports/daily",fontPath=""; public boolean isEnabled(){return enabled;} public void setEnabled(boolean v){enabled=v;} public String getStorageDirectory(){return storageDirectory;} public void setStorageDirectory(String v){storageDirectory=v;} public String getFontPath(){return fontPath;} public void setFontPath(String v){fontPath=v;} }
}
