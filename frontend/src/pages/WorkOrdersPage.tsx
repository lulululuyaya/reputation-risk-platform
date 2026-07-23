import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { fastTrackApi, type FastWorkOrder } from '../api/fast-track';
import { LoadError, Loading } from '../components/AsyncState';
import { RiskTag } from '../components/StatusTag';
import { departmentLabel, departmentOptions, riskLabel, workOrderStatusLabel } from '../ui/labels';
import { useIdentity } from '../auth/IdentityProvider';

export function WorkOrdersPage() {
  const { user } = useIdentity();
  const [items, setItems] = useState<FastWorkOrder[]>(); const [error, setError] = useState<string>(); const [status, setStatus] = useState(''); const [priority, setPriority] = useState(''); const [department, setDepartment] = useState(''); const [keyword, setKeyword] = useState('');
  const scoped = user?.dataScope.scopeCode !== 'GLOBAL';
  const scopedDepartment = scoped ? user?.dataScope.departmentCodes[0] : undefined;
  const load = useCallback(async () => { try { const page = await fastTrackApi.workOrders({ status, priority, primaryDepartmentCode: scopedDepartment ?? department, keyword, page: 1, size: 100 }); setItems(page.items); setError(undefined); } catch (reason) { setError(reason instanceof Error ? reason.message : '加载失败'); } }, [status, priority, department, keyword, scopedDepartment]);
  useEffect(() => { void load(); }, [load]);
  if (error && !items) return <main><LoadError message={error} onRetry={() => void load()} /></main>; if (!items) return <main><Loading /></main>;
  const count = (code: string) => items.filter(item => item.status === code).length;
  return <main><div className="page-heading"><div><p className="eyebrow">真实接口工单</p><h1>工单处理队列</h1><p className="muted">工单直接读取本地数据库；{scopedDepartment ? `当前仅显示 ${departmentLabel(scopedDepartment)} 范围。` : '当前账号可查看全量工单。'}</p></div><button className="secondary-button" onClick={() => void load()}>更新工单列表</button></div>
    <section className="metric-grid"><Metric label="待接单" value={count('CREATED')} /><Metric label="处理中" value={count('PROCESSING')} /><Metric label="已完成" value={count('COMPLETED')} /><Metric label="今日新增" value={items.filter(item => item.createdAt.slice(0, 10) === new Date().toISOString().slice(0, 10)).length} /></section>
    <section className="panel filters"><label>状态<select value={status} onChange={e => setStatus(e.target.value)}><option value="">全部</option>{['CREATED','ACCEPTED','PROCESSING','COMPLETED','REJECTED','CANCELLED'].map(value => <option key={value} value={value}>{workOrderStatusLabel(value === 'CREATED' ? 'ASSIGNED' : value === 'PROCESSING' ? 'IN_PROGRESS' : value as 'ACCEPTED' | 'COMPLETED' | 'REJECTED' | 'CANCELLED')}</option>)}</select></label><label>优先级<select value={priority} onChange={e => setPriority(e.target.value)}><option value="">全部</option>{['LOW','MEDIUM','HIGH','CRITICAL'].map(value => <option key={value} value={value}>{riskLabel(value as 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL')}</option>)}</select></label>{scopedDepartment ? <label>主责部门<input value={departmentLabel(scopedDepartment)} disabled /></label> : <label>主责部门<select value={department} onChange={e => setDepartment(e.target.value)}><option value="">全部</option>{departmentOptions.map(option => <option key={option.code} value={option.code}>{option.name}</option>)}</select></label>}<label>关键词<input value={keyword} onChange={e => setKeyword(e.target.value)} /></label></section>
    <section className="panel table-panel"><table><thead><tr><th>工单</th><th>事件</th><th>主责部门</th><th>优先级</th><th>状态 / 进度</th><th>负责人</th><th>创建时间</th></tr></thead><tbody>{items.map(item => <tr key={item.workOrderId}><td><Link to={`/work-orders/${item.workOrderId}`}>{item.workOrderId}</Link><small>{item.title}</small></td><td><Link to={`/events/${item.eventCode}`}>{item.eventTitle}</Link><small>{item.eventCode}</small></td><td>{item.primaryDepartmentName ?? departmentLabel(item.primaryDepartmentCode)}</td><td><RiskTag level={item.priority} /></td><td><span className="tag status-tag">{workOrderStatusLabel(item.status === 'CREATED' ? 'ASSIGNED' : item.status === 'PROCESSING' ? 'IN_PROGRESS' : item.status as 'ACCEPTED' | 'COMPLETED' | 'REJECTED')}</span><small>{item.latestHandlingResult ?? progress(item.status)}</small></td><td>{item.assignee ?? '待接单'}</td><td>{time(item.createdAt)}</td></tr>)}</tbody></table></section>
  </main>;
}
function Metric({ label, value }: { label: string; value: number }) { return <article className="metric metric-work"><span>{label}</span><strong>{value}</strong><small>当前筛选范围</small></article>; }
const time = (value: string) => new Date(value).toLocaleString('zh-CN');
const progress = (status: string) => ({ CREATED: '等待接单', ACCEPTED: '已接单', PROCESSING: '正在处理', COMPLETED: '已完成', REJECTED: '已驳回' }[status] ?? '暂无进度');
