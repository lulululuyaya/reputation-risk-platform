import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { fastTrackApi, type HandlingPlanDraft } from '../api/fast-track';
import { LoadError, Loading } from '../components/AsyncState';
import { useAssistantEventContext } from '../components/AssistantLauncher';
import { codeLabel, departmentLabel } from '../ui/labels';
import { normalizeBusinessDisplayText, normalizeBusinessTitle } from '../utils/businessTextDisplay';

export function HandlingPlanDraftDetailPage() {
  const { planDraftId = '' } = useParams();
  const [draft, setDraft] = useState<HandlingPlanDraft>();
  const [error, setError] = useState<string>();
  const [message, setMessage] = useState('');
  const loadedDraft = draft?.planDraftId === planDraftId ? draft : undefined;
  useAssistantEventContext(loadedDraft?.eventCode, !loadedDraft && !error);

  const load = useCallback(async () => {
    try {
      setDraft(await fastTrackApi.handlingPlanDraft(planDraftId));
      setError(undefined);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '加载失败');
    }
  }, [planDraftId]);

  useEffect(() => {
    void load();
  }, [load]);

  const copySteps = () => {
    if (!loadedDraft) return;
    const text = draftStepsText(loadedDraft);
    void navigator.clipboard?.writeText(text)
      .then(() => setMessage('已复制草稿步骤，可粘贴到工单处理措施或人工复核意见中。'))
      .catch(() => setMessage('当前浏览器不允许写入剪贴板，请手动选中步骤文本复制。'));
  };

  if (error && !loadedDraft) return <main><LoadError message={error} onRetry={() => void load()} /></main>;
  if (!loadedDraft) return <main><Loading /></main>;

  return <main>
    <Link className="back-link" to={`/events/${loadedDraft.eventCode}`}>← 返回关联事件</Link>
    <div className="page-heading">
      <div>
        <p className="eyebrow">{loadedDraft.planDraftId}</p>
        <h1>工单处理草稿</h1>
        <p className="muted">关联 <Link to={`/events/${loadedDraft.eventCode}`}>{loadedDraft.eventCode}</Link> · 来源建议 {loadedDraft.sourceRecommendationId}</p>
      </div>
      <button className="secondary-button" onClick={() => void load()}>更新草稿详情</button>
    </div>

    {message && <p className="form-message">{message}</p>}

    <section className="panel draft-summary-panel">
      <div>
        <h2>{normalizeBusinessTitle(loadedDraft.title)}</h2>
        <p className="muted">这是人工可采纳的处理草稿，不会自动创建正式工单、联系客户或对外发布。</p>
      </div>
      <div className="detail-meta">
        <span>状态：<span className="tag status-tag">{codeLabel(loadedDraft.status)}</span></span>
        <span>主责部门：{departmentLabel(loadedDraft.primaryDepartmentCode ?? '')}</span>
        <span>协同部门：{loadedDraft.assistDepartmentCodes.map(departmentLabel).join('、') || '暂无'}</span>
        <span>创建人：{operatorLabel(loadedDraft.createdBy)}</span>
        <span>创建时间：{formatTime(loadedDraft.createdAt)}</span>
      </div>
      <div className="draft-action-bar">
        <button type="button" onClick={copySteps}>复制草稿步骤</button>
        <Link className="secondary-link-button" to={`/events/${loadedDraft.eventCode}#demo-workflow`}>回到事件处置闭环</Link>
        <Link className="secondary-link-button" to="/work-orders">查看工单中心</Link>
      </div>
    </section>

    <section className="panel">
      <h2>草稿步骤</h2>
      <div className="draft-step-list">
        {loadedDraft.steps.map((step) => <article className="draft-step-card" key={step.order}>
          <h3>{step.order}. {step.actionName}</h3>
          <p>{translateDraftText(step.description)}</p>
          <div className="detail-meta">
            <span>执行部门：{departmentLabel(step.executorDepartmentCode)}</span>
            <span>时限：{step.deadlineMinutes} 分钟</span>
            <span>{step.approvalRequired ? '需要审批' : '无需额外审批'}</span>
          </div>
          <p className="muted">所需证据：{step.requiredEvidence.join('、') || '暂无'}</p>
          <p className="muted">预期产出：{step.expectedOutput}</p>
          <p className="muted">建议原因：{translateDraftText(step.rationale)}</p>
        </article>)}
      </div>
    </section>
  </main>;
}

function draftStepsText(draft: HandlingPlanDraft) {
  return [
    `工单处理草稿：${draft.planDraftId}`,
    `关联事件：${draft.eventCode}`,
    `主责部门：${departmentLabel(draft.primaryDepartmentCode ?? '')}`,
    `协同部门：${draft.assistDepartmentCodes.map(departmentLabel).join('、') || '暂无'}`,
    '',
    ...draft.steps.map((step) => [
      `${step.order}. ${step.actionName}`,
      `执行部门：${departmentLabel(step.executorDepartmentCode)}`,
      `时限：${step.deadlineMinutes} 分钟`,
      `措施：${translateDraftText(step.description)}`,
      `证据：${step.requiredEvidence.join('、')}`,
      `预期产出：${step.expectedOutput}`,
      `原因：${translateDraftText(step.rationale)}`,
    ].join('\n')),
  ].join('\n\n');
}

function translateDraftText(value: string) {
  return normalizeBusinessDisplayText(value)
    .replace(/\bPRIMARY_CONTENT\b/g, '主要舆情内容')
    .replace(/\bHIGH\b/g, '高风险')
    .replace(/\bCRITICAL\b/g, '重大风险')
    .replace(/\bMEDIUM\b/g, '中风险')
    .replace(/\bLOW\b/g, '低风险');
}

function operatorLabel(value: string) {
  return ({
    DEMO_RECOMMENDATION_OPERATOR: '处置建议操作人',
    DEMO_HANDLER: '部门经办人员',
    SYSTEM_AUTO_AGENT: '系统自动研判',
    opinion_analyst: '舆情管理人员',
  } as Record<string, string>)[value] ?? value;
}

const formatTime = (value: string) => new Date(value).toLocaleString('zh-CN');
