# 本地 Spring Security + JWT 认证

当前本地原型使用 Spring Security 的无状态 Resource Server：`Authorization: Bearer <accessToken>` 由 `JwtDecoder` 校验 HS256 签名、`exp`、`nbf`、`iss` 和 `aud`，再将数据库中重新加载且仍启用的本地用户写入 `SecurityContext`。因此禁用账号、撤销角色或调整部门范围会在下一次请求立即生效；不会继续相信旧 Token 中的角色或部门声明。

登录接口仍为 `POST /api/v1/auth/login`，请求和响应保持兼容。账号密码由 `AuthenticationManager` 和兼容现有 `PBKDF2_SHA256` 存储格式的 `LocalAuthenticationProvider` 校验，成功后由 `LocalJwtService` 签发 Token。

Token Claims：`sub`（用户 ID）、`login`、`roles`、`departmentCodes`、`iss`、`aud`、`iat`、`exp`、`jti`。业务角色被映射为 `ROLE_OPINION_ANALYST` 等 Spring Security Authority；未知角色不会转为 Authority。

配置仅在 `local` Profile 生效：

```yaml
local-auth:
  jwt-secret: ${LOCAL_AUTH_JWT_SECRET}
  jwt-issuer: reputation-risk-platform-local
  jwt-audience: reputation-risk-platform-api
  token-ttl: PT8H
```

`mock-local` 明确使用宽松的仅演示安全链，不能用于真实环境。非 `local` 环境没有本地账号或本地签发器；接入银行统一 OAuth 2.0/OIDC 时，应替换 `localJwtDecoder` 为 `issuer-uri` 或 JWK Set Decoder，并移除本地 `AuthenticationManager` 与 `LocalJwtService`。

请求层要求 `/api/v1/**` 已认证，登录和演示账号接口以及 OPTIONS 预检公开。401 和 403 均返回既有 JSON 错误信封。`LocalAuthContext` 是兼容门面，但只从 `SecurityContextHolder` 读取身份。`LocalAuthorizationPolicy` 继续执行事件/工单的部门与资源范围检查，并由关键事件/工单方法的 `@PreAuthorize` 调用。

运行安全契约测试：

```bash
cd backend
./mvnw test -Dtest=LocalAuthenticationTest,SpringSecurityJwtContractTest
```

这仍是本地认证原型，不表示已达到银行生产安全等级。生产化前必须从受管密钥服务提供强随机密钥、启用密钥轮换与 Token 吊销/会话审计，并接入银行身份提供方。
