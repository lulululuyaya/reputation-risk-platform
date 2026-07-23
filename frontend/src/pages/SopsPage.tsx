import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { fastTrackApi, type KnowledgeRecord } from '../api/fast-track';
import { departmentLabel, issueDisplayLabel } from '../ui/labels';

export function SopsPage() {
  const [items, setItems] = useState<KnowledgeRecord[]>([]);
  useEffect(() => { void fastTrackApi.sops().then(setItems); }, []);
  return <main><div className="page-heading"><div><p className="eyebrow">当前有效标准</p><h1>标准操作流程</h1></div></div><section className="panel table-panel"><table><thead><tr><th>标准操作流程</th><th>适用业务 / 事件分类</th><th>主责部门</th><th>版本</th><th>生效时间</th></tr></thead><tbody>{items.map((item) => <tr key={item.sopId}><td><Link to={`/sops/${item.sopId}`}>{item.sopId}</Link><small>{item.sopName}</small></td><td>{item.businessCategory}<small>{issueDisplayLabel(item.issueCode)}</small></td><td>{item.primaryDepartment ? departmentLabel(item.primaryDepartment) : '暂无数据'}</td><td>{item.versionLabel}</td><td>{String(item.effectiveFrom ?? '')}</td></tr>)}</tbody></table></section></main>;
}
