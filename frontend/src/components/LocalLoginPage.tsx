import { useEffect, useState } from 'react';
import { localAuth, type DemoAccount } from '../api/local-auth';
import { useIdentity } from '../auth/IdentityProvider';

/** Local real-mode entry point. Account choice only fills loginName; the server still verifies the password and issues JWT. */
export function LocalLoginPage() {
  const { login } = useIdentity();
  const [accounts, setAccounts] = useState<DemoAccount[]>([]);
  const [loginName, setLoginName] = useState('opinion.analyst');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);

  useEffect(() => { void localAuth.demoAccounts().then(setAccounts).catch(() => setAccounts([])); }, []);
  const submit = async (event: React.FormEvent) => {
    event.preventDefault();
    if (!login) return;
    setBusy(true); setError(undefined);
    try { await login(loginName, password); }
    catch (reason) { setError(reason instanceof Error ? reason.message : '登录失败，请检查账户和口令。'); }
    finally { setBusy(false); }
  };

  return <main className="local-login-page"><section className="local-login-card">
    <div className="local-login-brand"><img src="/cmb-credit-card-center.svg" alt="招商银行信用卡中心" /><div><p>太阳花·舆情洞察与处置平台</p><small>本地真实接口登录</small></div></div>
    <h1>登录工作台</h1><p className="muted">选择本地演示账户后，系统将由后端验证并签发访问令牌；部门范围和操作权限以服务端返回为准。</p>
    <form onSubmit={(event) => void submit(event)} className="local-login-form">
      <label>演示账户<select value={loginName} onChange={(event) => setLoginName(event.target.value)}>{accounts.length ? accounts.map((account) => <option key={account.loginName} value={account.loginName}>{account.displayName} · {account.department?.name ?? account.roleNames.join('、')}</option>) : <option value={loginName}>{loginName}</option>}</select></label>
      <label>登录名<input value={loginName} onChange={(event) => setLoginName(event.target.value)} autoComplete="username" required /></label>
      <label>登录口令<input value={password} onChange={(event) => setPassword(event.target.value)} type="password" autoComplete="current-password" required autoFocus /></label>
      <p className="local-login-hint">本地初始口令：<code>Sunflower2026!</code></p>
      {error && <p className="form-message" role="alert">{error}</p>}
      <button type="submit" disabled={busy}>{busy ? '正在登录…' : '登录并进入平台'}</button>
    </form>
  </section></main>;
}
