import { createContext, useCallback, useContext, useEffect, useId, useMemo, useReducer, useRef, useState, type ReactNode } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { assistantApi, type AssistantChatResponse, type AssistantPageType, type AssistantSuggestedAction } from '../api/assistant';
import { isAccessDenied, isAssistantUnavailable, isAuthenticationRequired, isNotFound } from '../api/client';
import { fastTrackApi, type KnowledgeRecord, type HandlingRecommendation } from '../api/fast-track';
import { useIdentity } from '../auth/IdentityProvider';
import type { EventStatusCode, RiskLevelCode, WorkOrderStatusCode, EventSentimentCode } from '../api/contract';
import { assistantAnswerModeLabel, codeLabel, departmentLabel, riskLabel, eventStatusLabel, workOrderStatusLabel } from '../ui/labels';
import zhaoxiaomiao from '../assets/zhaoxiaomiao.png';
import { getPriorityLabel, getMatchReasonLabel } from '../utils/businessTextDisplay';

// ── Event data for the assistant ──

export interface AssistantEventData {
  title: string;
  currentRiskLevel: RiskLevelCode;
  potentialRiskLevel: RiskLevelCode;
  status: EventStatusCode;
  primaryDepartmentName: string | null;
  riskAssessmentSource: string;
  eventSentiment: EventSentimentCode;
  hasReview: boolean;
  hasRouting: boolean;
  hasWorkOrder: boolean;
  workOrderStatus?: WorkOrderStatusCode | null;
  workflowStatus?: string | null;
}

// ── Page context ──

export interface AssistantPageContext {
  pageType: AssistantPageType;
  resourcePublicId?: string;
  loading: boolean;
  pageLabel?: string;
  query?: string;
  eventData?: AssistantEventData;
}

export interface AssistantContextState { owner: string | undefined; context: AssistantPageContext | undefined; }
export type AssistantContextAction = { type: 'REGISTER'; owner: string; context: AssistantPageContext } | { type: 'UNREGISTER'; owner: string };

export function assistantContextReducer(state: AssistantContextState, action: AssistantContextAction): AssistantContextState {
  if (action.type === 'REGISTER') return { owner: action.owner, context: action.context };
  return state.owner === action.owner ? { owner: undefined, context: undefined } : state;
}

interface AssistantContextValue {
  context: AssistantPageContext | undefined;
  registerContext: (owner: string, context: AssistantPageContext) => void;
  unregisterContext: (owner: string) => void;
}
const AssistantContext = createContext<AssistantContextValue | undefined>(undefined);

export function AssistantContextProvider({ children }: { children: ReactNode }) {
  const [state, dispatch] = useReducer(assistantContextReducer, { owner: undefined, context: undefined });
  const registerContext = useCallback((owner: string, context: AssistantPageContext) => dispatch({ type: 'REGISTER', owner, context }), []);
  const unregisterContext = useCallback((owner: string) => dispatch({ type: 'UNREGISTER', owner }), []);
  const value = useMemo(() => ({ context: state.context, registerContext, unregisterContext }), [state.context, registerContext, unregisterContext]);
  return <AssistantContext.Provider value={value}>{children}</AssistantContext.Provider>;
}

export function useAssistantPageContext() {
  const value = useContext(AssistantContext);
  if (!value) throw new Error('AssistantContextProvider is required');
  return value;
}

export function assistantEventContext(eventPublicId: string | undefined, loading = false, eventData?: AssistantEventData): AssistantPageContext {
  return {
    pageType: 'EVENT_DETAIL',
    resourcePublicId: isEventPublicId(eventPublicId) ? eventPublicId : undefined,
    loading,
    pageLabel: '事件详情',
    eventData: isEventPublicId(eventPublicId) ? eventData : undefined,
  };
}

export function useAssistantEventContext(eventCode: string | undefined, loading = false, eventData?: AssistantEventData) {
  const { registerContext, unregisterContext } = useAssistantPageContext();
  const owner = useId();
  useEffect(() => {
    registerContext(owner, assistantEventContext(eventCode, loading, eventData));
    return () => unregisterContext(owner);
  }, [eventCode, loading, owner, registerContext, unregisterContext, eventData]);
}

export function assistantRequestErrorMessage(reason: unknown): string {
  return isAuthenticationRequired(reason) ? '登录状态已失效，请重新登录后继续使用招小喵助手。'
    : isAssistantUnavailable(reason) ? '招小喵助手当前未启用，请联系管理员或稍后重试。'
      : isAccessDenied(reason) ? '当前身份无权访问该事件的助手上下文。'
        : isNotFound(reason) ? '当前事件不存在或已不可访问。'
          : reason instanceof Error ? reason.message : '助手暂时无法回答，请稍后重试。';
}

export function isEventPublicId(value: string | undefined): value is string { return Boolean(value && /^EVT-[0-9A-HJKMNP-TV-Z]{13}$/.test(value)); }
export function canUseAssistantContext(context: AssistantPageContext | undefined): boolean {
  return Boolean(context && !context.loading && isEventPublicId(context.resourcePublicId));
}

// ── Structured result types ──

type StructuredResultType = 'EVENT_SUMMARY' | 'RISK_BASIS' | 'PROCESS_PROGRESS' | 'NEXT_STEPS' | 'SIMILAR_CASES' | 'DRAFT_PREVIEW' | 'TEXT';

interface StructuredResult {
  type: StructuredResultType;
  label: string;
  content?: string;
  cases?: KnowledgeRecord[];
  draft?: HandlingRecommendation;
  onNavigate?: () => void;
}

// ── New business quick actions ──

export const ASSISTANT_UNDERSTAND_ACTIONS = ['概括当前事件', '查看风险依据', '查看处置进展', '下一步建议'] as const;
export const ASSISTANT_CAPABILITY_ACTIONS = ['查找相似案例', '生成处置草稿'] as const;
export const ASSISTANT_INITIAL_QUICK_QUESTIONS = [...ASSISTANT_UNDERSTAND_ACTIONS, ...ASSISTANT_CAPABILITY_ACTIONS];

// ── Quick question config per page type ──

const pageQuickQuestions: Record<string, string[]> = {
  DASHBOARD: ['今天最需要关注哪些风险？', '有哪些潜在重大风险？', '哪些工单已经超时？', '哪些事件尚未确认主责部门？', '生成今日风险简报'],
  EVENT_LIST: ['概括当前筛选结果', '当前结果中有哪些重大风险？', '哪些事件仍待人工复核？', '哪些事件潜在风险为重大？'],
  EVENT_DETAIL: ASSISTANT_INITIAL_QUICK_QUESTIONS,
  WORK_ORDER_LIST: ['哪些工单已经超时？', '哪些重大风险工单尚未接单？', '哪些工单被驳回或重新路由？', '概括当前工单队列'],
  WORK_ORDER_DETAIL: ['概括当前处理进展', '这个工单下一步应该做什么？', '生成催办内容', '查看关联事件风险'],
  KNOWLEDGE_SEARCH: ['查找与当前事件相似的案例', '查找相关标准操作流程', '比较两个案例的处置方式'],
  CASE_DETAIL: ['概括当前案例', '当前案例适用于哪些问题？'],
  SOP_DETAIL: ['概括当前 SOP', '当前 SOP 适用于哪些问题？'],
  OTHER: ['打开舆情事件列表', '打开工单处理队列'],
};

export function assistantQuickQuestionsForContext(context: AssistantPageContext, roles: string[] = []) {
  const base = pageQuickQuestions[context.pageType] ?? pageQuickQuestions.OTHER;
  if (roles.includes('MANAGER') || roles.includes('SYSTEM_ADMIN')) return ['重大风险事件', '全局超时工单', '部门处置异常', '生成今日风险简报', ...base].slice(0, 5);
  if (roles.includes('BUSINESS_HANDLER') || roles.includes('CONSUMER_PROTECTION') || roles.includes('BRAND_PR')) return ['我的待接单', '即将超时', '已超时', '生成处置反馈草稿', ...base].slice(0, 5);
  return base;
}

export const ASSISTANT_MINIMIZED_STORAGE_KEY = 'reputation-risk-assistant-minimized';
export const assistantPageContextForPath = (pathname: string, search = ''): AssistantPageContext => {
  if (pathname === '/dashboard') return { pageType: 'DASHBOARD', loading: false, pageLabel: '态势总览', query: search };
  if (pathname === '/events') return { pageType: 'EVENT_LIST', loading: false, pageLabel: '舆情事件', query: search };
  if (pathname === '/work-orders') return { pageType: 'WORK_ORDER_LIST', loading: false, pageLabel: '工单处理队列', query: search };
  if (pathname === '/knowledge-search') return { pageType: 'KNOWLEDGE_SEARCH', loading: false, pageLabel: '知识检索', query: search };
  if (pathname.startsWith('/work-orders/')) return { pageType: 'WORK_ORDER_DETAIL', resourcePublicId: pathname.split('/')[2], loading: false, pageLabel: '工单详情' };
  if (pathname.startsWith('/events/')) return { pageType: 'EVENT_DETAIL', resourcePublicId: isEventPublicId(pathname.split('/')[2]) ? pathname.split('/')[2] : undefined, loading: false, pageLabel: '事件详情' };
  if (pathname.startsWith('/cases/')) return { pageType: 'CASE_DETAIL', resourcePublicId: pathname.split('/')[2], loading: false, pageLabel: '案例详情' };
  if (pathname.startsWith('/sops/')) return { pageType: 'SOP_DETAIL', resourcePublicId: pathname.split('/')[2], loading: false, pageLabel: 'SOP 详情' };
  return { pageType: 'OTHER', loading: false, pageLabel: '当前页面' };
};

// ── Next action derivation from event state ──

function deriveNextAction(eventData: AssistantEventData | undefined): string {
  if (!eventData) return '加载事件数据';
  if (eventData.eventSentiment === 'POSITIVE') return '正向事件，建议持续观察';
  if (!eventData.hasReview) return '确认人工复核与风险等级';
  if (!eventData.hasRouting) return '确认部门路由';
  if (!eventData.hasWorkOrder) return '创建处置工单';
  if (eventData.workOrderStatus === 'ASSIGNED') return '等待部门接单';
  if (eventData.workOrderStatus === 'ACCEPTED' || eventData.workOrderStatus === 'IN_PROGRESS') return '跟进工单处理进展';
  if (eventData.status === 'OBSERVING') return '持续观察事件动态';
  if (eventData.status === 'CLOSED') return '事件已关闭，可归档';
  return '查看完整处置流程';
}

// ── Conversation message types ──

interface AssistantMessage {
  id: string;
  role: 'user' | 'assistant';
  content: string;
  timestamp: number;
  pageKey: string;  // groups messages by page context (e.g. "event:EVT-xxx", "DASHBOARD")
  structuredResult?: StructuredResult;
  response?: AssistantChatResponse;
  isError?: boolean;
}

let _msgId = 0;
function nextId(): string { _msgId += 1; return `m${_msgId}`; }
const waitFor = (milliseconds: number) => new Promise<void>((resolve) => window.setTimeout(resolve, milliseconds));
const isDemoManualReviewQuestion = (eventId: string | undefined, question: string) => eventId === 'EVT-000SMX3R5ZM01' && /复核|人工审核/.test(question) && /为什么|为何|原因/.test(question);
const DEMO_MANUAL_REVIEW_STEP_DELAY_MS = 2_500;

/** Stable page key used to group conversation messages by page context. */
function currentPageKey(context: AssistantPageContext | undefined): string {
  if (!context) return 'unknown';
  if (context.pageType === 'EVENT_DETAIL' && context.resourcePublicId) return `event:${context.resourcePublicId}`;
  if (context.pageType === 'WORK_ORDER_DETAIL' && context.resourcePublicId) return `workorder:${context.resourcePublicId}`;
  return context.pageType;
}

// ── Main launcher ──

export function AssistantLauncher() {
  const navigate = useNavigate();
  const location = useLocation();
  const { logout, user } = useIdentity();
  const { context: registeredContext } = useAssistantPageContext();
  const context = registeredContext ?? assistantPageContextForPath(location.pathname, location.search);
  const [open, setOpen] = useState(false);
  const [minimized, setMinimized] = useState(() => { try { return window.localStorage.getItem(ASSISTANT_MINIMIZED_STORAGE_KEY) === 'true'; } catch { return false; } });
  const [messages, setMessages] = useState<AssistantMessage[]>([]);
  const [input, setInput] = useState('');
  const [isSending, setIsSending] = useState(false);
  const [generationStep, setGenerationStep] = useState<string>();
  const [showHistory, setShowHistory] = useState(false);
  const listRef = useRef<HTMLDivElement>(null);
  const contextReady = Boolean(context && !context.loading && (context.pageType === 'EVENT_DETAIL' || context.pageType === 'WORK_ORDER_DETAIL') && context.resourcePublicId);
  const pageHasContext = Boolean(context && !context.loading);
  const eventData = context?.eventData;
  const pageQuestions = assistantQuickQuestionsForContext(context, user?.roles.map((role) => role.roleCode) ?? []);
  const isEventDetail = context?.pageType === 'EVENT_DETAIL';
  const currentPk = currentPageKey(context);
  const currentMessages = messages.filter((m) => m.pageKey === currentPk);
  const previousMessages = messages.filter((m) => m.pageKey !== currentPk);

  useEffect(() => {
    if (!open) return;
    const closeOnEscape = (event: KeyboardEvent) => { if (event.key === 'Escape') setOpen(false); };
    window.addEventListener('keydown', closeOnEscape);
    return () => window.removeEventListener('keydown', closeOnEscape);
  }, [open]);

  // Scroll to bottom when messages change
  useEffect(() => {
    if (listRef.current) listRef.current.scrollTop = listRef.current.scrollHeight;
  }, [messages, isSending]);

  // ── Unified send — both quick-actions and free-form questions go here ──

  const sendMessage = useCallback(async (text: string) => {
    const trimmed = text.trim();
    if (!trimmed || isSending) return;
    const pk = currentPageKey(context);
    const userMsg: AssistantMessage = { id: nextId(), role: 'user', content: trimmed, timestamp: Date.now(), pageKey: pk };
    setMessages(prev => [...prev, userMsg]);
    setInput('');
    setIsSending(true);

    // ── Client-side structured actions (event detail) ──
    if (isEventDetail && eventData) {
      if (trimmed === '概括当前事件') {
        setMessages(prev => [...prev, { id: nextId(), role: 'assistant', content: '', timestamp: Date.now(), pageKey: pk, structuredResult: { type: 'EVENT_SUMMARY', label: '当前事件摘要' } }]);
        setIsSending(false); return;
      }
      if (trimmed === '查看风险依据') {
        setMessages(prev => [...prev, { id: nextId(), role: 'assistant', content: '', timestamp: Date.now(), pageKey: pk, structuredResult: { type: 'RISK_BASIS', label: '风险依据' } }]);
        setIsSending(false); return;
      }
      if (trimmed === '查看处置进展') {
        setMessages(prev => [...prev, { id: nextId(), role: 'assistant', content: '', timestamp: Date.now(), pageKey: pk, structuredResult: { type: 'PROCESS_PROGRESS', label: '处置进展' } }]);
        setIsSending(false); return;
      }
      if (trimmed === '下一步建议') {
        setMessages(prev => [...prev, { id: nextId(), role: 'assistant', content: '', timestamp: Date.now(), pageKey: pk, structuredResult: { type: 'NEXT_STEPS', label: '下一步建议' } }]);
        setIsSending(false); return;
      }
    }

    // ── API-dependent quick actions (event detail) ──
    if (isEventDetail && eventData && context?.resourcePublicId) {
      if (trimmed === '查找相似案例') {
        try {
          const result = await fastTrackApi.search({
            eventCode: context.resourcePublicId, eventTitle: eventData.title, eventSummary: '',
            issueCode: undefined, businessCategory: undefined,
            riskLevels: eventData.eventSentiment === 'NEGATIVE' ? [eventData.currentRiskLevel] : [],
          });
          setMessages(prev => [...prev, { id: nextId(), role: 'assistant', content: '', timestamp: Date.now(), pageKey: pk, structuredResult: { type: 'SIMILAR_CASES', label: '相似案例', cases: (result.cases ?? []).slice(0, 3) } }]);
        } catch (reason) {
          setMessages(prev => [...prev, { id: nextId(), role: 'assistant', content: reason instanceof Error ? reason.message : '查找相似案例失败', timestamp: Date.now(), pageKey: pk, isError: true }]);
        }
        setIsSending(false); return;
      }
      if (trimmed === '生成处置草稿') {
        try {
          const draft = await fastTrackApi.generateHandlingRecommendation(context.resourcePublicId, { includeResponseDraft: false });
          setMessages(prev => [...prev, { id: nextId(), role: 'assistant', content: '', timestamp: Date.now(), pageKey: pk, structuredResult: { type: 'DRAFT_PREVIEW', label: '处置草稿', draft } }]);
        } catch (reason) {
          setMessages(prev => [...prev, { id: nextId(), role: 'assistant', content: reason instanceof Error ? reason.message : '生成处置草稿失败', timestamp: Date.now(), pageKey: pk, isError: true }]);
        }
        setIsSending(false); return;
      }
    }

    // ── Free-form / API question (all pages) ──
    try {
      const responsePromise = assistantApi.chat({ pageType: context?.pageType ?? 'OTHER', resourcePublicId: context?.resourcePublicId || undefined, question: trimmed });
      if (isDemoManualReviewQuestion(context?.resourcePublicId, trimmed)) {
        for (const step of ['正在读取事件上下文与关联舆情…', '正在比对费用说明、账单展示与客服口径…', '正在评估潜在风险升级条件与传播影响…', '正在生成人工复核建议…']) {
          setGenerationStep(step);
          await waitFor(DEMO_MANUAL_REVIEW_STEP_DELAY_MS);
        }
      }
      const response = await responsePromise;
      setMessages(prev => [...prev, { id: nextId(), role: 'assistant', content: response.answer, timestamp: Date.now(), pageKey: pk, response }]);
    } catch (reason) {
      setMessages(prev => [...prev, { id: nextId(), role: 'assistant', content: assistantRequestErrorMessage(reason), timestamp: Date.now(), pageKey: pk, isError: true }]);
      if (isAuthenticationRequired(reason)) logout();
    } finally {
      setGenerationStep(undefined);
      setIsSending(false);
    }
  }, [context, eventData, isEventDetail, isSending, logout]);

  const retryLast = useCallback(() => {
    const last = [...messages].reverse().find(m => m.role === 'user');
    if (last) void sendMessage(last.content);
  }, [messages, sendMessage]);

  const followAction = (action: AssistantSuggestedAction) => {
    if (action.actionCode === 'REFRESH_ASSISTANT_CONTEXT') { retryLast(); return; }
    if (action.targetPageType === 'WORK_ORDER_DETAIL') { navigate(`/work-orders/${action.resourcePublicId}`); setOpen(false); return; }
    if (action.actionCode === 'OPEN_EVENT_REVIEW' || action.actionCode === 'OPEN_ROUTING_DETAIL' || action.actionCode === 'OPEN_WORK_ORDER_CREATE') {
      navigate(`/events/${action.resourcePublicId}#demo-workflow`); setOpen(false); return;
    }
    navigate(`/events/${action.resourcePublicId}`); setOpen(false);
  };

  const minimize = () => { setOpen(false); setMinimized(true); try { window.localStorage.setItem(ASSISTANT_MINIMIZED_STORAGE_KEY, 'true'); } catch { /* non-blocking */ } };
  const restore = () => { setMinimized(false); setOpen(true); try { window.localStorage.setItem(ASSISTANT_MINIMIZED_STORAGE_KEY, 'false'); } catch { /* non-blocking */ } };

  return <>
    <button className={`assistant-launcher ${minimized ? 'assistant-launcher-minimized' : ''}`} type="button" onClick={restore}
      title={context?.loading ? '关联事件加载中' : pageHasContext ? '打开招小喵舆情智能助手' : '了解招小喵的可用范围'} aria-label="打开招小喵舆情智能助手">
      {!minimized && !open && <span className="assistant-greeting" aria-hidden="true">您好！<br />我是您的智能助手<br />有什么可以帮您？</span>}
      <img src={zhaoxiaomiao} alt="" />
      <span className="assistant-launcher-label">招小喵助手</span>
    </button>
    {open && <aside className="assistant-drawer" aria-label="招小喵风险研判与督办助手">
      {/* ── Header ── */}
      <div className="assistant-drawer-header">
        <div className="assistant-header-titles">
          <h2 className="assistant-title">招小喵</h2>
          <p className="assistant-subtitle">风险研判与督办助手</p>
          {isEventDetail && context?.resourcePublicId && (
            <p className="assistant-event-code" title={context.resourcePublicId}>
              <span className="assistant-event-code-label">事件详情</span>
              <span className="assistant-event-code-value"> · {context.resourcePublicId}</span>
            </p>
          )}
          {!isEventDetail && (
            <p className="assistant-event-code">
              <span className="assistant-event-code-label">{context.pageLabel ?? '当前页面'}</span>
            </p>
          )}
        </div>
        <div className="assistant-header-actions">
          <button type="button" className="assistant-minimize" onClick={minimize} aria-label="最小化助手" title="最小化">
            <svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" strokeWidth="1.5"><line x1="3" y1="8" x2="13" y2="8" /></svg>
          </button>
          <button className="assistant-close" type="button" onClick={() => setOpen(false)} aria-label="关闭助手" title="关闭">
            <svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="currentColor" strokeWidth="1.5"><line x1="4" y1="4" x2="12" y2="12" /><line x1="12" y1="4" x2="4" y2="12" /></svg>
          </button>
        </div>
      </div>

      {/* ── Scrollable conversation area ── */}
      <div className="assistant-body" ref={listRef}>
        {/* ── Context / quick actions (always visible at top) ── */}
        {isEventDetail && eventData && (
          <CurrentEventCard eventData={eventData} eventCode={context?.resourcePublicId} onNavigate={(hash) => { navigate(`/events/${context?.resourcePublicId}${hash}`); setOpen(false); }} />
        )}
        {isEventDetail && !eventData && contextReady && (
          <div className="assistant-empty"><p>正在加载事件数据…</p></div>
        )}
        {isEventDetail && (
          <QuickActionGroups eventData={eventData} onAction={(action) => void sendMessage(action)} busy={isSending} />
        )}
        {!isEventDetail && pageQuestions.length > 0 && (
          <div className="assistant-quick-section">
            <h3>你可以这样问</h3>
            <div className="assistant-quick-questions">
              {pageQuestions.map((item) => (
                <button type="button" key={item} onClick={() => void sendMessage(item)}>{item}</button>
              ))}
            </div>
          </div>
        )}

        {/* ── Conversation messages ── */}
        <ConversationMessages
          currentMessages={currentMessages}
          previousMessages={previousMessages}
          currentPk={currentPk}
          showHistory={showHistory}
          onToggleHistory={() => setShowHistory((v) => !v)}
          eventData={eventData}
          eventCode={context?.resourcePublicId}
          onNavigate={(hash) => { navigate(`/events/${context?.resourcePublicId}${hash}`); setOpen(false); }}
          onQuickQuestion={(q) => void sendMessage(q)}
          onSuggestedAction={followAction}
          onRetry={retryLast}
        />

        {/* ── Loading indicator ── */}
        {isSending && <p className="assistant-loading" role="status">{generationStep ?? '正在处理…'}</p>}

        {/* ── Empty state (only when no messages at all) ── */}
        {messages.length === 0 && (
          <div className="assistant-empty assistant-empty-compact">
            <p>点击上方操作，或输入你的问题。</p>
          </div>
        )}
      </div>

      {/* ── Input area ── */}
      <div className="assistant-input-area">
        <AssistantInput question={input} onChange={setInput} onSubmit={() => void sendMessage(input)} busy={isSending} ready={pageHasContext} />
        <p className="assistant-footnote">招小喵仅提供辅助分析和草稿，正式操作仍需人工确认。</p>
      </div>
    </aside>}
  </>;
}

// ── Page-grouped conversation messages ──

function ConversationMessages({ currentMessages, previousMessages, currentPk, showHistory, onToggleHistory, eventData, eventCode, onNavigate, onQuickQuestion, onSuggestedAction, onRetry }:
  { currentMessages: AssistantMessage[]; previousMessages: AssistantMessage[]; currentPk: string; showHistory: boolean; onToggleHistory: () => void;
    eventData?: AssistantEventData; eventCode?: string; onNavigate: (hash: string) => void;
    onQuickQuestion: (q: string) => void; onSuggestedAction: (action: AssistantSuggestedAction) => void; onRetry: () => void }) {

  const renderMsg = (msg: AssistantMessage) => (
    <div key={msg.id} className={`assistant-message assistant-message-${msg.role}`}>
      {msg.role === 'user' && (
        <div className="assistant-message-bubble user-bubble">
          <span className="assistant-message-avatar">我</span>
          <p>{msg.content}</p>
        </div>
      )}
      {msg.role === 'assistant' && msg.structuredResult && (
        <div className="assistant-message-bubble assistant-bubble">
          <span className="assistant-message-avatar">喵</span>
          <StructuredResultCard result={msg.structuredResult} eventData={eventData} eventCode={eventCode} onNavigate={onNavigate} />
        </div>
      )}
      {msg.role === 'assistant' && !msg.structuredResult && msg.response && (
        <div className="assistant-message-bubble assistant-bubble">
          <span className="assistant-message-avatar">喵</span>
          <AssistantResponse response={msg.response} onQuickQuestion={onQuickQuestion} onSuggestedAction={onSuggestedAction} />
        </div>
      )}
      {msg.role === 'assistant' && !msg.structuredResult && !msg.response && msg.content && (
        <div className="assistant-message-bubble assistant-bubble">
          <span className="assistant-message-avatar">喵</span>
          {msg.isError ? (
            <div className="assistant-error" role="alert"><p>{msg.content}</p><button type="button" className="secondary-button" onClick={onRetry}>重试</button></div>
          ) : (
            <div className="assistant-answer-text"><p>{msg.content}</p></div>
          )}
        </div>
      )}
    </div>
  );

  // If nothing to show, return null
  if (currentMessages.length === 0 && previousMessages.length === 0) return null;

  return (
    <div className="assistant-conversation" aria-live="polite">
      {/* ── 本页对话 ── */}
      {currentMessages.length > 0 && (
        <>
          <div className="assistant-section-label">本页对话</div>
          <div className="assistant-conversation-group">{currentMessages.map(renderMsg)}</div>
        </>
      )}

      {/* ── 此前的聊天记录 ── */}
      {previousMessages.length > 0 && (
        <div className="assistant-history-group">
          <button type="button" className="assistant-history-toggle" onClick={onToggleHistory} aria-expanded={showHistory}>
            <span>此前的聊天记录（{previousMessages.length}）</span>
            <i aria-hidden="true">{showHistory ? '⌃' : '⌄'}</i>
          </button>
          {showHistory && (
            <div className="assistant-conversation-group">{previousMessages.map(renderMsg)}</div>
          )}
        </div>
      )}
    </div>
  );
}

// ── Current Event Card ──

function CurrentEventCard({ eventData, eventCode, onNavigate }: { eventData: AssistantEventData; eventCode?: string; onNavigate: (hash: string) => void }) {
  const nextAction = deriveNextAction(eventData);
  const requiresDisposal = eventData.eventSentiment === 'NEGATIVE';

  return (
    <section className="current-event-card">
      <h3 className="current-event-card-title">当前事件</h3>
      <dl className="current-event-fields">
        <div className="current-event-field">
          <dt>事件标题</dt>
          <dd className="current-event-title-text" title={eventData.title}>{eventData.title}</dd>
        </div>
        {requiresDisposal && (
          <>
            <div className="current-event-field">
              <dt>当前风险</dt>
              <dd><span className={`tag risk-${eventData.currentRiskLevel.toLowerCase()}`}>{riskLabel(eventData.currentRiskLevel)}</span></dd>
            </div>
            <div className="current-event-field">
              <dt>潜在风险</dt>
              <dd><span className={`tag risk-${eventData.potentialRiskLevel.toLowerCase()}`}>{riskLabel(eventData.potentialRiskLevel)}</span></dd>
            </div>
          </>
        )}
        {!requiresDisposal && (
          <div className="current-event-field">
            <dt>处置状态</dt>
            <dd><span className="tag status-tag">非负向事件</span></dd>
          </div>
        )}
        <div className="current-event-field">
          <dt>状态</dt>
          <dd><span className="tag status-tag">{eventStatusLabel(eventData.status)}</span></dd>
        </div>
        <div className="current-event-field">
          <dt>主责部门</dt>
          <dd>{eventData.primaryDepartmentName ?? '待确认'}</dd>
        </div>
        <div className="current-event-field">
          <dt>工单</dt>
          <dd>{eventData.hasWorkOrder ? (eventData.workOrderStatus ? workOrderStatusLabel(eventData.workOrderStatus) : '处理中') : '尚未创建'}</dd>
        </div>
        <div className="current-event-field current-event-next">
          <dt>下一步</dt>
          <dd>{nextAction}</dd>
        </div>
      </dl>
      <div className="current-event-actions">
        {eventCode && <button type="button" className="secondary-button" onClick={() => onNavigate('')}>查看完整事件</button>}
        <button type="button" className="secondary-button" onClick={() => onNavigate('#demo-workflow')}>进入部门路由</button>
      </div>
    </section>
  );
}

// ── Quick Action Groups ──

function QuickActionGroups({ eventData, onAction, busy }: { eventData?: AssistantEventData; onAction: (action: string) => void; busy: boolean }) {
  const understandActions = [...ASSISTANT_UNDERSTAND_ACTIONS];
  const capabilityActions = [...ASSISTANT_CAPABILITY_ACTIONS];

  // Hide inapplicable actions based on event state
  const visibleUnderstand = understandActions.filter((action) => {
    if (action === '查看处置进展' && eventData && !eventData.hasWorkOrder) return true; // show but will guide to create
    return true;
  });

  return (
    <div className="quick-action-groups">
      <div className="quick-action-group">
        <h3 className="quick-action-group-label">理解当前事件</h3>
        <div className="assistant-quick-questions">
          {visibleUnderstand.map((item) => (
            <button type="button" key={item} disabled={busy} onClick={() => onAction(item)}>
              {item}
            </button>
          ))}
        </div>
      </div>
      <div className="quick-action-group quick-action-group-secondary">
        <h3 className="quick-action-group-label">调用已有能力</h3>
        <div className="assistant-quick-questions">
          {capabilityActions.map((item) => (
            <button type="button" key={item} className="quick-action-capability" disabled={busy} onClick={() => onAction(item)}>
              {item}
            </button>
          ))}
        </div>
      </div>
    </div>
  );
}

// ── Structured Result Card ──

function StructuredResultCard({ result, eventData, eventCode, onNavigate }: { result: StructuredResult; eventData?: AssistantEventData; eventCode?: string; onNavigate: (hash: string) => void }) {
  if (result.type === 'EVENT_SUMMARY' && eventData) {
    return (
      <section className="structured-card">
        <h3 className="structured-card-label">当前事件摘要</h3>
        <EventSummaryContent eventData={eventData} />
        {eventCode && (
          <div className="structured-card-actions">
            <button type="button" className="secondary-button" onClick={() => onNavigate('')}>查看完整事件</button>
          </div>
        )}
      </section>
    );
  }

  if (result.type === 'RISK_BASIS' && eventData) {
    return (
      <section className="structured-card">
        <h3 className="structured-card-label">风险依据</h3>
        <RiskBasisContent eventData={eventData} />
        <div className="structured-card-actions">
          <button type="button" className="secondary-button" onClick={() => onNavigate('#demo-workflow')}>查看风险研判区域</button>
        </div>
      </section>
    );
  }

  if (result.type === 'PROCESS_PROGRESS' && eventData) {
    return (
      <section className="structured-card">
        <h3 className="structured-card-label">处置进展</h3>
        <ProcessProgressContent eventData={eventData} />
        <div className="structured-card-actions">
          {eventData.hasWorkOrder ? (
            <button type="button" className="secondary-button" onClick={() => onNavigate('#demo-workflow')}>查看工单</button>
          ) : (
            <button type="button" className="secondary-button" onClick={() => onNavigate('#demo-workflow')}>进入处置流程</button>
          )}
        </div>
      </section>
    );
  }

  if (result.type === 'NEXT_STEPS' && eventData) {
    const nextAction = deriveNextAction(eventData);
    return (
      <section className="structured-card">
        <h3 className="structured-card-label">下一步建议</h3>
        <p className="structured-card-text">{nextAction}</p>
        <p className="muted" style={{ marginTop: 6 }}>建议在事件详情页完成对应操作。</p>
        <div className="structured-card-actions">
          <button type="button" className="secondary-button" onClick={() => onNavigate('#demo-workflow')}>进入处置流程</button>
        </div>
      </section>
    );
  }

  if (result.type === 'SIMILAR_CASES') {
    const cases = result.cases ?? [];
    return (
      <section className="structured-card">
        <h3 className="structured-card-label">相似案例</h3>
        {cases.length === 0 ? (
          <p className="muted">暂无匹配的历史案例。</p>
        ) : (
          <ul className="case-list-compact">
            {cases.map((item, index) => (
              <li key={item.caseId ?? index}>
                <strong>{item.title ?? '未命名案例'}</strong>
              <p className="muted">{(item.matchReasons ?? []).map(getMatchReasonLabel).join('、') || '暂无匹配原因'}</p>
              </li>
            ))}
          </ul>
        )}
        <div className="structured-card-actions">
          {cases.length > 0 && cases[0]?.caseId && (
            <button type="button" className="secondary-button" onClick={() => { window.location.hash = ''; /* navigate handled by parent */ }}>
              查看全部相关知识
            </button>
          )}
        </div>
      </section>
    );
  }

  if (result.type === 'DRAFT_PREVIEW') {
    const draft = result.draft;
    const actions = draft?.recommendedActions ?? [];
    return (
      <section className="structured-card">
        <h3 className="structured-card-label">处置草稿预览</h3>
        {!draft ? (
          <p className="muted">草稿生成中…</p>
        ) : (
          <>
            <div className="detail-meta" style={{ marginBottom: 8 }}>
              <span>建议编号：{draft.recommendationId}</span>
              <span>紧急程度：{getPriorityLabel(draft.urgency)}</span>
              {draft.provisional && <span className="tag risk-medium">规则辅助生成</span>}
            </div>
            {draft.summary && <p className="structured-card-text">{draft.summary}</p>}
            {actions.length > 0 && (
              <ul className="draft-step-list-compact">
                {actions.slice(0, 3).map((action) => (
                  <li key={action.order} className="draft-step-item">
                    <strong>{action.order}. {action.actionName}</strong>
                    <small>{departmentLabel(action.executorDepartmentCode)} · {action.deadlineMinutes} 分钟</small>
                  </li>
                ))}
                {actions.length > 3 && <li className="muted">…及其他 {actions.length - 3} 个步骤</li>}
              </ul>
            )}
            <p className="muted" style={{ marginTop: 8 }}>草稿不会自动创建正式工单，需人工确认后带入表单。</p>
            <div className="structured-card-actions">
              <button type="button" className="secondary-button" onClick={() => onNavigate('#handling-recommendation')}>带入现有表单</button>
            </div>
          </>
        )}
      </section>
    );
  }

  // TEXT fallback
  return (
    <section className="structured-card">
      <p className="structured-card-text">{result.content}</p>
    </section>
  );
}

// ── Structured content helpers ──

function EventSummaryContent({ eventData }: { eventData: AssistantEventData }) {
  const requiresDisposal = eventData.eventSentiment === 'NEGATIVE';
  return (
    <dl className="current-event-fields">
      <div className="current-event-field">
        <dt>事件标题</dt>
        <dd>{eventData.title}</dd>
      </div>
      {requiresDisposal && (
        <>
          <div className="current-event-field">
            <dt>当前风险</dt>
            <dd><span className={`tag risk-${eventData.currentRiskLevel.toLowerCase()}`}>{riskLabel(eventData.currentRiskLevel)}</span></dd>
          </div>
          <div className="current-event-field">
            <dt>潜在风险</dt>
            <dd><span className={`tag risk-${eventData.potentialRiskLevel.toLowerCase()}`}>{riskLabel(eventData.potentialRiskLevel)}</span></dd>
          </div>
        </>
      )}
      <div className="current-event-field">
        <dt>事件状态</dt>
        <dd><span className="tag status-tag">{eventStatusLabel(eventData.status)}</span></dd>
      </div>
      <div className="current-event-field">
        <dt>主责部门</dt>
        <dd>{eventData.primaryDepartmentName ?? '待确认'}</dd>
      </div>
      <div className="current-event-field">
        <dt>工单</dt>
        <dd>{eventData.hasWorkOrder ? (eventData.workOrderStatus ? workOrderStatusLabel(eventData.workOrderStatus) : '处理中') : '尚未创建'}</dd>
      </div>
    </dl>
  );
}

function RiskBasisContent({ eventData }: { eventData: AssistantEventData }) {
  const source = eventData.riskAssessmentSource;
  return (
    <div className="risk-basis-content">
      <div className="risk-basis-row">
        <strong>风险评估来源</strong>
        <span>{source === 'FORMAL_M4' ? '事件级风险评估（M4 正式）' : '聚合风险摘要（待人工复核）'}</span>
      </div>
      <div className="risk-basis-row">
        <strong>当前风险</strong>
        <span className={`tag risk-${eventData.currentRiskLevel.toLowerCase()}`}>{riskLabel(eventData.currentRiskLevel)}</span>
      </div>
      <div className="risk-basis-row">
        <strong>潜在风险</strong>
        <span className={`tag risk-${eventData.potentialRiskLevel.toLowerCase()}`}>{riskLabel(eventData.potentialRiskLevel)}</span>
      </div>
      <div className="risk-basis-row">
        <strong>人工复核</strong>
        <span>{eventData.hasReview ? '已完成' : '尚未完成'}</span>
      </div>
      <p className="muted" style={{ marginTop: 8 }}>风险依据来自事件聚合分析和 AI 联合研判结果。完整研判详情请查看事件详情页风险研判区域。</p>
    </div>
  );
}

function ProcessProgressContent({ eventData }: { eventData: AssistantEventData }) {
  return (
    <div className="process-progress-content">
      <div className="risk-basis-row">
        <strong>工作流状态</strong>
        <span className="tag status-tag">{eventStatusLabel(eventData.status)}</span>
      </div>
      <div className="risk-basis-row">
        <strong>人工复核</strong>
        <span>{eventData.hasReview ? '已完成' : '未完成'}</span>
      </div>
      <div className="risk-basis-row">
        <strong>部门路由</strong>
        <span>{eventData.hasRouting || eventData.primaryDepartmentName ? eventData.primaryDepartmentName ?? '已路由' : '未路由'}</span>
      </div>
      <div className="risk-basis-row">
        <strong>关联工单</strong>
        <span>{eventData.hasWorkOrder ? (eventData.workOrderStatus ? workOrderStatusLabel(eventData.workOrderStatus) : '已创建') : '尚未创建'}</span>
      </div>
      {!eventData.hasWorkOrder && (
        <p className="muted" style={{ marginTop: 8 }}>当前事件尚未创建工单，可进入处置流程创建。</p>
      )}
    </div>
  );
}

// ── Input area ──

function AssistantInput({ question, onChange, onSubmit, busy, ready }: { question: string; onChange: (value: string) => void; onSubmit: () => void; busy: boolean; ready: boolean }) {
  const textareaRef = useRef<HTMLTextAreaElement>(null);

  const handleKeyDown = (event: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === 'Enter' && !event.shiftKey) {
      event.preventDefault();
      if (question.trim() && !busy) onSubmit();
    }
  };

  const adjustHeight = () => {
    const el = textareaRef.current;
    if (!el) return;
    el.style.height = 'auto';
    el.style.height = `${Math.min(el.scrollHeight, 120)}px`;
  };

  useEffect(() => {
    adjustHeight();
  }, [question]);

  return (
    <form className="assistant-input-form" onSubmit={(event) => { event.preventDefault(); if (question.trim() && !busy) onSubmit(); }}>
      <textarea
        ref={textareaRef}
        className="assistant-input-textarea"
        value={question}
        maxLength={2000}
        onChange={(event) => { onChange(event.target.value); }}
        onKeyDown={handleKeyDown}
        placeholder="问招小喵当前事件的问题…"
        rows={2}
        aria-label="输入你的问题"
        disabled={busy}
      />
      <button
        type="submit"
        className="assistant-send-button"
        disabled={busy || !question.trim() || !ready}
        aria-label="发送问题"
      >
        {busy ? '…' : '发送'}
      </button>
    </form>
  );
}

// ── Backend AI response (preserved from original) ──

function AssistantResponse({ response, onQuickQuestion, onSuggestedAction }: { response: AssistantChatResponse; onQuickQuestion: (question: string) => void; onSuggestedAction: (action: AssistantSuggestedAction) => void }) {
  const fallback = response.warnings.find((item) => item.code === 'TEMPLATE_FALLBACK');
  return <div className="assistant-response" aria-live="polite">
    <section><div className="assistant-section-heading"><h3>回答</h3><span className={`assistant-mode ${response.answerMode.toLowerCase()}`}>{assistantAnswerModeLabel(response.answerMode)}</span></div><p className="assistant-answer">{response.answer}</p>{fallback && <div className="assistant-generation-status template_fallback"><strong>当前结果由规则辅助生成，需要人工重点核验。</strong></div>}</section>
    <section><h3>快捷问题</h3><div className="assistant-quick-questions">{response.quickQuestions.map((item) => <button type="button" key={item} onClick={() => onQuickQuestion(item)}>{item}</button>)}</div></section>
    <section><h3>提示与限制</h3>{response.warnings.filter((item) => item.code !== 'TEMPLATE_FALLBACK').length ? <ul className="assistant-warnings">{response.warnings.filter((item) => item.code !== 'TEMPLATE_FALLBACK').map((item) => <li key={`${item.code}-${item.message}`}>{businessWarning(item.code, item.message)}</li>)}</ul> : <p className="muted">回答基于当前可见的事件数据，仅供研判参考。</p>}</section>
    <section><h3>建议操作</h3><ul className="assistant-list assistant-actions">{response.suggestedActions.map((item) => <SuggestedAction key={item.actionCode} action={item} onClick={() => onSuggestedAction(item)} />)}</ul></section>
  </div>;
}

function businessWarning(code: string, message: string) {
  return /MODEL|FALLBACK|TEMPLATE/.test(code) ? '当前部分结果由规则辅助生成，需要人工重点核验。' : message;
}

function SuggestedAction({ action, onClick }: { action: AssistantSuggestedAction; onClick: () => void }) {
  return <li><button type="button" className="assistant-action-button" onClick={onClick}>{action.label}</button><p>{action.description ?? '需由人工在对应业务页面继续操作。'}</p>{action.requiresHumanConfirmation && <em>仅导航或刷新，需人工确认；不会自动执行。</em>}</li>;
}
