# Murphy 的个人工作站

前后端分离的个人工作站：**Vue 3 + Spring Boot 2.7 + MyBatis-Plus + MySQL 8 + Nginx**，全套 **Docker** 部署。

> 📘 需求与设计见 [`docs/MWS-SPEC-001-login-module.md`](docs/MWS-SPEC-001-login-module.md)（登录模块，v1.5.0）、[`docs/MWS-SPEC-002-admin-module.md`](docs/MWS-SPEC-002-admin-module.md)（管理端，v1.4.0）与 [`docs/MWS-SPEC-003-parallel-life.md`](docs/MWS-SPEC-003-parallel-life.md)（平行人生选择器与大模型 API，v1.7.0）。
> 视觉基准为 [`design/login.html`](design/login.html)（登录）与 [`design/settings.html`](design/settings.html)（管理端深空主题）。

## 线上地址

| 项目 | 值 |
|---|---|
| 访问地址 | `http://<your-server-ip>`（部署后替换） |
| 部署目录（服务器） | `/opt/murphy-workstation` |
| 默认管理员 | `admin`（密码由 `.env` 的 `ADMIN_PASSWORD` 设置） |
| 初始邀请码 | 首次启动时随机生成，见应用启动日志 |
| 数据库 | `murphy_workstation`（宿主机 MySQL 8） |

## 架构

```
浏览器
  │  :80
  ▼
[murphy-workstation-web]   nginx:1.27-alpine
  │                        静态文件 + /api 反向代理
  │  http://app:8080
  ▼
[murphy-workstation-api]   eclipse-temurin:8-jre
  │                        Spring Boot 2.7.18 + MyBatis-Plus 3.5.5
  │  jdbc:mysql://host.docker.internal:3306
  ▼
宿主机 MySQL 8.0.46（不在容器内，节省内存）
```

- 只有 `web` 对外暴露 80，`api` 仅在内部 bridge 网络可达。
- **构建在本地完成**：jar 由 Maven 打包，`dist` 由 Vite 构建，服务器只负责运行产物。
- 服务器仅 2 核 / 1.6 GB，故追加 2 GB swap，JVM 限制在 `-Xmx384m`。

## 目录结构

```
murphy-workstation/
├── docs/                     需求与设计文档
│   ├── MWS-SPEC-001-login-module.md
│   ├── MWS-SPEC-002-admin-module.md
│   └── MWS-SPEC-003-parallel-life.md
├── design/                   设计产物
│   ├── login.html            视觉基准原型（可交互）
│   ├── settings.html         管理端深空主题设计稿（可交互）
│   ├── desktop.html          1440×900 定尺寸预览
│   ├── mobile.html           390×844 定尺寸预览
│   └── screenshots/          评审与线上截图
├── backend/                  Spring Boot 2.7.18 / Java 8
│   ├── src/main/java/com/murphy/workstation/
│   │   ├── controller/       AuthController、UserController、InviteCodeController、WeatherController
│   │   ├── service/          UserService、RegisterService、InviteCodeService、WeatherService
│   │   ├── mapper/           UserMapper、InviteCodeMapper
│   │   ├── entity/           User、InviteCode
│   │   ├── security/         JwtUtil、AuthInterceptor、AdminInterceptor、WebConfig、RegisterRateLimiter
│   │   ├── config/           MybatisPlusConfig、AutoFillHandler、DataInitializer
│   │   ├── common/           ApiResponse、BizException、ErrorCode、GlobalExceptionHandler
│   │   └── dto/              请求/响应对象
│   └── src/main/resources/
│       ├── application.yml
│       └── schema.sql        表结构（sys_user、sys_invite_code）
└── frontend/                 Vue 3 + Vite 5 + Element Plus
    ├── src/views/           LoginView、Layout、SettingsLayout、WorkbenchView、Users、InviteCodes
    ├── src/components/login/ 登录模块 9 个组件
    ├── src/components/console/ 管理端组件（顶栏、页头、统计卡、邀请码弹窗）
    ├── src/composables/      useStarfield、useClock、usePaneHeight
    ├── src/styles/           tokens.css（设计令牌）、login-ui.css、console-ui.css（管理端深空主题）
    └── src/api/              http.js（带拦截器）、raw.js（裸实例）、auth.js
```

## 接口

| 方法 | 路径 | 说明 | 鉴权 |
|---|---|---|---|
| GET | `/api/health` | 健康检查 | 否 |
| POST | `/api/auth/login` | 登录，返回 JWT | 否 |
| POST | `/api/auth/register` | 注册（需邀请码） | 否 |
| GET | `/api/auth/me` | 当前登录用户 | 是 |
| GET | `/api/users?page=1&size=10&keyword=` | 用户分页 + 模糊查询 | ADMIN |
| POST | `/api/users` | 新建用户 | ADMIN |
| PUT | `/api/users/{id}` | 修改用户 | ADMIN |
| DELETE | `/api/users/{id}` | 删除用户 | ADMIN |
| GET | `/api/invite-codes?page=1&size=10&keyword=` | 邀请码分页 + 搜索（含派生 `state`） | ADMIN |
| GET | `/api/invite-codes/stats` | 邀请码统计（总数/可用/已用完/已过期/已禁用） | ADMIN |
| POST | `/api/invite-codes` | 创建邀请码（`code` 留空自动生成） | ADMIN |
| PUT | `/api/invite-codes/{id}/status` | 禁用 / 启用（`{status:0|1}`） | ADMIN |
| DELETE | `/api/invite-codes/{id}` | 删除邀请码 | ADMIN |
| GET | `/api/weather` | 天气 + 穿衣建议（按访问者 IP 定位；Open-Meteo 取数，缓存 10 分钟） | 否 |

统一响应体：`{"code":0,"message":"ok","data":...,"errorCode":"..."}`

- `code === 0` 成功；非 0 失败（400/401/403/429/500）
- `errorCode` 为字符串业务码，**仅失败时出现**：`USERNAME_EXISTS`、`INVITE_INVALID`、`INVITE_EXPIRED`、`INVITE_EXHAUSTED`、`INVITE_CODE_EXISTS`、`INVITE_CODE_NOT_FOUND`、`VALIDATION_ERROR`、`RATE_LIMITED`、`WEATHER_UNAVAILABLE`、`UNAUTHORIZED`、`FORBIDDEN`
- 鉴权头：`Authorization: Bearer <token>`

## 管理端

登录后进入 `/` 工作台（占位页）。右上角**设置齿轮仅 ADMIN 可见**，点击进入 `/settings/users`；设置页左侧菜单只有「用户管理」「邀请码管理」两项，分别对应 `/settings/users`、`/settings/invite-codes`，顶部 Logo 可返回工作台。

权限为三层：前端隐藏入口、路由守卫（非 ADMIN 访问 `/settings/*` → `/`）、后端强制（`/api/users/**` 与 `/api/invite-codes/**` 非 ADMIN 返回 403 `FORBIDDEN`）。旧路径 `/users` 自动重定向。

## 本地构建

```bash
# 后端（JDK 8 + Maven 3.9）
mvn -f backend/pom.xml -s backend/settings.xml clean package -DskipTests

# 前端（Node 18+）
cd frontend && npm install && npm run build
```

## 部署

```bash
# 上传 backend/app.jar、frontend/dist、docker-compose.yml、.env 到 /opt/murphy-workstation
cd /opt/murphy-workstation
docker compose up -d --build
docker compose ps
curl -i http://127.0.0.1/api/health
```

## 运维

```bash
docker compose logs -f murphy-workstation-api   # 后端日志
docker compose restart app                      # 重启后端
docker compose down                             # 停止（数据在宿主机 MySQL，不受影响）
```

## 已知限制

- **单实例假设**：天气刷新锁与注册限流均为进程级/单机内存实现，水平扩容前必须改为分布式方案。
- **邀请码管理**：可在管理端创建、禁用/启用、删除；创建后不可编辑（只能停用或删除），删除为永久操作，无回收站与审计日志。注册用户默认 `status=1` 直接启用。
- **AQI 为欧洲口径**：使用 Open-Meteo `european_aqi`，换国标 AQI 需另做适配。
- 生产环境务必替换 `.env` 中的 `JWT_SECRET`、`DB_PASSWORD`、`ADMIN_PASSWORD`，并删除或禁用初始邀请码（首次启动日志中会打印）。
