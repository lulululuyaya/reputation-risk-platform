import { describe, expect, it } from 'vitest';
import { NAVIGATION_EXPANDED_STORAGE_KEY, defaultExpandedNavigationGroups, ensureCurrentNavigationGroupExpanded, loadExpandedNavigationGroups, navigationGroups, pageMetaForLocation, saveExpandedNavigationGroups, selectedNavigationItem } from '../ui/navigation';

class MemoryStorage {
  private readonly values = new Map<string, string>();
  getItem(key: string) { return this.values.get(key) ?? null; }
  setItem(key: string, value: string) { this.values.set(key, value); }
}

describe('左侧导航分组状态', () => {
  it('首次访问默认展开前三组，收起系统管理', () => {
    expect(loadExpandedNavigationGroups(null)).toEqual(defaultExpandedNavigationGroups);
  });

  it('恢复用户保存的独立展开状态', () => {
    const storage = new MemoryStorage();
    saveExpandedNavigationGroups({ monitoring: false, handling: true, knowledge: false, system: true }, storage);
    expect(storage.getItem(NAVIGATION_EXPANDED_STORAGE_KEY)).toBeTruthy();
    expect(loadExpandedNavigationGroups(storage)).toEqual({ monitoring: false, handling: true, knowledge: false, system: true });
  });

  it('当前页面所属分组始终自动展开', () => {
    expect(ensureCurrentNavigationGroupExpanded({ monitoring: false, handling: true, knowledge: false, system: false }, { pathname: '/knowledge-search', search: '' }))
      .toEqual({ monitoring: false, handling: true, knowledge: true, system: false });
  });
});

describe('导航路由高亮和页面标题', () => {
  it('区分普通事件、人工复核和观察跟踪', () => {
    expect(selectedNavigationItem({ pathname: '/events', search: '' })).toBe('events');
    expect(selectedNavigationItem({ pathname: '/events', search: '?status=REVIEW' })).toBe('review');
    expect(selectedNavigationItem({ pathname: '/events', search: '?status=OBSERVING' })).toBe('observing');
    expect(pageMetaForLocation({ pathname: '/events', search: '?status=REVIEW' }).title).toBe('人工复核');
    expect(pageMetaForLocation({ pathname: '/events', search: '?status=OBSERVING' }).title).toBe('观察跟踪');
    expect(pageMetaForLocation({ pathname: '/events', search: '' }).title).toBe('舆情事件');
  });

  it('工单处理草稿归属于协同处置和工单中心', () => {
    expect(selectedNavigationItem({ pathname: '/handling-plan-drafts/PLAN-0214DQDTR0000', search: '' })).toBe('work-orders');
    expect(pageMetaForLocation({ pathname: '/handling-plan-drafts/PLAN-0214DQDTR0000', search: '' })).toEqual({ section: '协同处置', title: '工单处理草稿' });
  });

  it('知识页面和已开放的四个系统管理入口均绑定正确路由', () => {
    const knowledge = navigationGroups.find((group) => group.id === 'knowledge')!;
    expect(knowledge.items.map((item) => item.to)).toEqual(['/knowledge-candidates', '/cases', '/sops', '/knowledge-search']);
    const system = navigationGroups.find((group) => group.id === 'system')!;
    expect(system.items.map((item) => item.to)).toEqual([
      '/admin/business-categories',
      '/admin/department-routing',
      '/admin/rules',
      '/admin/audit-logs',
    ]);
    expect(system.items.every((item) => item.planned !== true)).toBe(true);
  });
});
