export function Loading() { return <div className="state-card">正在加载契约数据…</div>; }
export function LoadError({ message, onRetry }: { message: string; onRetry?: () => void }) { return <div className="state-card error"><h2>加载失败</h2><p>{message}</p>{onRetry && <button onClick={onRetry}>重试加载数据</button>}</div>; }
export function EmptyState({ message = '当前数据范围内暂无数据。' }: { message?: string }) { return <div className="state-card"><h2>暂无数据</h2><p>{message}</p></div>; }
export function NoResultsState() { return <div className="state-card"><h2>未找到匹配结果</h2><p>请调整筛选条件后重试。</p></div>; }
export function RefreshError({ message, onRetry }: { message: string; onRetry: () => void }) { return <div className="refresh-error">数据更新失败：{message}<button onClick={onRetry}>重试获取数据</button></div>; }
