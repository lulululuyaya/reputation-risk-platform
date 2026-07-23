import { useEffect, useState } from 'react';
import { getData, postData } from '../api/client';
import { useIdentity } from '../auth/IdentityProvider';

const typeByPage:Record<string,string>={business:'BUSINESS_CATEGORY',routing:'ROUTING',rules:'RISK_RULE'};
export function AdminConfigurationPage({ page }:{page:'business'|'routing'|'rules'|'audit'}){
 const {user}=useIdentity();const type=typeByPage[page];const [rows,setRows]=useState<unknown[]>([]);const [error,setError]=useState<string>();const [reason,setReason]=useState('');const admin=user?.roles.some(x=>x.roleCode==='SYSTEM_ADMIN');const manager=user?.roles.some(x=>x.roleCode==='MANAGER');
 const load=async()=>{try{const v=page==='audit'?await getData<unknown[]>('/admin/configuration/audit-logs'):await getData<unknown[]>(`/admin/configuration/${type}`);setRows(v);setError(undefined)}catch(e){setError(e instanceof Error?e.message:'加载失败')}};useEffect(()=>{void load()},[page,type]);
 const draft=async()=>{try{await postData(`/admin/configuration/${type}/drafts`,{reason,payload:type==='BUSINESS_CATEGORY'?{issueCode:'待补充'}:{changeSummary:'待补充'}});setReason('');await load()}catch(e){setError(e instanceof Error?e.message:'创建草稿失败')}};
 const title={business:'业务分类',routing:'部门路由',rules:'规则配置',audit:'审计日志'}[page];return <main><div className="page-heading"><div><p className="eyebrow">系统管理</p><h1>{title}</h1><p className="muted">读取后端正式配置；已发布记录不可直接覆盖。</p></div><button className="secondary-button" onClick={()=>void load()}>刷新</button></div>{error&&<p className="form-message">{error}</p>}{admin&&page!=='audit'&&<section className="panel"><h2>新建配置草稿</h2><textarea value={reason} onChange={e=>setReason(e.target.value)} placeholder="填写修改原因"/><button className="primary-action" disabled={!reason.trim()} onClick={()=>void draft()}>创建草稿</button></section>}{manager&&page!=='audit'&&<p className="muted">管理人员可在草稿通过复核后发布版本。</p>}<section className="panel table-panel"><h2>当前记录</h2>{rows.length?<pre className="admin-config-json">{JSON.stringify(rows,null,2)}</pre>:<p className="muted">暂无记录。</p>}</section></main>;
}
