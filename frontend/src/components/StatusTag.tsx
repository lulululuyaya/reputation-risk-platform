import type { EventStatusCode, RiskLevelCode, SlaStatusCode, WorkOrderStatusCode } from '../api/contract';
import { eventStatusLabel, riskLabel, slaStatusLabel, workOrderStatusLabel } from '../ui/labels';

export function RiskTag({ level }: { level: RiskLevelCode }) { return <span className={`tag risk-${level.toLowerCase()}`}>{riskLabel(level)}</span>; }
export function EventStatusTag({ status }: { status: EventStatusCode }) { return <span className="tag status-tag">{eventStatusLabel(status)}</span>; }
export function WorkOrderStatusTag({ status }: { status: WorkOrderStatusCode }) { return <span className="tag status-tag">{workOrderStatusLabel(status)}</span>; }
export function SlaStatusTag({ status }: { status: SlaStatusCode }) { return <span className={`tag sla-${status.toLowerCase()}`}>{slaStatusLabel(status)}</span>; }
