import { useCallback, useEffect, useMemo, useState } from 'react';
import { eventsApi, type EventTrendPrediction, type EventTrendTimeline } from '../api/events';
import { isNotFound } from '../api/client';
import { EChart } from './EChart';

export const trendDirectionLabel: Record<EventTrendPrediction['trendDirection'], string> = {
  RAPID_RISING: '快速上升', SLOW_RISING: '缓慢上升', STABLE: '平稳', DECREASING: '下降',
  REBOUNDING: '重新发酵', INSUFFICIENT_DATA: '数据不足',
};
const formatTime = (value: string | null) => value ? new Date(value).toLocaleString('zh-CN', { hour12: false }) : '暂无数据';
const percent = (value: number) => `${Math.round(value * 100)}%`;

export function EventTrendPredictionPanel({ eventCode }: { eventCode: string }) {
  const [timeline, setTimeline] = useState<EventTrendTimeline>();
  const [prediction, setPrediction] = useState<EventTrendPrediction>();
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const load = useCallback(async () => {
    try {
      const nextTimeline = await eventsApi.trendTimeline(eventCode);
      let nextPrediction: EventTrendPrediction | undefined;
      try {
        nextPrediction = await eventsApi.latestPrediction(eventCode);
      } catch (reason) {
        if (!isNotFound(reason)) throw reason;
      }
      setTimeline(nextTimeline); setPrediction(nextPrediction); setError(undefined);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '趋势数据加载失败');
    }
  }, [eventCode]);
  useEffect(() => { void load(); }, [load]);
  const recalculate = useCallback(async () => {
    setBusy(true);
    try {
      await eventsApi.recalculatePrediction(eventCode);
      await load();
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '重新计算失败');
    } finally {
      setBusy(false);
    }
  }, [eventCode, load]);

  const option = useMemo(() => ({
    animation: false,
    tooltip: { trigger: 'axis' as const },
    legend: { data: ['点赞', '评论', '转发', '浏览'] },
    grid: { left: 58, right: 58, top: 48, bottom: 48 },
    xAxis: { type: 'category' as const, data: timeline?.points.map((point) => formatTime(point.time)) ?? [], axisLabel: { hideOverlap: true } },
    yAxis: [{ type: 'value' as const, name: '互动数' }, { type: 'value' as const, name: '浏览量' }],
    series: [
      { name: '点赞', type: 'line' as const, smooth: true, showSymbol: false, data: timeline?.points.map((point) => point.likeCount) ?? [] },
      { name: '评论', type: 'line' as const, smooth: true, showSymbol: false, data: timeline?.points.map((point) => point.commentCount) ?? [] },
      { name: '转发', type: 'line' as const, smooth: true, showSymbol: false, data: timeline?.points.map((point) => point.shareCount) ?? [] },
      { name: '浏览', type: 'line' as const, yAxisIndex: 1, smooth: true, showSymbol: false, data: timeline?.points.map((point) => point.viewCount) ?? [] },
    ],
  }), [timeline]);

  if (error) return <section className="panel" aria-label="传播趋势与烈度预测"><h2>传播趋势与烈度预测</h2><p className="form-message">{error}</p><button className="secondary-button" onClick={() => void load()}>重试</button></section>;
  if (!timeline) return <section className="panel" aria-label="传播趋势与烈度预测"><h2>传播趋势与烈度预测</h2><p className="muted">正在加载时间序列…</p></section>;
  if (!prediction) return <section className="panel trend-prediction-panel" aria-label="传播趋势与烈度预测">
    <div className="section-heading"><div><p className="eyebrow">时间序列</p><h2>传播趋势与烈度预测</h2><p className="muted">数据更新于：{formatTime(timeline.lastUpdatedAt)}</p></div><button className="secondary-button" disabled={busy} onClick={() => void recalculate()}>{busy ? '正在计算…' : '重新计算'}</button></div>
    {timeline.points.length > 0 ? <div role="img" aria-label="点赞、评论、转发和浏览量时间序列"><EChart option={option} /></div> : <p className="muted">暂无可展示的互动指标时间点。</p>}
    <p className="ai-assessment-notice">当前尚未生成烈度预测。可点击“重新计算”，系统将基于已有互动指标生成结果。</p>
  </section>;
  const insufficient = prediction.trendDirection === 'INSUFFICIENT_DATA';
  return <section className="panel trend-prediction-panel" aria-label="传播趋势与烈度预测">
    <div className="section-heading"><div><p className="eyebrow">时间序列</p><h2>传播趋势与烈度预测</h2><p className="muted">数据更新于：{formatTime(timeline.lastUpdatedAt)}</p></div><button className="secondary-button" disabled={busy} onClick={() => void recalculate()}>{busy ? '正在计算…' : '重新计算'}</button></div>
    {timeline.points.length > 0 ? <div role="img" aria-label="点赞、评论、转发和浏览量时间序列"><EChart option={option} /></div> : <p className="muted">暂无可展示的互动指标时间点。</p>}
    <div className="trend-prediction-summary">
      <article><small>当前趋势</small><strong>{trendDirectionLabel[prediction.trendDirection]}</strong></article>
      <article><small>未来 {prediction.predictionWindowHours} 小时发酵概率</small><strong>{insufficient || prediction.escalationProbability == null ? '暂不输出' : percent(prediction.escalationProbability)}</strong></article>
      <article><small>预测置信度</small><strong>{percent(prediction.predictionConfidence)}</strong></article>
      <article><small>数据完整度</small><strong>{percent(prediction.dataCompleteness)}</strong></article>
    </div>
    <div className="detail-meta"><span>数据范围：{formatTime(prediction.dataStartTime)} 至 {formatTime(prediction.dataEndTime)}</span><span>有效时间点：{prediction.snapshotCount}</span><span>预测时间：{formatTime(prediction.predictionTime)}</span><span>规则版本：{prediction.ruleVersion}</span></div>
    {prediction.insufficientDataReason ? <p className="ai-assessment-notice">{prediction.insufficientDataReason}</p> : <div><h3>主要预测原因</h3><ul>{prediction.predictedReasons.map((reason) => <li key={reason}>{reason}</li>)}</ul></div>}
  </section>;
}
