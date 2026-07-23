import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { opinionsApi, type OpinionDetail } from '../api/opinions';
import { LoadError, Loading } from '../components/AsyncState';
import { RiskTag } from '../components/StatusTag';
import { codeLabel, departmentLabel, issueDisplayLabel, platformLabel } from '../ui/labels';

export function OpinionDetailPage() {
  const { opinionId = '' } = useParams();
  const [detail, setDetail] = useState<OpinionDetail>();
  const [error, setError] = useState<string>();
  const load = useCallback(async () => {
    try {
      setDetail(await opinionsApi.get(opinionId));
      setError(undefined);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '加载失败');
    }
  }, [opinionId]);
  useEffect(() => { setDetail(undefined); void load(); }, [load]);
  if (error && !detail) return <main><LoadError message={error} onRetry={() => void load()} /></main>;
  if (!detail) return <main><Loading /></main>;

  return <main>
    <Link className="back-link" to={detail.event?.eventId ? `/events/${detail.event.eventId}` : '/events'}>← 返回事件详情</Link>
    <div className="page-heading"><div><p className="eyebrow">{detail.contentId}</p><h1>{detail.title ?? '舆情内容详情'}</h1><p className="muted">{platformLabel(detail.platformCode)} · {formatTime(detail.publishedAt)}</p></div><button className="secondary-button" onClick={() => void load()}>更新舆情详情</button></div>
    <section className="panel"><h2>原始舆情</h2><p className="opinion-fulltext">{detail.contentText}</p>{detail.sourceUrl && <p><a href={detail.sourceUrl} target="_blank" rel="noreferrer">查看来源链接</a></p>}<div className="detail-meta"><span>平台：{detail.platformName ?? platformLabel(detail.platformCode)}</span><span>发布者：{detail.publisherName ?? '暂无数据'}</span><span>粉丝数：{numberText(detail.followerCount)}</span><span>认证：{detail.publisherVerified ? '已认证' : '未认证 / 暂无'}</span></div></section>
    <section className="two-column"><article className="panel"><h2>互动指标</h2><div className="detail-meta"><span>点赞：{numberText(detail.likeCount)}</span><span>收藏：{numberText(detail.favoriteCount)}</span><span>评论：{numberText(detail.commentCount)}</span><span>分享：{numberText(detail.shareCount)}</span></div>{detail.latestMetric && <p className="muted">最新快照：{formatTime(detail.latestMetric.snapshotAt)} · 浏览 {numberText(detail.latestMetric.viewCount)} · 转发 {numberText(detail.latestMetric.repostCount)}</p>}</article><article className="panel"><h2>分类与风险</h2><p>业务类型：{detail.businessCategoryName ?? detail.businessCategoryCode ?? '待确认'}</p><p>业务问题：{issueDisplayLabel(detail.machineAnalysis?.issueCode ?? null)}</p><p>当前 / 潜在风险：{riskPair(detail.currentRiskLevel, detail.potentialRiskLevel)}</p><p>处理部门：{detail.primaryDepartmentName ?? departmentLabel(detail.primaryDepartmentCode ?? '')}</p></article></section>
    <section className="panel"><h2>机器研判</h2>{detail.machineAnalysis ? <div className="detail-meta"><span>状态：{codeLabel(detail.machineAnalysis.analysisStatus)}</span><span>相关性：{codeLabel(detail.machineAnalysis.relevanceCode ?? '')}</span><span>情绪：{codeLabel(detail.machineAnalysis.sentimentCode ?? '')}</span><span>置信度：{detail.machineAnalysis.confidence ?? '暂无数据'}</span><span>模型：{detail.machineAnalysis.modelName ?? '暂无数据'}</span><span>分析时间：{detail.machineAnalysis.analyzedAt ? formatTime(detail.machineAnalysis.analyzedAt) : '暂无数据'}</span></div> : <p className="muted">暂无有效机器研判。</p>}</section>
    <section className="panel"><h2>关联事件</h2>{detail.event ? <p><Link to={`/events/${detail.event.eventId}`}>{detail.event.title}</Link><small>{detail.event.eventCode} · {codeLabel(detail.event.status)} · 当前 / 潜在风险：{riskPair(detail.event.currentRiskLevel, detail.event.potentialRiskLevel)}</small></p> : <p className="muted">该舆情暂未关联事件。</p>}</section>
    <section className="panel"><h2>评论</h2>{detail.comments.length ? <ul className="timeline">{detail.comments.map(comment => <li key={comment.commentId}><strong>{comment.publisherName ?? '匿名用户'}</strong><small>{comment.publishedAt ? formatTime(comment.publishedAt) : '暂无时间'} · 层级 {comment.level}</small><p>{comment.content}</p></li>)}</ul> : <p className="muted">暂无评论。</p>}</section>
  </main>;
}

const formatTime = (value: string) => new Date(value).toLocaleString('zh-CN');
const numberText = (value: number | null) => value ?? '暂无数据';
const riskPair = (current: OpinionDetail['currentRiskLevel'], potential: OpinionDetail['potentialRiskLevel']) => current && potential ? <><RiskTag level={current} /> / <RiskTag level={potential} /></> : '暂无数据';
