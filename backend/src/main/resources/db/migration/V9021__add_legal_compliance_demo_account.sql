-- Additive local-demo identity. V9016 is historical and must not be edited.
INSERT INTO local_user_account (user_id, login_name, password_algorithm, password_salt, password_hash, display_name, primary_department_code, data_scope_code, enabled)
VALUES ('USR-LOCAL-LEGAL-001', 'legal.compliance', 'PBKDF2_SHA256',
        'c3VuZmxvd2VyLWxvY2FsLWF1dGgtc2FsdC0yMDI2',
        'OrqZRTvJf4YivkVMiKK3LYE2EI8UEbJZjXwvgSrglEU=',
        '何合规', 'OU-LEGAL-COMPLIANCE', 'DEPARTMENT_RELATED', 1)
ON DUPLICATE KEY UPDATE
    login_name=VALUES(login_name), password_algorithm=VALUES(password_algorithm), password_salt=VALUES(password_salt),
    password_hash=VALUES(password_hash), display_name=VALUES(display_name), primary_department_code=VALUES(primary_department_code),
    data_scope_code=VALUES(data_scope_code), enabled=VALUES(enabled);

INSERT IGNORE INTO local_user_role (user_id, role_code)
VALUES ('USR-LOCAL-LEGAL-001', 'LEGAL_COMPLIANCE');

INSERT IGNORE INTO local_user_scope_department (user_id, department_code)
VALUES ('USR-LOCAL-LEGAL-001', 'OU-LEGAL-COMPLIANCE');
