import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { notificationsApi, type NotificationFilter, type NotificationItem } from '../api/notifications';
import { notificationReadStatusLabel } from '../ui/labels';

export function NotificationBell() {
  const navigate = useNavigate();
  const [open, setOpen] = useState(false); const [filter, setFilter] = useState<NotificationFilter>('ALL');
  const [count, setCount] = useState<number>(); const [items, setItems] = useState<NotificationItem[]>(); const [error, setError] = useState<string>();
  const refresh = useCallback(async () => { try { const result = await notificationsApi.unreadCount(); setCount(result.unreadCount); setError(undefined); } catch (reason) { setCount(undefined); setError(reason instanceof Error ? reason.message : '消息暂不可用'); } }, []);
  const loadRecent = useCallback(async () => { try { setItems(await notificationsApi.recent(8)); setError(undefined); } catch (reason) { setError(reason instanceof Error ? reason.message : '消息暂不可用'); } }, []);
  useEffect(() => { void refresh(); const timer = window.setInterval(() => void refresh(), 60_000); const focus = () => void refresh(); window.addEventListener('focus', focus); return () => { window.clearInterval(timer); window.removeEventListener('focus', focus); }; }, [refresh]);
  useEffect(() => { if (open) void loadRecent(); }, [open, loadRecent]);
  const openPanel = () => { setOpen(value => !value); };
  const markReadAndGo = async (item: NotificationItem) => { try { await notificationsApi.read(item.notification_code); setCount(value => Math.max(0, (value ?? 1) - (item.read_status === 'UNREAD' ? 1 : 0))); } finally { setOpen(false); navigate(item.target_route); } };
  const markAll = async () => { await notificationsApi.readAll(); setCount(0); setItems(value => value?.map(item => ({ ...item, read_status: 'READ' })) ?? value); };
  const visible = items?.filter(item => filter === 'ALL' || item.read_status === filter) ?? [];
  return <div className="notification-entry"><button className="top-icon-button notification-trigger" type="button" title="消息" aria-label="消息" aria-expanded={open} onClick={openPanel}><span className="notification-bell" aria-hidden="true">🔔</span><em>消息</em>{count !== undefined && count > 0 && <b className="notification-count">{count > 99 ? '99+' : count}</b>}</button>
    {open && <div className="notification-popover" role="dialog" aria-label="消息"><div className="notification-popover-head"><strong>消息</strong><button type="button" className="notification-close" onClick={() => setOpen(false)} aria-label="关闭">×</button></div><div className="notification-tabs"><button type="button" className={filter === 'ALL' ? 'active' : ''} onClick={() => setFilter('ALL')}>全部</button><button type="button" className={filter === 'UNREAD' ? 'active' : ''} onClick={() => setFilter('UNREAD')}>{notificationReadStatusLabel('UNREAD')}</button></div>{error ? <p className="muted">{error}</p> : !visible.length ? <p className="notification-empty">暂无消息</p> : <ul className="notification-list">{visible.map(item => <li key={item.notification_code} className={item.read_status === 'UNREAD' ? 'unread' : ''}><button type="button" onClick={() => void markReadAndGo(item)}><span className="notification-dot" aria-hidden="true" /><strong>{item.title}</strong><small>{item.content}</small><time>{new Date(item.created_at).toLocaleString('zh-CN')}</time></button></li>)}</ul>}<div className="notification-popover-foot"><button type="button" className="text-button" onClick={() => void markAll()}>全部已读</button><button type="button" className="text-button" onClick={() => { setOpen(false); navigate('/notifications'); }}>查看全部消息</button></div></div>}
  </div>;
}
