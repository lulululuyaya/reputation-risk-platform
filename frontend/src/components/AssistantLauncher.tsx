import { createContext, useCallback, useContext, useEffect, useId, useMemo, useReducer, useState, type ReactNode } from 'react';
import { useNavigate } from 'react-router-dom';
import { assistantApi, type AssistantChatResponse, type AssistantPageType, type AssistantSuggestedAction } from '../api/assistant';
import { isAccessDenied, isAssistantUnavailable, isAuthenticationRequired, isNotFound } from '../api/client';
import { useIdentity } from '../auth/IdentityProvider';
import zhaoxiaomiao from '../assets/zhaoxiaomiao.png';

export interface AssistantPageContext {
  pageType: AssistantPageType;
  resourcePublicId: string | undefined;
  loading: boolean;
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

export function assistantEventContext(eventPublicId: string | undefined, loading = false): AssistantPageContext {
  return { pageType: 'EVENT_DETAIL', resourcePublicId: isEventPublicId(eventPublicId) ? eventPublicId : undefined, loading };
}

/** Registers only an event code obtained from a successfully loaded business response. */
export function useAssistantEventContext(eventCode: string | undefined, loading = false) {
  const { registerContext, unregisterContext } = useAssistantPageContext();
  const owner = useId();
  useEffect(() => {
    registerContext(owner, assistantEventContext(eventCode, loading));
    return () => unregisterContext(owner);
  }, [eventCode, loading, owner, registerContext, unregisterContext]);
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

export const ASSISTANT_INITIAL_QUICK_QUESTIONS = [
  '这个事件目前是什么状态？',
  '为什么是这个风险等级？',
  '是否已经完成人工复核？',
  '哪个部门负责？',
  '工单处理到哪一步？',
  '下一步应该做什么？',
];

/** Global launcher; EVENT_DETAIL is the sole frozen page context in the first MVP phase. */
export function AssistantLauncher() {
  const navigate = useNavigate();
  const { logout } = useIdentity();
  const { context } = useAssistantPageContext();
  const [open, setOpen] = useState(false);
  const [question, setQuestion] = useState('');
  const [response, setResponse] = useState<AssistantChatResponse>();
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const contextReady = canUseAssistantContext(context);

  useEffect(() => {
    setResponse(undefined);
    setError(undefined);
    setOpen(false);
    setQuestion('');
  }, [context?.resourcePublicId, context?.loading]);

  useEffect(() => {
    if (!open) return;
    const closeOnEscape = (event: KeyboardEvent) => { if (event.key === 'Escape') setOpen(false); };
    window.addEventListener('keydown', closeOnEscape);
    return () => window.removeEventListener('keydown', closeOnEscape);
  }, [open]);

  const ask = async (nextQuestion = question) => {
    const eventPublicId = context?.resourcePublicId;
    if (!canUseAssistantContext(context) || !isEventPublicId(eventPublicId) || !nextQuestion.trim()) {
      setError(context?.loading ? '当前事件正在加载，尚未获得 EVT-* 公共编号。' : !context ? '当前页面暂不支持助手上下文。' : '请输入问题后再发送。');
      return;
    }
    setBusy(true);
    setError(undefined);
    try {
      setQuestion(nextQuestion);
      setResponse(await assistantApi.chat({ pageType: 'EVENT_DETAIL', resourcePublicId: eventPublicId, question: nextQuestion.trim() }));
    } catch (reason) {
      setResponse(undefined);
      setError(assistantRequestErrorMessage(reason));
      if (isAuthenticationRequired(reason)) logout();
    } finally {
      setBusy(false);
    }
  };

  const followAction = (action: AssistantSuggestedAction) => {
    if (action.actionCode === 'REFRESH_ASSISTANT_CONTEXT') { void ask(); return; }
    if (action.targetPageType === 'WORK_ORDER_DETAIL') { navigate(`/work-orders/${action.resourcePublicId}`); setOpen(false); return; }
    if (action.actionCode === 'OPEN_EVENT_REVIEW' || action.actionCode === 'OPEN_ROUTING_DETAIL' || action.actionCode === 'OPEN_WORK_ORDER_CREATE') {
      navigate(`/events/${action.resourcePublicId}#demo-workflow`); setOpen(false); return;
    }
    navigate(`/events/${action.resourcePublicId}`); setOpen(false);
  };

  return <>
    <button className="assistant-launcher" type="button" onClick={() => setOpen(true)}
      title={context?.loading ? '关联事件加载中' : contextReady ? '打开招小喵舆情智能助手' : '了解招小喵的可用范围'} aria-label="打开招小喵舆情智能助手">
      <span className="assistant-greeting" aria-hidden="true">您好！<br />我是您的智能助手，<br />有什么可以帮您？</span>
      <img src={zhaoxiaomiao} alt="" />
      <span className="assistant-launcher-label">招小喵助手</span>
    </button>
    {open && <aside className="assistant-drawer" aria-label="招小喵舆情智能助手">
      <div className="assistant-drawer-header"><div><p className="eyebrow">演示版本 · 只读</p><h2>招小喵 · 舆情智能助手</h2><small>{contextReady ? `事件上下文 · ${context?.resourcePublicId}` : '事件级舆情研判与处置协同助手'}</small></div><button className="assistant-close" type="button" onClick={() => setOpen(false)} aria-label="关闭助手">×</button></div>
      {!contextReady ? <div className="assistant-empty assistant-unavailable" role="status"><strong>{context?.loading ? '关联事件正在加载' : '当前页面暂无具体事件上下文'}</strong><p>招小喵目前用于具体舆情事件的研判与处置辅助。请先进入某个事件详情、复核、路由或工单页面。</p><button type="button" onClick={() => { navigate('/events'); setOpen(false); }}>查看舆情事件</button></div> : <><p className="assistant-disclaimer">仅提供上下文研判辅助；不会自动修改风险、复核、路由、工单、案例或 SOP。</p><form className="assistant-question" onSubmit={(event) => { event.preventDefault(); void ask(); }}>
        <label htmlFor="assistant-question-input">你的问题</label>
        <textarea id="assistant-question-input" value={question} maxLength={2000} onChange={(event) => setQuestion(event.target.value)} placeholder="例如：这个事件有哪些需要人工关注的风险？" />
        <button type="submit" disabled={busy || !question.trim()}>{busy ? '正在整理…' : '发送问题'}</button>
      </form>
      {busy && <p className="assistant-loading" role="status">正在读取助手上下文…</p>}
      {error && <div className="assistant-error" role="alert"><p>{error}</p><button type="button" className="secondary-button" onClick={() => void ask()}>重试</button></div>}
      {response && <AssistantResponse response={response} onQuickQuestion={(value) => void ask(value)} onSuggestedAction={followAction} />}
      {!response && !error && !busy && <div className="assistant-empty"><strong>可从事件上下文开始提问</strong><p>选择一个快捷问题，或输入你想了解的事件状态、风险、复核、部门路由和工单进展。</p><div className="assistant-quick-questions">{ASSISTANT_INITIAL_QUICK_QUESTIONS.map((item) => <button type="button" key={item} onClick={() => void ask(item)}>{item}</button>)}</div></div>}</>}
    </aside>}
  </>;
}

function AssistantResponse({ response, onQuickQuestion, onSuggestedAction }: { response: AssistantChatResponse; onQuickQuestion: (question: string) => void; onSuggestedAction: (action: AssistantSuggestedAction) => void }) {
  const fallback = response.warnings.find((item) => item.code === 'TEMPLATE_FALLBACK');
  return <div className="assistant-response" aria-live="polite">
    <section><div className="assistant-section-heading"><h3>回答</h3><span className={`assistant-mode ${response.answerMode.toLowerCase()}`}>AI 辅助结果</span></div><p className="assistant-answer">{response.answer}</p><div className={`assistant-generation-status ${response.answerMode.toLowerCase()}`}><strong>仅供人工研判参考</strong><p>{fallback ? '当前结果由规则辅助生成，需要人工重点核验。' : '回答基于当前事件的可见数据整理，仍需人工确认。'}</p></div></section>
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
