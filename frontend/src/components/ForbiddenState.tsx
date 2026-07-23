export function ForbiddenState({ message = '当前身份无权访问该资源。' }: { message?: string }) { return <div className="state-card error"><h2>无访问权限</h2><p>{message}</p></div>; }
