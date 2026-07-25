package com.sunflower.reputationrisk.report;
class DailyReportException extends RuntimeException {final String code;final int status;DailyReportException(String c,String m,int s){super(m);code=c;status=s;}}
