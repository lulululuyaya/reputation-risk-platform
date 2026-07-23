-- Local-development authentication only. These accounts are deliberately scoped
-- to the local database and are never used by mock-local imports or production.

-- MySQL DDL auto-commits.  Keep this local-only migration restartable when a
-- prior startup created one or more tables before Flyway could record success.
CREATE TABLE IF NOT EXISTS local_user_account (
    user_id VARCHAR(64) NOT NULL,
    login_name VARCHAR(128) NOT NULL,
    password_algorithm VARCHAR(32) NOT NULL,
    password_salt VARCHAR(128) NOT NULL,
    password_hash VARCHAR(256) NOT NULL,
    display_name VARCHAR(128) NOT NULL,
    primary_department_code VARCHAR(64) NULL,
    data_scope_code VARCHAR(32) NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (user_id),
    UNIQUE KEY uk_local_user_account_login_name (login_name),
    CONSTRAINT chk_local_user_account_algorithm CHECK (password_algorithm = 'PBKDF2_SHA256'),
    CONSTRAINT chk_local_user_account_scope CHECK (data_scope_code IN ('GLOBAL', 'DEPARTMENT_RELATED', 'OWN_DEPARTMENT', 'READ_ONLY')),
    CONSTRAINT chk_local_user_account_enabled CHECK (enabled IN (0, 1))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS local_user_role (
    user_id VARCHAR(64) NOT NULL,
    role_code VARCHAR(64) NOT NULL,
    PRIMARY KEY (user_id, role_code),
    CONSTRAINT chk_local_user_role_code CHECK (role_code IN (
        'OPINION_ANALYST', 'RISK_REVIEWER', 'CONSUMER_PROTECTION', 'BRAND_PR',
        'BUSINESS_HANDLER', 'LEGAL_COMPLIANCE', 'MANAGER', 'SYSTEM_ADMIN', 'TECHNICAL_READONLY'
    )),
    CONSTRAINT fk_local_user_role_account FOREIGN KEY (user_id) REFERENCES local_user_account (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS local_user_scope_department (
    user_id VARCHAR(64) NOT NULL,
    department_code VARCHAR(64) NOT NULL,
    PRIMARY KEY (user_id, department_code),
    CONSTRAINT fk_local_user_scope_account FOREIGN KEY (user_id) REFERENCES local_user_account (user_id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Every account below has the local-only initial password `Sunflower2026!`.
-- The stored value is PBKDF2-HMAC-SHA256 (210,000 rounds), not plaintext.
INSERT INTO local_user_account (user_id, login_name, password_algorithm, password_salt, password_hash, display_name, primary_department_code, data_scope_code, enabled) VALUES
    ('USR-LOCAL-OPINION-001', 'opinion.analyst', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '陈舆情', 'OPINION_PR', 'GLOBAL', 1),
    ('USR-LOCAL-REVIEW-001', 'risk.reviewer', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '林复核', 'TRADING_ASSET_RISK', 'GLOBAL', 1),
    ('USR-LOCAL-TRADING-001', 'trading.handler', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '赵交易', 'TRADING_ASSET_RISK', 'DEPARTMENT_RELATED', 1),
    ('USR-LOCAL-CREDIT-001', 'credit.handler', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '周信审', 'CREDIT_RISK', 'DEPARTMENT_RELATED', 1),
    ('USR-LOCAL-SERVICE-001', 'service.handler', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '钱客服', 'CUSTOMER_SERVICE', 'DEPARTMENT_RELATED', 1),
    ('USR-LOCAL-OPERATIONS-001', 'operations.handler', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '孙运营', 'OPERATIONS', 'DEPARTMENT_RELATED', 1),
    ('USR-LOCAL-DIVERSIFIED-001', 'diversified.handler', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '李营销', 'DIVERSIFIED_MARKETING', 'DEPARTMENT_RELATED', 1),
    ('USR-LOCAL-PROMOTION-001', 'promotion.handler', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '吴推广', 'MARKETING_PROMOTION', 'DEPARTMENT_RELATED', 1),
    ('USR-LOCAL-CUSTOMER-OPS-001', 'customer.operations', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '郑经营', 'CUSTOMER_OPERATIONS', 'DEPARTMENT_RELATED', 1),
    ('USR-LOCAL-PLANNING-001', 'planning.handler', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '王企划', 'MARKET_PLANNING', 'DEPARTMENT_RELATED', 1),
    ('USR-LOCAL-SUPERVISOR-001', 'management.supervisor', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '吴督办', NULL, 'GLOBAL', 1),
    ('USR-LOCAL-ADMIN-001', 'system.admin', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '系统管理员', NULL, 'READ_ONLY', 1),
    ('USR-LOCAL-READONLY-001', 'technical.readonly', 'PBKDF2_SHA256', 'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2', 'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=', '技术只读用户', NULL, 'READ_ONLY', 1)
ON DUPLICATE KEY UPDATE
    login_name = VALUES(login_name),
    password_algorithm = VALUES(password_algorithm),
    password_salt = VALUES(password_salt),
    password_hash = VALUES(password_hash),
    display_name = VALUES(display_name),
    primary_department_code = VALUES(primary_department_code),
    data_scope_code = VALUES(data_scope_code),
    enabled = VALUES(enabled);

INSERT IGNORE INTO local_user_role (user_id, role_code) VALUES
    ('USR-LOCAL-OPINION-001', 'OPINION_ANALYST'),
    ('USR-LOCAL-REVIEW-001', 'RISK_REVIEWER'),
    ('USR-LOCAL-TRADING-001', 'BUSINESS_HANDLER'),
    ('USR-LOCAL-CREDIT-001', 'BUSINESS_HANDLER'),
    ('USR-LOCAL-SERVICE-001', 'CONSUMER_PROTECTION'),
    ('USR-LOCAL-SERVICE-001', 'BUSINESS_HANDLER'),
    ('USR-LOCAL-OPERATIONS-001', 'BUSINESS_HANDLER'),
    ('USR-LOCAL-DIVERSIFIED-001', 'BUSINESS_HANDLER'),
    ('USR-LOCAL-PROMOTION-001', 'BRAND_PR'),
    ('USR-LOCAL-PROMOTION-001', 'BUSINESS_HANDLER'),
    ('USR-LOCAL-CUSTOMER-OPS-001', 'BUSINESS_HANDLER'),
    ('USR-LOCAL-PLANNING-001', 'BUSINESS_HANDLER'),
    ('USR-LOCAL-SUPERVISOR-001', 'MANAGER'),
    ('USR-LOCAL-ADMIN-001', 'SYSTEM_ADMIN'),
    ('USR-LOCAL-READONLY-001', 'TECHNICAL_READONLY');

INSERT IGNORE INTO local_user_scope_department (user_id, department_code) VALUES
    ('USR-LOCAL-TRADING-001', 'TRADING_ASSET_RISK'),
    ('USR-LOCAL-CREDIT-001', 'CREDIT_RISK'),
    ('USR-LOCAL-SERVICE-001', 'CUSTOMER_SERVICE'),
    ('USR-LOCAL-OPERATIONS-001', 'OPERATIONS'),
    ('USR-LOCAL-DIVERSIFIED-001', 'DIVERSIFIED_MARKETING'),
    ('USR-LOCAL-PROMOTION-001', 'MARKETING_PROMOTION'),
    ('USR-LOCAL-CUSTOMER-OPS-001', 'CUSTOMER_OPERATIONS'),
    ('USR-LOCAL-PLANNING-001', 'MARKET_PLANNING');
