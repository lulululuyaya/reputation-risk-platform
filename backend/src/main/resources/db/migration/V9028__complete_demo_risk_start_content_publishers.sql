-- Complete the controlled risk-escalation demo contents without changing the
-- original V9026 migration.  The public ids follow the application-wide
-- PublicIdCodec contract, and all publishers remain clearly simulated.
INSERT INTO publisher_account
    (id, public_id, platform_id, source_account_id, display_name, publisher_type_code,
     verified, follower_count, profile_url, is_simulated, data_version)
SELECT item.id, item.public_id, platform.id, item.source_account_id, item.display_name,
       item.publisher_type_code, item.verified, item.follower_count, item.profile_url,
       1, 'SUNFLOWER_DEMO_RISK_START_V1'
FROM (
    SELECT 902600000000111 id, 'PUB-000SMX3R5ZM3F' public_id, 'HEIMAO' platform_code,
           'DEMO-RISK-PUBLISHER-001' source_account_id, '模拟投诉用户·林女士' display_name,
           'USER' publisher_type_code, 0 verified, 126 follower_count,
           'https://demo.example/publisher/001' profile_url
    UNION ALL SELECT 902600000000112, 'PUB-000SMX3R5ZM3G', 'XIAOHONGSHU',
           'DEMO-RISK-PUBLISHER-002', '模拟消费记录·小周', 'USER', 0, 348,
           'https://demo.example/publisher/002'
    UNION ALL SELECT 902600000000113, 'PUB-000SMX3R5ZM3H', 'WEIBO',
           'DEMO-RISK-PUBLISHER-003', '模拟持卡人观察', 'SELF_MEDIA_AUTHOR', 0, 1860,
           'https://demo.example/publisher/003'
    UNION ALL SELECT 902600000000114, 'PUB-000SMX3R5ZM3J', 'ZHIHU',
           'DEMO-RISK-PUBLISHER-004', '模拟金融问答用户', 'USER', 0, 72,
           'https://demo.example/publisher/004'
    UNION ALL SELECT 902600000000115, 'PUB-000SMX3R5ZM3K', 'NATION_12315',
           'DEMO-RISK-PUBLISHER-005', '模拟投诉登记用户', 'USER', 0, 0,
           'https://demo.example/publisher/005'
    UNION ALL SELECT 902600000000116, 'PUB-000SMX3R5ZM3M', 'HEIMAO',
           'DEMO-RISK-PUBLISHER-006', '模拟投诉用户·陈先生', 'USER', 0, 214,
           'https://demo.example/publisher/006'
) item
JOIN source_platform platform ON platform.platform_code = item.platform_code
ON DUPLICATE KEY UPDATE
    display_name = VALUES(display_name), publisher_type_code = VALUES(publisher_type_code),
    verified = VALUES(verified), follower_count = VALUES(follower_count), profile_url = VALUES(profile_url),
    is_simulated = VALUES(is_simulated), data_version = VALUES(data_version), updated_at = CURRENT_TIMESTAMP(3);

UPDATE raw_public_opinion opinion
JOIN publisher_account publisher
  ON publisher.source_account_id = CONCAT('DEMO-RISK-PUBLISHER-00', opinion.id - 902600000000100)
 AND publisher.data_version = 'SUNFLOWER_DEMO_RISK_START_V1'
SET opinion.publisher_id = publisher.id,
    opinion.public_id = CASE opinion.id
        WHEN 902600000000101 THEN 'OPN-000SMX3R5ZM35'
        WHEN 902600000000102 THEN 'OPN-000SMX3R5ZM36'
        WHEN 902600000000103 THEN 'OPN-000SMX3R5ZM37'
        WHEN 902600000000104 THEN 'OPN-000SMX3R5ZM38'
        WHEN 902600000000105 THEN 'OPN-000SMX3R5ZM39'
        WHEN 902600000000106 THEN 'OPN-000SMX3R5ZM3A'
    END
WHERE opinion.id BETWEEN 902600000000101 AND 902600000000106
  AND opinion.is_simulated = 1
  AND opinion.data_version = 'SUNFLOWER_DEMO_RISK_START_V1';
