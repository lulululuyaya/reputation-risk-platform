import { describe, expect, it } from 'vitest';
import { getMatchReasonLabel, getPriorityLabel, getRelationTypeLabel, normalizeBusinessTitle } from '../utils/businessTextDisplay';

describe('业务展示文本规范化', () => {
  it('映射优先级和关系类型', () => { expect(getPriorityLabel('PRIORITY')).toBe('优先处理'); expect(getPriorityLabel('URGENT')).toBe('紧急'); expect(getRelationTypeLabel('PRIMARY_CONTENT')).toBe('主要舆情内容'); });
  it('规范化演示标题和匹配原因', () => { expect(normalizeBusinessTitle('【Demo SOP】分期手续费说明争议处置')).toBe('【演示 SOP】分期手续费说明争议处置'); expect(normalizeBusinessTitle('SOP-02112AHCR0000')).toBe('SOP-02112AHCR0000'); expect(getMatchReasonLabel('issueCode 完全匹配')).toBe('业务问题编码完全匹配'); });
});
