-- A controlled local-demo starting point.  It intentionally has no review,
-- routing, work order, feedback or knowledge candidate.  Two contents describe
-- the separate early-settlement issue so the split demonstration is meaningful.
SET @demo_event_id = 902600000000001;

INSERT INTO public_opinion_event
    (id, event_code, event_title, event_summary, business_topic_code, issue_code,
     current_risk_level, potential_risk_level, priority_code, status_code,
     event_start_at, event_end_at, version, is_simulated, data_version)
VALUES
    (@demo_event_id, 'EVT-DEMO-RISK-START-001', '分期费率说明争议伴随提前结清费用疑问',
     '多平台出现用户对信用卡分期费率说明、账单展示与提前结清费用理解差异的讨论。当前传播规模有限，但投诉表述逐渐聚焦；若解释口径不一致或出现集中转发，可能升级为高风险服务争议。',
     '分期手续费', 'ISSUE_05', 'LOW', 'HIGH', 'HIGH', 'NEW',
     '2026-07-24 09:00:00.000', NULL, 1, 1, 'SUNFLOWER_DEMO_RISK_START_V1');

INSERT INTO raw_public_opinion
    (id, public_id, platform_id, publisher_id, source_content_id, content_type_code,
     title, content_text, cleaned_text, source_url, media_type_code, media_resources,
     published_at, collected_at, raw_payload, is_simulated, data_version)
SELECT item.id, item.public_id, platform.id, NULL, item.source_content_id, item.content_type_code,
       item.title, item.content_text, item.content_text, item.source_url, 'TEXT', NULL,
       item.published_at, item.published_at, JSON_OBJECT('demoScenario', 'RISK_START_V1'), 1, 'SUNFLOWER_DEMO_RISK_START_V1'
FROM (
    SELECT 902600000000101 id, 'OPN-DEMO-RISK-001' public_id, 'HEIMAO' platform_code, 'DEMO-RISK-001' source_content_id, 'COMPLAINT_RECORD' content_type_code, '分期页面费用说明难以理解' title, '办理分期时页面突出月费率，但总费用和各期服务费的说明不够清晰，希望获得统一解释。' content_text, 'https://demo.example/opinion/001' source_url, '2026-07-24 09:00:00.000' published_at
    UNION ALL SELECT 902600000000102, 'OPN-DEMO-RISK-002', 'XIAOHONGSHU', 'DEMO-RISK-002', 'USER_POST', '账单分期金额与宣传页理解不一致', '账单里的分期金额和宣传页看到的说法不太一致，不清楚费用由哪些部分组成。', 'https://demo.example/opinion/002', '2026-07-24 10:15:00.000'
    UNION ALL SELECT 902600000000103, 'OPN-DEMO-RISK-003', 'WEIBO', 'DEMO-RISK-003', 'GENERAL_DISCUSSION', '分期费率口径需要更明确', '讨论中有人希望明确年化、期数和服务费的展示口径，避免用户只按月费率理解总成本。', 'https://demo.example/opinion/003', '2026-07-24 11:30:00.000'
    UNION ALL SELECT 902600000000104, 'OPN-DEMO-RISK-004', 'ZHIHU', 'DEMO-RISK-004', 'QUESTION_ANSWER', '客服解释差异会放大分期争议', '不同渠道得到的解释不一致时，用户容易认为分期费用说明存在差异，建议统一解释和留痕。', 'https://demo.example/opinion/004', '2026-07-24 12:20:00.000'
    UNION ALL SELECT 902600000000105, 'OPN-DEMO-RISK-005', 'NATION_12315', 'DEMO-RISK-005', 'COMPLAINT_RECORD', '提前结清后费用争议', '用户反映提前结清分期后仍对剩余费用存在疑问，希望单独说明提前结清规则与费用计算方式。', 'https://demo.example/opinion/005', '2026-07-24 13:10:00.000'
    UNION ALL SELECT 902600000000106, 'OPN-DEMO-RISK-006', 'HEIMAO', 'DEMO-RISK-006', 'COMPLAINT_RECORD', '提前结清规则需要独立解释', '本次争议重点是提前结清后的费用计算，不是办理分期时的费率展示，应作为独立问题处理。', 'https://demo.example/opinion/006', '2026-07-24 14:05:00.000'
) item JOIN source_platform platform ON platform.platform_code = item.platform_code;

INSERT INTO event_content_relation
    (id, public_id, event_id, content_id, relation_type_code, is_primary, relation_confidence,
     related_at, is_simulated, data_version)
SELECT 902600000000201 + opinion.id - 902600000000101,
       CONCAT('ECR-DEMO-RISK-00', opinion.id - 902600000000100), @demo_event_id, opinion.id,
       'PRIMARY_CONTENT', 1, 0.9500, opinion.published_at, 1, 'SUNFLOWER_DEMO_RISK_START_V1'
FROM raw_public_opinion opinion
WHERE opinion.id BETWEEN 902600000000101 AND 902600000000106;
