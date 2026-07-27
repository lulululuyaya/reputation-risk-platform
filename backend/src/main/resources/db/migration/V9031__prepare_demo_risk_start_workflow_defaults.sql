-- Prepare the controlled EVT-000SMX3R5ZM01 demo workflow. This migration only
-- adds demo configuration data; operational records remain created through the
-- audited workflow APIs.

UPDATE demo_issue_route_mapping
SET assist_departments_json = JSON_ARRAY('CUSTOMER_SERVICE')
WHERE issue_code = 'INSTALLMENT_PRODUCT'
  AND primary_department_code = 'CUSTOMER_OPERATIONS'
  AND source = 'DEMO_BASELINE';

INSERT INTO demo_event_workflow_default
    (id, event_code, issue_code, default_work_order_title, default_handling_requirement, source)
VALUES
    (75090000000000202, 'EVT-000SMX3R5ZM01', 'INSTALLMENT_PRODUCT',
     '核查信用卡分期费率说明及提前结清费用争议，并落实统一解释口径',
     '请在 1 个工作日内完成以下事项：1. 核验分期页面、账单展示和提前结清规则的现行文案及生效范围；2. 比对客服知识库与一线解释口径，确认是否存在表述差异；3. 对涉及的咨询/投诉样本完成分类核查，形成需补充说明或修订的清单；4. 输出统一客户解释要点、页面/话术优化建议及责任人、预计完成时间；5. 将核查结论和留痕材料回填工单。对外回复、费用调整或规则变更须另行履行审批，不得由本工单自动执行。',
     'DEMO_BASELINE')
ON DUPLICATE KEY UPDATE
    issue_code = VALUES(issue_code),
    default_work_order_title = VALUES(default_work_order_title),
    default_handling_requirement = VALUES(default_handling_requirement),
    source = VALUES(source);
