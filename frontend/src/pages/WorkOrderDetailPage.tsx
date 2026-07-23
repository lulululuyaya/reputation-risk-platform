import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { demoWorkflowApi, type WorkOrderCancellationReasonCode } from '../api/demo-workflow';
import { fastTrackApi, type FastWorkOrderDetail } from '../api/fast-track';
import { LoadError, Loading } from '../components/AsyncState';
import { useAssistantEventContext } from '../components/AssistantLauncher';
import { departmentLabel, riskLabel, workOrderStatusLabel } from '../ui/labels';
import { useIdentity } from '../auth/IdentityProvider';
import { canUseDemoAction, demoActionDeniedText } from '../auth/rolePolicy';

const terminalStatuses = ['COMPLETED', 'CANCELLED', 'REJECTED'];

export function WorkOrderDetailPage() {
  const { user } = useIdentity();
  const { workOrderId = '' } = useParams();
  const [orderState, setOrder] = useState<FastWorkOrderDetail>();
  const [error, setError] = useState<string>();
  const [feedback, setFeedback] = useState('');
  const [knowledgeNotes, setKnowledgeNotes] = useState('');
  const [caseChecked, setCaseChecked] = useState(true);
  const [sopChecked, setSopChecked] = useState(false);
  const [message, setMessage] = useState('');
  const [cancelReason, setCancelReason] = useState<WorkOrderCancellationReasonCode>('DUPLICATE');
  const [cancelDetail, setCancelDetail] = useState('');
  const [decisionComment, setDecisionComment] = useState('');

  const loadedOrder = orderState?.workOrderId === workOrderId ? orderState : undefined;
  useAssistantEventContext(loadedOrder?.event.eventId, !loadedOrder && !error);

  const load = useCallback(async () => {
    try {
      setOrder(await fastTrackApi.workOrder(workOrderId));
      setError(undefined);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '加载失败');
    }
  }, [workOrderId]);

  useEffect(() => {
    void load();
  }, [load]);

  const act = async (task: () => Promise<unknown>, successMessage = '操作成功。') => {
    try {
      await task();
      await load();
      setMessage(successMessage);
    } catch (reason) {
      setMessage(reason instanceof Error ? reason.message : '操作失败');
    }
  };

  if (error && !loadedOrder) return <main><LoadError message={error} onRetry={() => void load()} /></main>;
  if (!loadedOrder) return <main><Loading /></main>;

  const order = loadedOrder;
  const canHandle = canUseDemoAction(user, 'HANDLE_WORK_ORDER');
  const canGenerateKnowledge = canUseDemoAction(user, 'GENERATE_KNOWLEDGE');
  const canRequestCancelByRole = canUseDemoAction(user, 'REQUEST_WORK_ORDER_CANCELLATION');
  const canRequestCancel = canRequestCancelByRole && !terminalStatuses.includes(order.status);
  const canConfirmCancel = canUseDemoAction(user, 'CONFIRM_WORK_ORDER_CANCELLATION');
  const pendingCancellation = order.cancellationRequests.find((item) => item.request_status === 'PENDING');
  const title = businessText(order.title);
  const eventTitle = businessText(order.event.title);

  return (
    <main>
      <Link className="back-link" to="/work-orders">← 返回工单队列</Link>
      <div className="page-heading">
        <div>
          <p className="eyebrow">{order.workOrderId}</p>
          <h1>{title}</h1>
          <p className="muted">
            关联 <Link to={`/events/${order.event.eventId}`}>{eventTitle}</Link> · {displayStatus(order.status)}
          </p>
        </div>
        <button className="secondary-button" onClick={() => void load()}>更新工单详情</button>
      </div>

      {message && <p className="form-message">{message}</p>}

      <section className="panel">
        <h2>工单信息</h2>
        <div className="detail-meta">
          <span>主责：{order.primaryDepartmentName ?? departmentLabel(order.primaryDepartmentCode)}</span>
          <span>优先级：{riskLabel(order.priority)}</span>
          <span>负责人：{operatorLabel(order.assignee) ?? '待接单'}</span>
          <span>创建：{time(order.createdAt)}</span>
        </div>
        <p>处理要求：{businessText(order.handlingRequirement) ?? '暂无处理要求'}</p>
      </section>

      <section className="panel">
        <h2>工单处理</h2>
        <p className="muted">部门经办人员可先提交阶段反馈；确认已处理完毕后，再申请完成工单。</p>
        {!canHandle && <p className="muted">{demoActionDeniedText('HANDLE_WORK_ORDER')}</p>}
        {canHandle && <WorkOrderActions order={order} feedback={feedback} onFeedback={setFeedback} onAction={act} />}
      </section>

      <section className="panel">
        <h2>取消申请</h2>
        <p className="muted">取消工单不会自动关闭事件；事件是否继续观察、重开或结案仍由舆情管理或督办流程确认。</p>
        {pendingCancellation ? (
          <div className="compact-form">
            <p><strong>{pendingCancellation.public_id}</strong> · {cancellationReasonLabel(pendingCancellation.reason_code)} · 待确认</p>
            <small>发起人：{operatorLabel(pendingCancellation.requester)} · {time(pendingCancellation.requested_at)}</small>
            <p>{businessText(pendingCancellation.reason_detail) ?? '暂无详细说明'}</p>
            {canConfirmCancel ? (
              <>
                <textarea value={decisionComment} onChange={(event) => setDecisionComment(event.target.value)} placeholder="填写确认或驳回说明" />
                <div className="action-row">
                  <button onClick={() => void act(() => demoWorkflowApi.confirmCancellation(order.workOrderId, pendingCancellation.public_id, { decisionComment }), '取消申请已确认。')}>确认取消</button>
                  <button className="secondary-button" onClick={() => void act(() => demoWorkflowApi.rejectCancellation(order.workOrderId, pendingCancellation.public_id, { decisionComment }), '取消申请已驳回。')}>驳回申请</button>
                </div>
              </>
            ) : <p className="muted">{demoActionDeniedText('CONFIRM_WORK_ORDER_CANCELLATION')}</p>}
          </div>
        ) : (
          <div className="compact-form">
            <label>
              取消原因
              <select value={cancelReason} onChange={(event) => setCancelReason(event.target.value as WorkOrderCancellationReasonCode)}>
                {cancellationReasons.map((reason) => <option key={reason} value={reason}>{cancellationReasonLabel(reason)}</option>)}
              </select>
            </label>
            <textarea value={cancelDetail} onChange={(event) => setCancelDetail(event.target.value)} placeholder="请说明重复、误报、事件合并或创建错误的依据" />
            <button
              disabled={!canRequestCancel}
              title={cancellationDisabledReason(order.status, canRequestCancelByRole)}
              onClick={() => void act(() => demoWorkflowApi.requestCancellation(order.workOrderId, { reasonCode: cancelReason, reasonDetail: cancelDetail }), '取消申请已提交，等待确认。')}
            >
              提交取消申请
            </button>
            {!canRequestCancel && <p className="muted">{cancellationDisabledReason(order.status, canRequestCancelByRole)}</p>}
          </div>
        )}
        {order.cancellationRequests.filter((item) => item.request_status !== 'PENDING').length > 0 && (
          <ul className="timeline">
            {order.cancellationRequests.filter((item) => item.request_status !== 'PENDING').map((item) => (
              <li key={item.public_id}>
                <strong>{cancellationReasonLabel(item.reason_code)} · {item.request_status === 'APPROVED' ? '已确认取消' : '已驳回'}</strong>
                <small>{operatorLabel(item.requester)} → {operatorLabel(item.decision_operator) ?? '暂无'} · {item.decided_at ? time(item.decided_at) : '暂无时间'}</small>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="panel">
        <h2>知识沉淀</h2>
        <p className="muted">知识沉淀与工单完成分开处理；只在确有复盘价值时生成候选，后续仍需审核。</p>
        {order.status !== 'COMPLETED' ? (
          <p className="muted">工单完成后可沉淀为历史案例或标准操作流程候选。</p>
        ) : canGenerateKnowledge ? (
          <>
            <div className="action-row">
              <label><input type="checkbox" checked={caseChecked} onChange={(event) => setCaseChecked(event.target.checked)} /> 生成历史案例候选</label>
              <label><input type="checkbox" checked={sopChecked} onChange={(event) => setSopChecked(event.target.checked)} /> 提炼标准操作流程候选</label>
            </div>
            <textarea value={knowledgeNotes} onChange={(event) => setKnowledgeNotes(event.target.value)} placeholder="补充处置经验（可选）" />
            <button
              disabled={!caseChecked && !sopChecked}
              onClick={() => void act(
                () => fastTrackApi.createKnowledge(order.event.eventId, {
                  candidateType: caseChecked && sopChecked ? 'CASE_AND_SOP' : sopChecked ? 'SOP' : 'CASE',
                  sourceWorkOrderId: order.workOrderId,
                  generateCase: caseChecked,
                  generateSop: sopChecked,
                  additionalExperience: knowledgeNotes,
                  knowledgeReasons: ['有效处置经验'],
                }),
                '知识候选已生成，可到知识资产中查看。',
              )}
            >
              沉淀为知识候选
            </button>
          </>
        ) : <p className="muted">{demoActionDeniedText('GENERATE_KNOWLEDGE')}</p>}
      </section>

      <section className="panel">
        <h2>处理反馈</h2>
        {order.feedback.length ? order.feedback.map((item) => (
          <p key={item.public_id}>
            <strong>{operatorLabel(item.feedback_operator)}</strong>：{businessText(item.handling_result ?? item.action_taken) ?? '暂无内容'}
            <small>{time(item.created_at)}</small>
          </p>
        )) : <p className="muted">暂无反馈</p>}
      </section>

      <section className="panel">
        <h2>工单操作时间线</h2>
        <ul className="timeline">
          {order.timeline.map((item) => (
            <li key={item.public_id}>
              <strong>{businessText(item.operation_summary) ?? '工单状态已更新'}</strong>
              <small>{operatorLabel(item.operator)} · {time(item.created_at)}</small>
            </li>
          ))}
        </ul>
      </section>
    </main>
  );
}

function WorkOrderActions({
  order,
  feedback,
  onFeedback,
  onAction,
}: {
  order: FastWorkOrderDetail;
  feedback: string;
  onFeedback: (value: string) => void;
  onAction: (task: () => Promise<unknown>, successMessage?: string) => Promise<void>;
}) {
  const hasAction = order.allowedActions.accept || order.allowedActions.start || order.allowedActions.feedback || order.allowedActions.complete;
  if (!hasAction) return <p className="muted">{order.status === 'COMPLETED' ? '工单已完成，无需继续处理。' : '当前工单状态暂无可执行动作。'}</p>;
  return (
    <div className="compact-form">
      {order.allowedActions.accept && <button onClick={() => void onAction(() => demoWorkflowApi.accept(order.workOrderId), '已接单。')}>接单</button>}
      {order.allowedActions.start && <button onClick={() => void onAction(() => demoWorkflowApi.start(order.workOrderId), '已开始处理。')}>开始处理</button>}
      {(order.allowedActions.feedback || order.allowedActions.complete) && (
        <>
          <textarea value={feedback} onChange={(event) => onFeedback(event.target.value)} placeholder="填写处理措施、阶段进展或最终处理结果" />
          <div className="action-row">
            {order.allowedActions.feedback && (
              <button onClick={() => void onAction(() => demoWorkflowApi.feedback(order.workOrderId, { handlingResult: feedback, actionTaken: feedback }), '阶段反馈已提交。')}>
                提交阶段反馈
              </button>
            )}
            {order.allowedActions.complete && (
              <button className="secondary-button" onClick={() => void onAction(() => demoWorkflowApi.complete(order.workOrderId), '完成申请已提交。')}>
                申请完成工单
              </button>
            )}
          </div>
        </>
      )}
    </div>
  );
}

const time = (value: string) => new Date(value).toLocaleString('zh-CN');

function displayStatus(status: FastWorkOrderDetail['status']) {
  if (status === 'CREATED') return workOrderStatusLabel('ASSIGNED');
  if (status === 'PROCESSING') return workOrderStatusLabel('IN_PROGRESS');
  return workOrderStatusLabel(status as 'ACCEPTED' | 'COMPLETED' | 'REJECTED' | 'CANCELLED');
}

const cancellationReasons: WorkOrderCancellationReasonCode[] = ['DUPLICATE', 'FALSE_POSITIVE', 'EVENT_MERGED', 'CREATED_BY_MISTAKE'];

function cancellationReasonLabel(value: string) {
  return ({
    DUPLICATE: '重复事项',
    CREATED_BY_MISTAKE: '创建错误',
    EVENT_MERGED: '事件合并',
    FALSE_POSITIVE: '误报',
    ROUTING_ERROR: '路由错误',
  } as Record<string, string>)[value] ?? businessText(value) ?? value;
}

function cancellationDisabledReason(status: string, canRequestCancelByRole: boolean) {
  if (!canRequestCancelByRole) return demoActionDeniedText('REQUEST_WORK_ORDER_CANCELLATION');
  if (terminalStatuses.includes(status)) return '已完成、已取消或已驳回的工单不能再提交取消申请。';
  return undefined;
}

function operatorLabel(value: string | null | undefined) {
  if (!value) return undefined;
  return ({
    DEMO_HANDLER: '部门经办人员',
    DEMO_OPINION_ANALYST: '舆情管理人员',
    DEMO_RISK_REVIEWER: '风险复核人员',
    opinion_analyst: '舆情管理人员',
  } as Record<string, string>)[value] ?? businessText(value) ?? value;
}

function businessText(value: string | null | undefined) {
  if (!value) return undefined;
  const cleaned = value
    .replace(/【\s*Demo\s*】|\[\s*Demo\s*\]/gi, '')
    .replace(/在\s*Demo\s*中/g, '在系统中')
    .replace(/Demo\s*处置/g, '工单处置')
    .replace(/\bDEMO_HANDLER\b/g, '部门经办人员')
    .replace(/\bDEMO_OPINION_ANALYST\b/g, '舆情管理人员')
    .replace(/\bDEMO_RISK_REVIEWER\b/g, '风险复核人员')
    .trim();
  return cleaned || undefined;
}
