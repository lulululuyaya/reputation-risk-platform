package com.sunflower.reputationrisk.handling.recommendation;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.sql.Timestamp;import java.time.LocalDateTime;import java.util.*;

@Repository @Profile({"local","mock-local"})
public class HandlingAgentToolTraceRepository {
    private final JdbcTemplate jdbc; public HandlingAgentToolTraceRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public void insert(long id,String publicId,long eventId,String recommendationId,String runId,String tool,int round,int sequence,String arguments,String summary,String status,String errorCode,String errorMessage,LocalDateTime started,LocalDateTime finished,long duration){jdbc.update("INSERT INTO event_agent_tool_call (id,public_id,event_id,recommendation_public_id,agent_run_public_id,tool_name,tool_round,call_sequence,arguments_summary,result_summary,status,error_code,error_message,started_at,finished_at,duration_ms) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",id,publicId,eventId,recommendationId,runId,tool,round,sequence,arguments,summary,status,errorCode,errorMessage,Timestamp.valueOf(started),Timestamp.valueOf(finished),duration);}
    public List<Map<String,Object>> list(long eventId,String recommendationId){return jdbc.query("SELECT public_id,agent_run_public_id,tool_name,tool_round,call_sequence,arguments_summary,result_summary,status,error_code,error_message,started_at,finished_at,duration_ms FROM event_agent_tool_call WHERE event_id=? AND recommendation_public_id=? ORDER BY call_sequence",(rs,row)->{Map<String,Object> out=new LinkedHashMap<>();for(int i=1;i<=rs.getMetaData().getColumnCount();i++)out.put(rs.getMetaData().getColumnLabel(i),rs.getObject(i));return out;},eventId,recommendationId);}
}
