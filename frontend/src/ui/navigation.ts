export type NavigationGroupId = 'monitoring' | 'handling' | 'knowledge' | 'system';

export interface ExpandedNavigationGroups extends Record<NavigationGroupId, boolean> {}

export interface NavigationItem {
  id: string;
  label: string;
  icon: string;
  to?: string;
  planned?: boolean;
}

export interface NavigationGroup {
  id: NavigationGroupId;
  label: string;
  icon: string;
  items: NavigationItem[];
}

export interface NavigationLocation {
  pathname: string;
  search: string;
}

export const NAVIGATION_EXPANDED_STORAGE_KEY = 'sunflower.navigation.expandedGroups.v1';

export const defaultExpandedNavigationGroups: ExpandedNavigationGroups = {
  monitoring: true,
  handling: true,
  knowledge: true,
  system: false,
};

export const navigationGroups: NavigationGroup[] = [
  { id: 'monitoring', label: '舆情监测', icon: '⌁', items: [
    { id: 'dashboard', label: '态势总览', icon: '◔', to: '/dashboard' },
    { id: 'events', label: '舆情事件', icon: '▱', to: '/events' },
    { id: 'review', label: '人工复核', icon: '♡', to: '/events?status=REVIEW' },
    { id: 'daily-reports', label: '风险日报', icon: '▥', to: '/reports/daily' },
  ] },
  { id: 'handling', label: '协同处置', icon: '♙', items: [
    { id: 'work-orders', label: '工单中心', icon: '▤', to: '/work-orders' },
    { id: 'observing', label: '观察跟踪', icon: '◉', to: '/events?status=OBSERVING' },
  ] },
  { id: 'knowledge', label: '知识资产', icon: '⌘', items: [
    { id: 'knowledge-candidates', label: '知识候选', icon: '◇', to: '/knowledge-candidates' },
    { id: 'cases', label: '案例复盘', icon: '◈', to: '/cases' },
    { id: 'sops', label: 'SOP 中心', icon: '≡', to: '/sops' },
    { id: 'knowledge-search', label: '智能检索', icon: '⌕', to: '/knowledge-search' },
  ] },
  { id: 'system', label: '系统管理', icon: '⚙', items: [
    { id: 'business-categories', label: '业务分类', icon: '▧', to: '/admin/business-categories' },
    { id: 'department-routing', label: '部门路由', icon: '↗', to: '/admin/department-routing' },
    { id: 'rule-configuration', label: '规则配置', icon: '⚙', to: '/admin/rules' },
    { id: 'audit-logs', label: '审计日志', icon: '◷', to: '/admin/audit-logs' },
  ] },
];

type StorageLike = Pick<Storage, 'getItem' | 'setItem'>;

function storageOrNull(storage?: StorageLike | null) {
  if (storage !== undefined) return storage;
  return typeof window === 'undefined' ? null : window.localStorage;
}

export function loadExpandedNavigationGroups(storage?: StorageLike | null): ExpandedNavigationGroups {
  const target = storageOrNull(storage);
  if (!target) return { ...defaultExpandedNavigationGroups };
  try {
    const parsed = JSON.parse(target.getItem(NAVIGATION_EXPANDED_STORAGE_KEY) ?? '{}') as Partial<ExpandedNavigationGroups>;
    return Object.fromEntries(Object.keys(defaultExpandedNavigationGroups).map((key) => [key, typeof parsed[key as NavigationGroupId] === 'boolean' ? parsed[key as NavigationGroupId] : defaultExpandedNavigationGroups[key as NavigationGroupId]])) as ExpandedNavigationGroups;
  } catch {
    return { ...defaultExpandedNavigationGroups };
  }
}

export function saveExpandedNavigationGroups(groups: ExpandedNavigationGroups, storage?: StorageLike | null) {
  const target = storageOrNull(storage);
  if (!target) return;
  target.setItem(NAVIGATION_EXPANDED_STORAGE_KEY, JSON.stringify(groups));
}

export function navigationGroupForLocation({ pathname, search }: NavigationLocation): NavigationGroupId {
  if (pathname.startsWith('/reports/daily')) return 'monitoring';
  if (pathname.startsWith('/work-orders') || pathname.startsWith('/handling-plan-drafts')) return 'handling';
  if (pathname.startsWith('/knowledge') || pathname.startsWith('/cases') || pathname.startsWith('/sops')) return 'knowledge';
  if (pathname.startsWith('/opinions')) return 'monitoring';
  if (pathname.startsWith('/events')) return new URLSearchParams(search).get('status') === 'OBSERVING' ? 'handling' : 'monitoring';
  return 'monitoring';
}

export function selectedNavigationItem({ pathname, search }: NavigationLocation) {
  if (pathname.startsWith('/reports/daily')) return 'daily-reports';
  const status = new URLSearchParams(search).get('status');
  if (pathname === '/dashboard') return 'dashboard';
  if (pathname === '/events') return status === 'REVIEW' ? 'review' : status === 'OBSERVING' ? 'observing' : 'events';
  if (pathname.startsWith('/events/')) return 'events';
  if (pathname.startsWith('/opinions/')) return 'events';
  if (pathname.startsWith('/work-orders') || pathname.startsWith('/handling-plan-drafts')) return 'work-orders';
  if (pathname.startsWith('/knowledge-candidates')) return 'knowledge-candidates';
  if (pathname.startsWith('/cases')) return 'cases';
  if (pathname.startsWith('/sops')) return 'sops';
  if (pathname.startsWith('/knowledge-search')) return 'knowledge-search';
  return undefined;
}

export function ensureCurrentNavigationGroupExpanded(groups: ExpandedNavigationGroups, location: NavigationLocation): ExpandedNavigationGroups {
  const currentGroup = navigationGroupForLocation(location);
  return groups[currentGroup] ? groups : { ...groups, [currentGroup]: true };
}

export function pageMetaForLocation({ pathname, search }: NavigationLocation) {
  if (pathname.startsWith('/reports/daily')) return { section: '管理驾驶舱', title: '舆情风险日报' };
  const status = new URLSearchParams(search).get('status');
  if (pathname.startsWith('/handling-plan-drafts')) return { section: '协同处置', title: '工单处理草稿' };
  if (pathname.startsWith('/work-orders')) return { section: '协同处置', title: pathname === '/work-orders' ? '工单处理队列' : '工单详情' };
  if (pathname.startsWith('/opinions')) return { section: '舆情事件', title: '舆情详情' };
  if (pathname.startsWith('/events')) {
    if (status === 'REVIEW') return { section: '人工复核', title: pathname === '/events' ? '人工复核' : '事件详情' };
    if (status === 'OBSERVING') return { section: '观察跟踪', title: pathname === '/events' ? '观察跟踪' : '事件详情' };
    return { section: '舆情事件', title: pathname === '/events' ? '舆情事件' : '事件详情' };
  }
  if (pathname.startsWith('/knowledge-candidates')) return { section: '知识资产', title: '知识候选' };
  if (pathname.startsWith('/cases')) return { section: '知识资产', title: '案例复盘' };
  if (pathname.startsWith('/sops')) return { section: '知识资产', title: 'SOP 中心' };
  if (pathname.startsWith('/knowledge-search')) return { section: '知识资产', title: '智能检索' };
  return { section: '态势总览', title: '舆情风险总览' };
}
