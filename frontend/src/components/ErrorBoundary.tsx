import { Component, type ErrorInfo, type ReactNode } from 'react';

interface ErrorBoundaryState {
  error: Error | undefined;
}

export class ErrorBoundary extends Component<{ children: ReactNode }, ErrorBoundaryState> {
  state: ErrorBoundaryState = { error: undefined };

  static getDerivedStateFromError(error: Error): ErrorBoundaryState {
    return { error };
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('页面渲染失败', error, info.componentStack);
  }

  render() {
    if (!this.state.error) return this.props.children;
    return <main><div className="state-card error"><h2>页面展示异常</h2><p>当前页面数据结构与前端展示预期不一致，已阻止空白页。</p><small>{this.state.error.message}</small><button type="button" onClick={() => window.location.reload()}>刷新页面</button></div></main>;
  }
}
