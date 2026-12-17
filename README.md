# Murphy 的个人工作站

前后端分离的个人工作站：**Vue 3 + Spring Boot 2.7 + MyBatis-Plus + MySQL 8 + Nginx**，全套 **Docker** 部署。

> 📘 需求与设计以 [`docs/MWS-SPEC-001-login-module.md`](docs/MWS-SPEC-001-login-module.md) 为准（登录模块，v1.4.0）。
> 视觉基准为 [`design/login.html`](design/login.html)。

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
│   └── MWS-SPEC-001-login-module.md
├── design/                   设计产物
│   ├── login.html            视觉基准原型（可交互）
│   ├── desktop.html          1440×900 定尺寸预览
│   ├── mobile.html           390×844 定尺寸预览
│   └── screenshots/          评审与线上截图
├── backend/                  Spring Boot 2.7.18 / Java 8
│   ├── src/main/java/com/murphy/workstation/
│   │   ├── controller/       AuthController、UserController、WeatherController
│   │   ├── service/          UserService、RegisterService、WeatherService
│   │   ├── mapper/           UserMapper、InviteCodeMapper
│   │   ├── entity/           User、InviteCode
│   │   ├── security/         JwtUtil、AuthInterceptor、WebConfig、RegisterRateLimiter
│   │   ├── config/           MybatisPlusConfig、AutoFillHandler、DataInitializer
│   │   ├── common/           ApiResponse、BizException、ErrorCode、GlobalExceptionHandler
│   │   └── dto/              请求/响应对象
│   └── src/main/resources/
│       ├── application.yml
│       └── schema.sql        表结构（sys_user、sys_invite_code）
└── frontend/                 Vue 3 + Vite 5 + Element Plus
    ├── src/views/LoginView.vue
    ├── src/components/login/ 登录模块 9 个组件
    ├── src/composables/      useStarfield、useClock、usePaneHeight
    ├── src/styles/           tokens.css（设计令牌）、login-ui.css
    └── src/api/              http.js（带拦截器）、raw.js（裸实例）、auth.js
```

## 接口

| 方法 | 路径 | 说明 | 鉴权 |
|---|---|---|---|
| GET | `/api/health` | 健康检查 | 否 |
| POST | `/api/auth/login` | 登录，返回 JWT | 否 |
| POST | `/api/auth/register` | 注册（需邀请码） | 否 |
| GET | `/api/auth/me` | 当前登录用户 | 是 |
| GET | `/api/users?page=1&size=10&keyword=` | 分页 + 模糊查询 | 是 |
| POST | `/api/users` | 新建用户 | 是 |
| PUT | `/api/users/{id}` | 修改用户 | 是 |
| DELETE | `/api/users/{id}` | 删除用户 | 是 |
| GET | `/api/weather` | 天气 + 穿衣建议（按访问者 IP 定位；Open-Meteo 取数，缓存 10 分钟） | 否 |

统一响应体：`{"code":0,"message":"ok","data":...,"errorCode":"..."}`

- `code === 0` 成功；非 0 失败（400/401/403/429/500）
- `errorCode` 为字符串业务码，**仅失败时出现**：`USERNAME_EXISTS`、`INVITE_INVALID`、`INVITE_EXPIRED`、`INVITE_EXHAUSTED`、`VALIDATION_ERROR`、`RATE_LIMITED`、`WEATHER_UNAVAILABLE`、`UNAUTHORIZED`、`FORBIDDEN`
- 鉴权头：`Authorization: Bearer <token>`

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
- **邀请码无管理界面**：目前只能通过 SQL 维护 `sys_invite_code`；注册用户默认 `status=1` 直接启用。
- **AQI 为欧洲口径**：使用 Open-Meteo `european_aqi`，换国标 AQI 需另做适配。
- 生产环境务必替换 `.env` 中的 `JWT_SECRET`、`DB_PASSWORD`、`ADMIN_PASSWORD`，并删除或禁用初始邀请码（首次启动日志中会打印）。
