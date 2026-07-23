import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { fastTrackApi, type KnowledgeRecord } from '../api/fast-track';
import { codeLabel, departmentLabel, issueDisplayLabel } from '../ui/labels';

export function CasesPage() {
  const [items, setItems] = useState<KnowledgeRecord[]>([]);
  useEffect(() => { void fastTrackApi.cases().then(setItems); }, []);
  return <main><div className="page-heading"><div><p className="eyebrow">已发布知识</p><h1>历史案例库</h1></div></div><section className="panel table-panel"><table><thead><tr><th>案例</th><th>业务 / 事件分类</th><th>风险</th><th>部门</th><th>发布时间</th></tr></thead><tbody>{items.map((item) => <tr key={item.caseId}><td><Link to={`/cases/${item.caseId}`}>{item.caseId}</Link><small>{item.title}</small></td><td>{item.businessCategory}<small>{issueDisplayLabel(item.issueCode)}</small></td><td>{codeLabel(item.currentRiskLevel ?? '')}</td><td>{item.primaryDepartment ? departmentLabel(item.primaryDepartment) : '暂无数据'}</td><td>{String(item.publishedAt ?? '')}</td></tr>)}</tbody></table></section></main>;
}
