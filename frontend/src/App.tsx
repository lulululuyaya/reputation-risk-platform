import { useEffect, useState, type ReactNode } from 'react';
import { Link, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { apiMode } from './api/client';
import type { CurrentUser } from './api/contract';
import { IdentityProvider, useIdentity } from './auth/IdentityProvider';
import { canAccessBusinessPages } from './auth/pagePolicy';
import { hasRole } from './auth/rolePolicy';
import { AssistantContextProvider, AssistantLauncher } from './components/AssistantLauncher';
import { ErrorBoundary } from './components/ErrorBoundary';
import { ForbiddenState } from './components/ForbiddenState';
import { IdentitySwitcher } from './components/IdentitySwitcher';
import { LocalLoginPage } from './components/LocalLoginPage';
import { NotificationBell } from './components/NotificationBell';
import { ScopeContextBar } from './components/ScopeContextBar';
import { CaseDetailPage } from './pages/CaseDetailPage';
import { CasesPage } from './pages/CasesPage';
import { DashboardPage } from './pages/DashboardPage';
import { EventDetailPage } from './pages/EventDetailPage';
import { EventsPage } from './pages/EventsPage';
import { HandlingPlanDraftDetailPage } from './pages/HandlingPlanDraftDetailPage';
import { KnowledgeCandidateDetailPage } from './pages/KnowledgeCandidateDetailPage';
import { KnowledgeCandidatesPage } from './pages/KnowledgeCandidatesPage';
import { KnowledgeSearchPage } from './pages/KnowledgeSearchPage';
import { NotificationsPage } from './pages/NotificationsPage';
import { OpinionDetailPage } from './pages/OpinionDetailPage';
import { SopDetailPage } from './pages/SopDetailPage';
import { SopsPage } from './pages/SopsPage';
import { WorkOrderDetailPage } from './pages/WorkOrderDetailPage';
import { WorkOrdersPage } from './pages/WorkOrdersPage';
import { AdminConfigurationPage } from './pages/AdminConfigurationPage';
import { DailyReportsPage } from './pages/DailyReportsPage';
import { ensureCurrentNavigationGroupExpanded, loadExpandedNavigationGroups, navigationGroups, saveExpandedNavigationGroups, selectedNavigationItem, type NavigationGroup, type NavigationGroupId } from './ui/navigation';

const SIDEBAR_COLLAPSED_STORAGE_KEY = 'sunflower.navigation.sidebarCollapsed.v1';

export default function App() {
  return <IdentityProvider><AppShell /></IdentityProvider>;
}

function AppShell() {
  const { user, loading, error } = useIdentity();
  if (loading) return <div className="app-shell loading-shell"><BrandMark /></div>;
  if (apiMode === 'real' && !user) return <LocalLoginPage />;
  if (error || !user) return <div className="app-shell loading-shell"><BrandMark /><main><ForbiddenState message={error} /></main></div>;
  return <PlatformFrame user={user} showScope showIdentity><PlatformRoutes guarded /></PlatformFrame>;
}

function PlatformFrame({ children, user, showScope = false, showIdentity = false }: { children: ReactNode; user?: CurrentUser; showScope?: boolean; showIdentity?: boolean }) {
  const location = useLocation();
  return <AssistantContextProvider><div className="app-shell platform-shell">
    <WorkspaceHeader user={user} showIdentity={showIdentity} />
    <div className="workspace-layout">
      <Sidebar user={user} />
      <section className="workspace-content">
        {showScope ? <ScopeContextBar /> : <div className="scope-context real"><strong>数据源已连接</strong><span>当前为真实接口模式；资源权限由后端接口校验。</span></div>}
        <AssistantLauncher />
        <ErrorBoundary key={`${location.pathname}${location.search}`}>{children}</ErrorBoundary>
      </section>
    </div>
  </div></AssistantContextProvider>;
}

function WorkspaceHeader({ user, showIdentity }: { user?: CurrentUser; showIdentity: boolean }) {
  const navigate = useNavigate(); const [keyword, setKeyword] = useState('');
  const search = (event: React.FormEvent) => {
    event.preventDefault();
    if (keyword.trim()) navigate(`/events?keyword=${encodeURIComponent(keyword.trim())}`);
  };
  const name = user?.displayName ?? '当前用户';
  return <header className="workspace-header">
    <BrandMark />
    <form className="global-search" role="search" onSubmit={search}>
      <span aria-hidden="true">⌕</span><input value={keyword} onChange={(event) => setKeyword(event.target.value)} placeholder="搜索事件、帖子、案例、标准操作流程……" aria-label="全局搜索" />
    </form>
    <div className="workspace-tools">
      <ServiceStatus />
      <span className={`environment-badge ${apiMode}`}>{apiMode === 'mock' ? '演示环境' : '真实接口'}</span>
      <NotificationBell />
      <button className="top-icon-button" type="button" title="帮助中心功能暂未接入" aria-label="帮助"><span aria-hidden="true">?</span><em>帮助</em></button>
      <UserArea name={name} showIdentity={showIdentity} />
    </div>
  </header>;
}

function UserArea({ name, showIdentity }: { name: string; showIdentity: boolean }) {
  const { logout } = useIdentity();
  return <div className="user-area"><span className="user-avatar" aria-hidden="true">{name.slice(0, 1)}</span><span className="user-name">{name}</span>{apiMode === 'real' ? <button type="button" className="switch-account-button" onClick={logout}>切换账户</button> : showIdentity && <IdentitySwitcher />}</div>;
}

function BrandMark() {
  return <div className="brand-mark"><img src="/cmb-credit-card-center.svg" alt="招商银行信用卡中心" /><div><strong>太阳花·舆情洞察与处置平台</strong><small>洞察舆情脉搏，预见风险趋势，驱动协同处置</small></div></div>;
}

function ServiceStatus() {
  const [open, setOpen] = useState(false); const [loadedAt] = useState(() => new Date());
  return <div className="service-status"><button type="button" className="service-status-trigger" onClick={() => setOpen((value) => !value)} aria-expanded={open}><i />{apiMode === 'mock' ? '数据服务正常' : '数据源已连接'}</button>
    {open && <div className="service-status-panel" role="status"><strong>连接状态</strong><p><i />后端服务：{apiMode === 'mock' ? '演示数据服务已启动' : '已配置真实接口'}</p><p>数据库：暂无前端状态探测接口</p><p>模型服务：暂无前端状态探测接口</p><small>页面载入时间：{loadedAt.toLocaleString('zh-CN')}</small></div>}
  </div>;
}

function Sidebar({ user }: { user?: CurrentUser }) {
  const location = useLocation();
  const currentLocation = { pathname: location.pathname, search: location.search };
  const selected = selectedNavigationItem(currentLocation);
  const [expandedGroups, setExpandedGroups] = useState(() => loadExpandedNavigationGroups());
  const [collapsed, setCollapsed] = useState(() => typeof window !== 'undefined' ? window.localStorage.getItem(SIDEBAR_COLLAPSED_STORAGE_KEY) === 'true' : false);
  useEffect(() => { setExpandedGroups((groups) => ensureCurrentNavigationGroupExpanded(groups, currentLocation)); }, [location.pathname, location.search]);
  useEffect(() => { saveExpandedNavigationGroups(expandedGroups); }, [expandedGroups]);
  useEffect(() => { window.localStorage.setItem(SIDEBAR_COLLAPSED_STORAGE_KEY, String(collapsed)); }, [collapsed]);
  const toggleGroup = (groupId: NavigationGroupId) => setExpandedGroups((groups) => ({ ...groups, [groupId]: !groups[groupId] }));
  // Temporary demo-only visibility filter: keep system routes and permissions intact,
  // but remove the complete top-level system-management group from the sidebar.
  const visibleNavigationGroups = navigationGroups.filter((group) => group.id !== 'system');
  const groups = visibleNavigationGroups.map((group) => ({ ...group, items: group.items.filter((item) => !item.planned && canSeeNavigationItem(user, item.id)) })).filter((group) => group.items.length > 0);
  return <aside className={`platform-sidebar${collapsed ? ' collapsed' : ''}`} aria-label="主导航"><p className="sidebar-title">业务导航</p><div className="sidebar-nav">{groups.map((group) => <NavigationGroupMenu key={group.id} group={group} expanded={expandedGroups[group.id]} selected={selected} collapsed={collapsed} onToggle={() => toggleGroup(group.id)} />)}</div><button className="sidebar-collapse-button" type="button" onClick={() => setCollapsed((value) => !value)} aria-pressed={collapsed} aria-label={collapsed ? '展开菜单' : '收起菜单'}><span aria-hidden="true">{collapsed ? '›' : '‹'}</span><b>{collapsed ? '展开菜单' : '收起菜单'}</b></button></aside>;
}

function canSeeNavigationItem(user: CurrentUser | undefined, itemId: string) {
  if (!user) return false;
  if (['business-categories','department-routing','rule-configuration','audit-logs'].includes(itemId)) return hasRole(user, ['SYSTEM_ADMIN','RISK_REVIEWER','MANAGER','OPINION_ANALYST','TECHNICAL_READONLY']);
  if (hasRole(user, ['SYSTEM_ADMIN', 'TECHNICAL_READONLY'])) return false;
  if (['dashboard', 'events'].includes(itemId)) return hasRole(user, ['OPINION_ANALYST', 'RISK_REVIEWER', 'BUSINESS_HANDLER', 'CONSUMER_PROTECTION', 'BRAND_PR', 'LEGAL_COMPLIANCE', 'MANAGER']);
  if (itemId === 'review') return hasRole(user, ['OPINION_ANALYST', 'RISK_REVIEWER']);
  if (itemId === 'work-orders') return hasRole(user, ['OPINION_ANALYST', 'BUSINESS_HANDLER', 'CONSUMER_PROTECTION', 'BRAND_PR', 'LEGAL_COMPLIANCE', 'MANAGER']);
  if (itemId === 'observing') return hasRole(user, ['OPINION_ANALYST', 'MANAGER']);
  if (itemId === 'daily-reports') return user.dataScope.scopeCode === 'GLOBAL' && hasRole(user, ['OPINION_ANALYST','RISK_REVIEWER','MANAGER','SYSTEM_ADMIN']);
  if (['knowledge-candidates', 'cases', 'sops', 'knowledge-search'].includes(itemId)) return hasRole(user, ['OPINION_ANALYST', 'BUSINESS_HANDLER', 'CONSUMER_PROTECTION', 'BRAND_PR', 'LEGAL_COMPLIANCE', 'MANAGER']);
  return hasRole(user, ['MANAGER']);
}

function NavigationGroupMenu({ group, expanded, selected, collapsed, onToggle }: { group: NavigationGroup; expanded: boolean; selected: string | undefined; collapsed: boolean; onToggle: () => void }) {
  return <section className="sidebar-group"><button className="sidebar-group-toggle" type="button" onClick={onToggle} aria-expanded={expanded} title={group.label}><b className="sidebar-group-icon" aria-hidden="true">{group.icon}</b><span>{group.label}</span><i aria-hidden="true">{expanded ? '⌃' : '⌄'}</i></button>{(expanded || collapsed) && <div className="sidebar-group-items">{group.items.map((item) => item.planned ? <PlannedSidebarItem key={item.id} icon={item.icon} label={item.label} /> : <SidebarLink key={item.id} to={item.to!} icon={item.icon} label={item.label} active={selected === item.id} />)}</div>}</section>;
}

function SidebarLink({ to, icon, label, active }: { to: string; icon: string; label: string; active: boolean }) {
  return <Link className={`sidebar-link${active ? ' active' : ''}`} to={to} title={label}><b aria-hidden="true">{icon}</b><span>{label}</span></Link>;
}

function PlannedSidebarItem({ icon, label }: { icon: string; label: string }) {
  return <span className="planned-sidebar-item-tooltip" title="相关页面与接口尚未开放"><button className="sidebar-planned-item" type="button" disabled><b aria-hidden="true">{icon}</b><span>{label}</span><small>规划中</small></button></span>;
}

function PlatformRoutes({ guarded = false }: { guarded?: boolean }) {
  const page = (child: ReactNode) => guarded ? <PageGuard>{child}</PageGuard> : child;
  return <Routes>
    <Route path="/dashboard" element={page(<DashboardPage />)} />
    <Route path="/events" element={page(<EventsPage />)} />
    <Route path="/events/:eventId" element={page(<EventDetailPage />)} />
    <Route path="/opinions/:opinionId" element={page(<OpinionDetailPage />)} />
    <Route path="/work-orders" element={page(<WorkOrdersPage />)} />
    <Route path="/work-orders/:workOrderId" element={page(<WorkOrderDetailPage />)} />
    <Route path="/handling-plan-drafts/:planDraftId" element={page(<HandlingPlanDraftDetailPage />)} />
    <Route path="/knowledge-candidates" element={page(<KnowledgeCandidatesPage />)} />
    <Route path="/knowledge-candidates/:candidateId" element={page(<KnowledgeCandidateDetailPage />)} />
    <Route path="/cases" element={page(<CasesPage />)} />
    <Route path="/cases/:caseId" element={page(<CaseDetailPage />)} />
    <Route path="/sops" element={page(<SopsPage />)} />
    <Route path="/sops/:sopId" element={page(<SopDetailPage />)} />
    <Route path="/knowledge-search" element={page(<KnowledgeSearchPage />)} />
    <Route path="/admin/business-categories" element={page(<AdminConfigurationPage page="business" />)} />
    <Route path="/admin/department-routing" element={page(<AdminConfigurationPage page="routing" />)} />
    <Route path="/admin/rules" element={page(<AdminConfigurationPage page="rules" />)} />
    <Route path="/admin/audit-logs" element={page(<AdminConfigurationPage page="audit" />)} />
    <Route path="/notifications" element={page(<NotificationsPage />)} />
    <Route path="/reports/daily" element={page(<DailyReportsPage />)} />
    <Route path="*" element={<Navigate to="/dashboard" replace />} />
  </Routes>;
}

function PageGuard({ children }: { children: React.ReactNode }) {
  const { user } = useIdentity();
  const location = useLocation();
  const adminPage = location.pathname.startsWith('/admin/');
  const reportPage = location.pathname.startsWith('/reports/daily');
  const adminReadable = hasRole(user, ['SYSTEM_ADMIN', 'RISK_REVIEWER', 'MANAGER', 'OPINION_ANALYST', 'TECHNICAL_READONLY']);
  const reportReadable = user?.dataScope.scopeCode === 'GLOBAL' && hasRole(user, ['SYSTEM_ADMIN', 'RISK_REVIEWER', 'MANAGER', 'OPINION_ANALYST']);
  return (reportPage ? reportReadable : adminPage ? adminReadable : canAccessBusinessPages(user)) ? <>{children}</> : <main><ForbiddenState message="当前身份没有访问该页面的权限。" /></main>;
}
