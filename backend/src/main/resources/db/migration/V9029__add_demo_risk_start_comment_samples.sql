-- Detail pages show captured comment samples, while metric_snapshot keeps the
-- platform aggregate.  Add a small, traceable sample for each demo content.
INSERT INTO publisher_account
    (id, public_id, platform_id, source_account_id, display_name, publisher_type_code,
     verified, follower_count, profile_url, is_simulated, data_version)
SELECT item.id, item.public_id, platform.id, item.source_account_id, item.display_name,
       'USER', 0, item.follower_count, item.profile_url, 1, 'SUNFLOWER_DEMO_RISK_START_V1'
FROM (
    SELECT 902600000000401 id, 'PUB-000SMX3R5ZMCH' public_id, 'HEIMAO' platform_code,
           'DEMO-RISK-COMMENTER-001' source_account_id, '模拟持卡人·许女士' display_name, 87 follower_count, 'https://demo.example/commenter/001' profile_url
    UNION ALL SELECT 902600000000402, 'PUB-000SMX3R5ZMCJ', 'XIAOHONGSHU', 'DEMO-RISK-COMMENTER-002', '模拟用户·小安', 156, 'https://demo.example/commenter/002'
    UNION ALL SELECT 902600000000403, 'PUB-000SMX3R5ZMCK', 'WEIBO', 'DEMO-RISK-COMMENTER-003', '模拟用户·阿岚', 431, 'https://demo.example/commenter/003'
    UNION ALL SELECT 902600000000404, 'PUB-000SMX3R5ZMCM', 'ZHIHU', 'DEMO-RISK-COMMENTER-004', '模拟答主·李然', 205, 'https://demo.example/commenter/004'
    UNION ALL SELECT 902600000000405, 'PUB-000SMX3R5ZMCN', 'NATION_12315', 'DEMO-RISK-COMMENTER-005', '模拟反馈用户', 0, 'https://demo.example/commenter/005'
    UNION ALL SELECT 902600000000406, 'PUB-000SMX3R5ZMCP', 'HEIMAO', 'DEMO-RISK-COMMENTER-006', '模拟持卡人·周先生', 64, 'https://demo.example/commenter/006'
) item
JOIN source_platform platform ON platform.platform_code = item.platform_code;

INSERT INTO public_opinion_comment
    (id, public_id, platform_id, content_id, publisher_id, source_comment_id,
     parent_comment_id, root_comment_id, comment_level, comment_text, published_at,
     collected_at, is_simulated, data_version)
SELECT item.id, item.public_id, platform.id, content.id, publisher.id, item.source_comment_id,
       NULL, NULL, 1, item.comment_text, item.published_at, item.published_at, 1,
       'SUNFLOWER_DEMO_RISK_START_V1'
FROM (
    SELECT 902600000000411 id, 'CMT-000SMX3R5ZMCV' public_id, 'HEIMAO' platform_code, 'DEMO-RISK-001' content_source_id, 'DEMO-RISK-COMMENT-001' source_comment_id, '看到月费率时确实容易忽略总费用，最好把每期服务费和总成本放在同一处说明。' comment_text, '2026-07-21 10:20:00.000' published_at, 'DEMO-RISK-COMMENTER-001' commenter
    UNION ALL SELECT 902600000000412, 'CMT-000SMX3R5ZMCW', 'XIAOHONGSHU', 'DEMO-RISK-002', 'DEMO-RISK-COMMENT-002', '我也想知道账单金额和宣传页口径不同的原因，客服解释最好能有统一版本。', '2026-07-21 19:10:00.000', 'DEMO-RISK-COMMENTER-002'
    UNION ALL SELECT 902600000000413, 'CMT-000SMX3R5ZMCX', 'WEIBO', 'DEMO-RISK-003', 'DEMO-RISK-COMMENT-003', '年化、期数和服务费一起展示会更直观，用户才能判断实际成本。', '2026-07-22 11:20:00.000', 'DEMO-RISK-COMMENTER-003'
    UNION ALL SELECT 902600000000414, 'CMT-000SMX3R5ZMCY', 'ZHIHU', 'DEMO-RISK-004', 'DEMO-RISK-COMMENT-004', '不同渠道答案不一致会让人担心收费规则不透明，应当明确标准说明。', '2026-07-22 22:10:00.000', 'DEMO-RISK-COMMENTER-004'
    UNION ALL SELECT 902600000000415, 'CMT-000SMX3R5ZMCZ', 'NATION_12315', 'DEMO-RISK-005', 'DEMO-RISK-COMMENT-005', '提前结清时剩余费用如何计算需要提前写清楚，不能只在办理时说明。', '2026-07-23 14:10:00.000', 'DEMO-RISK-COMMENTER-005'
    UNION ALL SELECT 902600000000416, 'CMT-000SMX3R5ZMD0', 'HEIMAO', 'DEMO-RISK-006', 'DEMO-RISK-COMMENT-006', '提前结清和办理分期是两个问题，建议分别给出清晰的费用解释。', '2026-07-24 08:30:00.000', 'DEMO-RISK-COMMENTER-006'
) item
JOIN source_platform platform ON platform.platform_code = item.platform_code
JOIN raw_public_opinion content ON content.source_content_id = item.content_source_id
JOIN publisher_account publisher ON publisher.source_account_id = item.commenter
    AND publisher.data_version = 'SUNFLOWER_DEMO_RISK_START_V1';

INSERT INTO public_opinion_comment
    (id, public_id, platform_id, content_id, publisher_id, source_comment_id,
     parent_comment_id, root_comment_id, comment_level, comment_text, published_at,
     collected_at, is_simulated, data_version)
SELECT root.id + 6, item.public_id, root.platform_id, root.content_id, author.id,
       item.source_comment_id, root.id, root.id, 2, item.comment_text, item.published_at,
       item.published_at, 1, 'SUNFLOWER_DEMO_RISK_START_V1'
FROM (
    SELECT 'DEMO-RISK-COMMENT-001' root_source_comment_id, 'CMT-000SMX3R5ZMD1' public_id, 'DEMO-RISK-REPLY-001' source_comment_id, '是的，统一解释还能减少后续反复咨询。' comment_text, '2026-07-21 10:32:00.000' published_at, 'DEMO-RISK-PUBLISHER-001' author
    UNION ALL SELECT 'DEMO-RISK-COMMENT-002', 'CMT-000SMX3R5ZMD2', 'DEMO-RISK-REPLY-002', '希望能在账单里直接看到费用构成和查询入口。', '2026-07-21 19:22:00.000', 'DEMO-RISK-PUBLISHER-002'
    UNION ALL SELECT 'DEMO-RISK-COMMENT-003', 'CMT-000SMX3R5ZMD3', 'DEMO-RISK-REPLY-003', '同意，单独标出总成本会更容易比较。', '2026-07-22 11:31:00.000', 'DEMO-RISK-PUBLISHER-003'
    UNION ALL SELECT 'DEMO-RISK-COMMENT-004', 'CMT-000SMX3R5ZMD4', 'DEMO-RISK-REPLY-004', '统一口径和留痕都很重要。', '2026-07-22 22:22:00.000', 'DEMO-RISK-PUBLISHER-004'
    UNION ALL SELECT 'DEMO-RISK-COMMENT-005', 'CMT-000SMX3R5ZMD5', 'DEMO-RISK-REPLY-005', '费用规则应当在提前结清前再次明确提示。', '2026-07-23 14:22:00.000', 'DEMO-RISK-PUBLISHER-005'
    UNION ALL SELECT 'DEMO-RISK-COMMENT-006', 'CMT-000SMX3R5ZMD6', 'DEMO-RISK-REPLY-006', '分开说明后，用户会更容易理解。', '2026-07-24 08:42:00.000', 'DEMO-RISK-PUBLISHER-006'
) item
JOIN public_opinion_comment root ON root.source_comment_id = item.root_source_comment_id
JOIN publisher_account author ON author.source_account_id = item.author
    AND author.data_version = 'SUNFLOWER_DEMO_RISK_START_V1';
