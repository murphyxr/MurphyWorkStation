# 软件需求与设计规格说明书
## 登录模块（Login & Registration Module）

---

| 项目 | 内容 |
|---|---|
| 文档编号 | MWS-SPEC-001 |
| 文档名称 | 登录模块软件需求与设计规格说明书 |
| 所属产品 | Murphy 的个人工作站（Murphy Workstation） |
| 文档版本 | 1.0.0 |
| 文档状态 | 已定稿（Approved for Implementation） |
| 编写依据 | ISO/IEC/IEEE 29148:2018（需求工程）、IEEE 830（SRS 实践） |
| 对应原型 | `_deploy/design/login.html`（唯一视觉基准） |
| 生效日期 | 2026-12-14 |

### 修订历史

| 版本 | 日期 | 修订内容 | 作者 | 状态 |
|---|---|---|---|---|
| 0.1 | 2026-12-14 | 初稿：整理现有登录页视觉与交互 | Murphy | 作废 |
| 0.2 | 2026-12-14 | 增加注册页签、邀请码、宇宙背景 | Murphy | 作废 |
| 1.0.0 | 2026-12-14 | 按 29148 重构为正式规格，需求编号化，补充接口契约、非功能需求、追溯矩阵 | Murphy | 被 1.1.0 取代 |
| 1.1.0 | 2026-12-14 | 依实现结果回写：新增 `errorCode` 契约、`RATE_LIMITED`(429)、天气失败退避、实现决策附录（附录 D）；更新目录路径至 `murphy-workstation/` | Murphy | 生效 |
| 1.2.0 | 2026-12-14 | **修正天气位置来源**：不再使用写死城市，改为按访问者 IP 定位（新增 FR-WTH-004）；新增 NFR-PRIV-001/002 隐私要求；OI-04 重开 | Murphy | 生效 |
| 1.3.0 | 2026-12-14 | 实测定位源不可靠（ip-api 成功率约 80%），FR-WTH-004 改为**双源并行主备**（ip-api 主 / vore.top 备），总预算 3.5s | Murphy | 生效 |
| 1.3.1 | 2026-12-14 | 部署验证后补充三条服务端约束：请求需带浏览器 UA（备源拒绝 Java UA）、城市名优先中文、主源读超时 ≤2s | Murphy | 生效 |
| 1.4.0 | 2026-12-14 | 按产品决策**移除界面上的 IP 定位说明文案**，NFR-PRIV-002 降级为「暂不实现」；天气卡恢复为穿衣建议结束 | Murphy | 生效 |
| 1.5.0 | 2026-12-17 | 登录成功跳转目标由 `/users` 改为 `/`（工作台）；管理端（用户管理、邀请码管理）见 MWS-SPEC-002 | Murphy | 生效 |

### 审批

| 角色 | 姓名 | 签署 | 日期 |
|---|---|---|---|
| 产品负责人 | Murphy | ☐ 待签署 | — |
| 技术负责人 | Murphy | ☐ 待签署 | — |
| 测试负责人 | — | ☐ 待指定 | — |

---

## 目录

1. 引言
2. 总体描述
3. 功能需求
4. 外部接口需求
5. 非功能需求
6. 设计规格
7. 验证与验收
8. 风险与未决问题
9. 附录

---

# 1. 引言

## 1.1 目的

本文档规定「Murphy 的个人工作站」登录模块的**功能需求、外部接口、非功能约束与设计规格**，作为后续前端实现、后端接口开发、测试验收的唯一依据。

凡与本文档冲突的实现，以本文档为准；如需变更，须先修订本文档并走变更流程（见 1.7）。

## 1.2 范围

**本文档覆盖：**

- 登录页（`/login`）的完整视觉、交互与状态
- 同一卡片内的注册页签（不独立占路由）
- 页面背景系统（宇宙主题）
- 页面左栏信息区（品牌 + 天气 + 时钟）
- 登录 / 注册 / 天气三类后端接口的契约
- 响应式行为与动效降级

**本文档不覆盖：**

- 登录后的主应用界面与设置（工作台、用户管理、邀请码管理等，见 MWS-SPEC-002）
- 邀请码的后台管理界面（仅定义消费侧契约）
- 第三方天气服务的选型与账号申请
- 服务端部署与运维

## 1.3 预期读者

| 读者 | 关注章节 |
|---|---|
| 前端开发 | 3、4、6、附录 A/B |
| 后端开发 | 3.2、4.2、4.3 |
| 测试 | 3、7 |
| 产品/设计 | 1、2、3、附录 A |

## 1.4 术语与缩写

| 术语 | 定义 |
|---|---|
| SRS | Software Requirements Specification，软件需求规格说明书 |
| FR | Functional Requirement，功能需求 |
| NFR | Non-Functional Requirement，非功能需求 |
| Pane | 卡片内的表单面板（登录面板 / 注册面板） |
| Design Token | 设计令牌，指代颜色、字号、间距等可复用变量 |
| MUST / SHOULD / MAY | 按 RFC 2119：必须 / 应该 / 可以 |
| 邀请码 | Invite Code，注册所需的、由管理员发放的一次性/限次凭证 |

## 1.5 参考资料

| 编号 | 名称 | 位置 |
|---|---|---|
| R-01 | 登录页视觉原型 | `murphy-workstation/design/login.html` |
| R-02 | 桌面端预览页 | `murphy-workstation/design/desktop.html` |
| R-03 | 移动端预览页 | `murphy-workstation/design/mobile.html` |
| R-04 | 后端工程 | `murphy-workstation/backend`（Spring Boot 2.7.18 + MyBatis-Plus） |
| R-05 | 前端工程 | `murphy-workstation/frontend`（Vue 3 + Vite 5 + Element Plus） |

## 1.6 文档约定

- 需求编号格式：`FR-<模块>-<序号>`，模块取值 `LGN`（登录）、`REG`（注册）、`BGD`（背景）、`WTH`（天气）、`RSP`（响应式）。
- 非功能需求编号：`NFR-<类别>-<序号>`。
- 优先级：**P0** 必须实现；**P1** 应当实现；**P2** 可选。
- 尺寸单位为 CSS 像素（px），色值统一 `rgba()` 或十六进制。

## 1.7 变更控制

1. 任何需求变更须提交变更请求，注明变更原因与影响范围。
2. 变更经审批后修订本文档，版本号按语义化递增（主版本=不兼容变更，次版本=新增需求，修订号=文字修正）。
3. 实现代码中引用需求编号（如 `// FR-RSP-003`），便于追溯。

---

# 2. 总体描述

## 2.1 产品视角

登录模块是「Murphy 的个人工作站」的**唯一入口**。用户未认证时，任何受保护路由 MUST 重定向至 `/login`。

系统上下文：

```
┌──────────┐    HTTPS     ┌─────────────────┐   JDBC   ┌──────────┐
│  浏览器   │ ──────────▶ │ Nginx + SpringBoot │ ───────▶ │  MySQL   │
│ (Vue 3)  │             │      (Docker)      │          │  8.0     │
└──────────┘             └─────────────────┘          └──────────┘
                                │ HTTPS
                                ▼
                         第三方天气服务
```

## 2.2 用户特征

| 用户类 | 描述 | 预期能力 |
|---|---|---|
| 工作站管理员 | 系统所有者，持邀请码发放权 | 熟悉 Web 操作 |
| 受邀成员 | 通过邀请码注册的普通用户 | 基础 Web 操作，可能使用手机 |

## 2.3 运行环境

| 类别 | 要求 |
|---|---|
| 桌面浏览器 | Chrome ≥ 100、Edge ≥ 100、Firefox ≥ 100、Safari ≥ 15 |
| 移动浏览器 | iOS Safari ≥ 15、Android Chrome ≥ 100 |
| 最小视口 | 320 × 568 |
| 基准视口 | 桌面 1440 × 900；移动 390 × 844 |
| 网络 | HTTP/1.1 或 HTTP/2；首屏资源合计 ≤ 1 MB（gzip 后） |

## 2.4 设计与实现约束

| 编号 | 约束 |
|---|---|
| CON-01 | 前端技术栈限定为 Vue 3 + Vite 5，UI 基础件可用 Element Plus，但登录卡片外观 MUST 自绘，不受 Element Plus 默认皮肤影响 |
| CON-02 | 后端技术栈限定为 Spring Boot 2.7.x + MyBatis-Plus + MySQL 8 |
| CON-03 | 页面不得依赖任何外部 CDN（字体、图标、脚本） |
| CON-04 | 不得使用 canvas 以外的 WebGL/Three.js；背景性能预算见 NFR-PERF-002 |
| CON-05 | 所有文案为简体中文，代码与注释为英文 |

## 2.5 假设与依赖

| 编号 | 内容 | 影响 |
|---|---|---|
| ASM-01 | 后端已提供统一响应体 `{code, message, data}` | 前端错误处理依赖此结构 |
| ASM-02 | 服务通过 HTTPS 对外 | NFR-SEC-002 |
| ASM-03 | 第三方天气服务可被服务端访问 | 否则 FR-WTH-003 降级生效 |
| DEP-01 | 邀请码由管理员预先创建 | 注册流程可用性 |

## 2.6 不在本期范围

- 多语言（i18n）
- 第三方登录（OAuth）
- 双因素认证（2FA）
- 验证码（图形/短信）

---

# 3. 功能需求

> 每条需求包含：编号、优先级、描述、验收要点。

## 3.1 登录（LGN）

### FR-LGN-001　登录面板展示　【P0】
**描述**：进入 `/login` 时，MUST 默认展示登录面板，页签「登录」处于选中态。

**验收要点**：
- 页签「登录」文字色 `#e8f4ff`，带 2px 渐变下划线
- 卡片内可见：`SECURE ACCESS` / `欢迎回来` / `请使用你的工作站账号登录`
- 可见字段：账号、密码；可见控件：记住登录状态、忘记密码、登录按钮

### FR-LGN-002　输入校验　【P0】
**描述**：账号与密码 MUST 为必填。提交时若为空，MUST 阻止请求并在对应字段下展示错误文案「请输入用户名 / 请输入密码」。

**验收要点**：
- 空提交不产生网络请求
- 错误状态描边为 `#ff6b6b`，错误文案 12px

### FR-LGN-003　密码可见性切换　【P1】
**描述**：密码字段右侧 MUST 提供切换按钮，点击后在 `password` 与 `text` 之间切换，图标随之改变，`aria-label` 同步更新。

### FR-LGN-004　登录提交　【P0】
**描述**：表单提交后调用 `POST /api/auth/login`（见 4.2.1）。请求期间按钮 MUST 进入加载态（禁用 + 文案「登 录 中」），期间禁止重复提交。

**处理分支**：

| 响应 | 行为 |
|---|---|
| `code = 0` | 持久化 token 与用户信息，跳转至 `/`（工作台） |
| `code = 401` | 提示「用户名或密码错误」，清空密码框，聚焦密码框 |
| `code = 403` | 提示「该账号已被禁用，请联系管理员」 |
| 网络/超时 | 提示「网络异常，请稍后重试」，按钮恢复可用 |

### FR-LGN-005　记住登录状态　【P1｜待确认】
**描述**：勾选时 token 存 `localStorage`（关闭浏览器仍有效）；未勾选时存 `sessionStorage`（关闭标签页即失效）。

> **未决**：见 OI-01。若本期不实现，该控件 MUST 隐藏而非保留死交互。

### FR-LGN-006　忘记密码入口　【P2｜待确认】
**描述**：点击「忘记密码？」展示找回说明或跳转重置页。

> **未决**：见 OI-02。若本期不实现，该链接 MUST 移除。

### FR-LGN-007　登录成功跳转　【P0】
**描述**：登录成功后 MUST 跳转至 `/`（工作台）。若访问 `/login` 时已持有有效 token，MUST 直接重定向至 `/`。

## 3.2 注册（REG）

### FR-REG-001　页签切换　【P0】
**描述**：点击「注册」页签 MUST 切换至注册面板；点击「已有账号？去登录」MUST 切回登录面板。

**验收要点**：
- 切换过程中卡片高度 MUST 平滑过渡（0.32s），**不得出现瞬时跳变**（见 FR-RSP-002）
- 切换前后卡片 MUST NOT 出现滚动条（见 FR-RSP-003）

### FR-REG-002　注册表单字段　【P0】

| 字段 | 键名 | 必填 | 约束 |
|---|---|---|---|
| 用户名 | `username` | 是 | 3–50 字符 |
| 邮箱 | `email` | 否 | 合法邮箱格式 |
| 邀请码 | `inviteCode` | 是 | 非空，长度 ≤ 64 |
| 密码 | `password` | 是 | ≥ 6 位 |
| 确认密码 | `confirmPassword` | 是 | 与密码一致，仅前端校验，不提交 |

副标题文案 MUST 为「填写基本信息，邀请码由管理员发放」。

### FR-REG-003　邀请码前置校验　【P0】
**描述**：邀请码为空时 MUST 阻止提交并提示「请输入邀请码」。校验结果以后端为准，前端不做格式假设。

### FR-REG-004　密码一致性校验　【P0】
**描述**：确认密码与密码不一致时 MUST 阻止提交，提示「两次输入的密码不一致」。

### FR-REG-005　注册提交　【P0】
**描述**：调用 `POST /api/auth/register`（见 4.2.2）。按钮进入加载态，禁止重复提交。

**处理分支**：

| 响应码 | 提示文案 |
|---|---|
| `code = 0` | 「账号创建成功，请登录」并切回登录页签、回填用户名 |
| `USERNAME_EXISTS` | 「用户名已存在」 |
| `INVITE_INVALID` | 「邀请码无效」 |
| `INVITE_EXPIRED` | 「邀请码已过期」 |
| `INVITE_EXHAUSTED` | 「邀请码使用次数已达上限」 |
| 其他 | 展示后端返回的 `message` |

### FR-REG-006　注册成功回填　【P1】
**描述**：注册成功后 MUST 自动切换至登录页签，并将用户名填入账号框、焦点置于密码框。

## 3.3 背景系统（BGD）

### FR-BGD-001　背景分层　【P0】
**描述**：页面背景 MUST 由以下 5 层叠加构成，全部 `pointer-events: none`：

| 层级 | 元素 | z-index |
|---|---|---|
| 1 | `.space` 深空渐变底 | 0 |
| 2 | `.dust` 尘埃云（2 个） | 0 |
| 3 | `.milky` 银河带（主带 + 核线） | 0 |
| 4 | `canvas#stars` 星点与流星 | 1 |
| 5 | `.cursor-glow` 光标光晕 | 1 |

参数详见附录 B。

### FR-BGD-002　星点渲染　【P0】
**描述**：
- 星点数量 MUST 为 `min(round(W × H / 6200), 480)`
- 其中 58% MUST 沿银河带高斯分布，其余均匀分布
- 每个星点 MUST 具备深度、半径、基础透明度、闪烁相位
- 2.2% 的星点 MUST 绘制十字星芒

### FR-BGD-003　流星　【P1】
**描述**：每帧以 0.009 概率触发流星，同屏最多 3 条；每条含拖尾渐变与头部光晕。

### FR-BGD-004　光标交互　【P1】
**描述**：
- 光标 480px 范围内 MUST 产生径向光晕，随鼠标移动
- 距光标 161px 内的星点 MUST 提亮（最多 +0.5 透明度）
- 星点 MUST 依深度产生视差偏移（X ±26px，Y ±18px）
- 鼠标移出视口时光晕 MUST 淡出

### FR-BGD-005　动效降级　【P0】
**描述**：当 `prefers-reduced-motion: reduce` 时，MUST 关闭：扫描线、按钮高光、银河带漂移、尘埃动画、旋转环、入场动画、流星；星点仅渲染一帧静态画面。

## 3.4 天气与时钟（WTH）

### FR-WTH-001　天气信息展示　【P0】

> **位置来源（v1.2.0 修订）**：天气 MUST 按**访问者的实际地理位置**获取，不得使用写死的城市。
> 由于本站为 HTTP 明文访问，浏览器 `navigator.geolocation` 在非安全上下文中会被拒绝，
> 因此改为**服务端 IPv4 归属地定位**（详细规则见 FR-WTH-004）。

| 字段 | 示例 | 来源 |
|---|---|---|
| 温度 | `18` | `GET /api/weather` |
| 天气状况 | `晴` | 同上 |
| 地点 | 由访问者 IP 解析得出（如 `北京`） | 同上，见 FR-WTH-004 |
| 最高/最低/体感 | `21° / 13° / 16°` | 同上 |
| 湿度/空气质量 | `56% / 优` | 同上 |
| 穿衣建议 | `薄外套或长袖衬衫…` | 后端生成 |

数据 MUST 每 10 分钟刷新一次（按城市分别缓存）。

### FR-WTH-004　基于 IP 的地理定位　【P0】

**描述**：接口 MUST 从请求头识别客户端真实 IP，解析其地理坐标，再按该坐标取天气。

**取 IP 规则（按优先级）**：
1. `X-Real-IP`（由 Nginx 以 `$remote_addr` 写入，不可被客户端伪造）
2. `X-Forwarded-For` 的第一个地址
3. `request.getRemoteAddr()`

**定位规则**：

| 情形 | 行为 |
|---|---|
| IP 为公网且定位成功 | 使用返回的 `lat/lon` 取天气，`locationSource = "ip"`，`city` 为解析出的城市名 |
| IP 为内网/回环（127.0.0.1、10.x、172.16-31.x、192.168.x） | 使用配置的默认城市，`locationSource = "default"` |
| 定位服务失败、超时、限流 | 使用默认城市，`locationSource = "default"` |

**约束**：

- 定位 MUST 采用**双源并行 + 主备**策略（v1.3.0 修订）。实测单源不可靠：ip-api 连打 5 次有 1 次「TCP 通但 HTTP 无响应」，成功率约 80%。

| 角色 | 服务 | 端点 | 字段 |
|---|---|---|---|
| 主 | ip-api.com（HTTP） | `http://ip-api.com/json/{ip}?lang=zh-CN&fields=status,country,regionName,city,lat,lon` | `city` / `lat` / `lon` |
| 备 | api.vore.top（HTTPS） | `https://api.vore.top/api/IPdata?ip={ip}` | `detail.latitude` / `detail.longitude` / `detail.city`、`adcode.c`、`ipdata.info2` |

- 两个源 MUST **并行请求**，总体预算 ≤ 3.5 秒；主源成功即采用，主源失败或超时则采用备源结果。
- 两源均失败 → 回退默认城市并进入 60 秒全局退避。
- IP→城市 结果 MUST 按 IP 缓存 ≥ 24 小时。

**已知服务端约束（实测，实现 MUST 遵守）**：

| 约束 | 原因 | 做法 |
|---|---|---|
| 请求 MUST 携带浏览器 `User-Agent` | 备源 vore.top 的防护层拒绝 Java 默认 UA：`Java/1.8.0_514` → `403 / error 1010`，浏览器 UA → 200 | 统一设置 `User-Agent: Mozilla/5.0 ... Chrome/120.0` |
| 城市名 MUST 优先取中文 | 主源对小地名会返回英文音译（实测 `119.96.0.1` → `Shizishan`，即武汉狮子山），中文界面观感差 | 若主源地名不含中日韩字符，则在同一预算内等待备源；备源给出中文名时采用备源结果（坐标同源） |
| 主源读超时 MUST ≤ 2 秒 | ip-api 失败表现为「TCP 通、HTTP 无响应」而非快速报错，超时过长会拖慢首屏 | 连接 1.5s / 读 2.0s，双源并行 + 3.5s 总预算兜底 |
- 天气结果 MUST 按坐标/城市分别缓存，缓存条目总数 MUST 有上限（建议 ≤ 200），防止恶意 IP 撑爆内存。
- IP 地址 MUST NOT 写入日志或持久化（隐私要求，对应 NFR-PRIV-001）。
- 必须把 IP 发给第三方定位服务，此事实 MUST 在隐私说明中告知用户（NFR-PRIV-002）。

**响应新增字段**：

```json
{ "city": "北京", "locationSource": "ip", "latitude": 39.9075, "longitude": 116.397 }
```

| 字段 | 说明 |
|---|---|
| `locationSource` | `ip` 表示按访问者定位；`default` 表示回退到默认城市 |
| `latitude` / `longitude` | 实际用于取天气的坐标，便于排查定位偏差 |

### FR-WTH-002　时钟　【P0】
**描述**：页面 MUST 展示本地时间 `HH:mm` 与日期 `M月D日 周X`，每 20 秒刷新一次。

### FR-WTH-003　接口降级　【P0】
**描述**：天气接口失败时，MUST 将数值位显示为 `--`，**不得**报错、弹窗或隐藏整个面板。

## 3.5 响应式（RSP）

### FR-RSP-001　断点　【P0】

| 断点 | 行为 |
|---|---|
| ≥ 981px | 双栏：左栏（品牌 + 天气） + 右栏（卡片）；显示 HUD 角标与旋转环 |
| ≤ 980px | 单栏：隐藏左栏，显示移动端品牌条 + 紧凑天气条；隐藏 HUD、旋转环 |
| ≤ 380px | 卡片内边距收至 `20px 16px 18px`，卡片标题 17px |
| max-height ≤ 780px 且 ≥ 981px | 页面整体滚动，卡片不得内部滚动 |

### FR-RSP-002　卡片高度过渡　【P0】
**描述**：登录面板与注册面板高度不同，切换时卡片高度 MUST 平滑过渡，过渡时长 0.32s，缓动 `cubic-bezier(0.22, 1, 0.36, 1)`。

**实现约束**：
- 两个面板 MUST 绝对定位并叠放在同一容器
- 非活动面板 MUST 设置 `height: 0; overflow: hidden; visibility: hidden`，使其不贡献布局高度
- 容器高度由脚本按活动面板 `offsetHeight` 设置
- 量高时机 MUST 覆盖：初始化、`nextTick`、`resize`、`document.fonts.ready`

### FR-RSP-003　禁止卡片内滚动　【P0】
**描述**：任何视口、任何页签状态下，卡片 MUST NOT 出现内部滚动条。

**验收判据**：`card.scrollHeight === card.clientHeight` 且 `card.scrollHeight === card.clientHeight`（登录态与注册态各测一次）。

> 说明：非活动面板若保留自身高度，会撑出容器并被判定为内容溢出，从而触发滚动条。此为实现红线，见 6.3.4。

### FR-RSP-004　矮屏处理　【P1】
**描述**：当视口高度不足以完整容纳注册面板时，MUST 由页面整体滚动承接，卡片保持完整、不被裁切。

---

# 4. 外部接口需求

## 4.1 用户界面

### 4.1.1 界面清单

| 界面 | 触发条件 | 说明 |
|---|---|---|
| 登录面板 | 访问 `/login` 或点击「登录」页签 | 默认视图 |
| 注册面板 | 点击「注册」页签 | 同一卡片内切换 |
| 加载态 | 提交请求期间 | 按钮禁用 + 文案变化 |
| 错误态 | 校验失败或接口报错 | 字段级提示 / 轻提示 |

### 4.1.2 键盘可达性

- `Tab` 顺序 MUST 为：页签 → 账号 → 密码 → 密码可见按钮 → 记住我 → 忘记密码 → 登录按钮。
- 焦点元素 MUST 有可见焦点环（`0 0 0 3px rgba(34,211,238,0.12)` + 1px 青色描边）。
- 在密码框按 `Enter` MUST 触发表单提交。

## 4.2 应用接口

### 4.2.1 登录

```
POST /api/auth/login
Content-Type: application/json
```

**请求**

```json
{ "username": "admin", "password": "<password>" }
```

**成功响应（HTTP 200）**

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "token": "<JWT>",
    "user": {
      "id": 1,
      "username": "admin",
      "nickname": "工作站管理员",
      "email": "murphy@example.com",
      "role": "ADMIN",
      "status": 1
    }
  }
}
```

**失败响应**

| HTTP | code | message | 前端行为 |
|---|---|---|---|
| 200 | 401 | 用户名或密码错误 | 提示 + 聚焦密码框 |
| 200 | 403 | 该账号已被禁用，请联系管理员 | 提示 |
| 200 | 400 | 参数校验失败信息 | 提示 |
| 500 | 500 | 服务器内部错误 | 提示 + 允许重试 |

### 4.2.2 注册

```
POST /api/auth/register
Content-Type: application/json
```

**请求**

```json
{
  "username": "zhangsan",
  "email": "zs@example.com",
  "inviteCode": "MWS-2026-XXXX",
  "password": "test123456"
}
```

**成功响应**

```json
{ "code": 0, "message": "已创建", "data": { "id": 12, "username": "zhangsan" } }
```

**业务错误码**

| code（字符串） | 说明 |
|---|---|
| `USERNAME_EXISTS` | 用户名已存在 |
| `INVITE_INVALID` | 邀请码不存在或已禁用 |
| `INVITE_EXPIRED` | 邀请码已过期 |
| `INVITE_EXHAUSTED` | 邀请码使用次数已达上限 |
| `VALIDATION_ERROR` | 字段校验失败 |
| `RATE_LIMITED` | 同一 IP 超过 5 次/分钟（数值 code 为 **429**） |

> **契约要求**：后端 MUST 在 `message` 中返回可直接展示给用户的中文文案；前端优先展示 `message`，无则按上表兜底。

### 4.2.3 天气

```
GET /api/weather?city=shanghai-pudong
```

**成功响应**

```json
{
  "code": 0,
  "message": "ok",
  "data": {
    "city": "上海 · 浦东新区",
    "condition": "晴",
    "temp": 18,
    "high": 21,
    "low": 13,
    "feelsLike": 16,
    "humidity": 56,
    "aqi": "优",
    "clothingTip": "薄外套或长袖衬衫，早晚温差较大，建议随身带一件针织衫。",
    "updatedAt": "2026-12-14T16:05:00+08:00"
  }
}
```

**约束**

- 服务端 MUST 缓存 ≥ 10 分钟，避免频繁调用第三方。
- 第三方密钥 MUST 保存在服务端，禁止下发到浏览器。
- 接口失败时返回非 0 `code`，前端按 FR-WTH-003 降级。
- **数据源已定**：Open-Meteo（免 key）。已实测服务器环境可直连：forecast 200 / 1.56s，air-quality 200 / 1.00s。
- 空气质量口径采用 Open-Meteo `european_aqi`（≤20 优 / ≤40 良 / ≤60 轻度 / ≤80 中度 / ≤100 重度 / >100 严重）；若切换到国标 AQI 需另做适配（见 OI-04）。
- **失败退避**：上游失败后 MUST 进入 60 秒退避窗口，窗口内不得回源，直接返回 ≤60 分钟的陈旧快照；无可用快照时快速返回 `code=500 / errorCode=WEATHER_UNAVAILABLE`。退避时长为常量 `FAILURE_BACKOFF_MILLIS`，如运维需要可改为配置项。
- **单实例限制**：`fetch()` 在进程级锁下执行网络 I/O，限流计数亦为单机内存。当前单容器部署满足要求；水平扩容前 MUST 改为异步刷新 + 共享缓存 + 分布式限流。
- **定位延迟预算**：登录页首屏会同步等待定位，因此定位链路 MUST 控制在 3.5 秒内；定位结果按 IP 缓存 24 小时，同一访客仅首次付出该延迟。

## 4.3 错误响应规范

所有接口 MUST 返回统一结构：

```json
{ "code": 0, "message": "ok", "data": null, "errorCode": "INVITE_EXPIRED" }
```

| 字段 | 类型 | 必现 | 说明 |
|---|---|---|---|
| `code` | number | 是 | `0` 成功；非 0 失败。取值表达 HTTP 语义：400 参数/业务错误、401 未认证、403 已禁用、429 限流、500 服务端错误 |
| `message` | string | 是 | 可直接展示给用户的中文文案 |
| `data` | any | 是 | 成功时的业务数据，失败时为 `null` |
| `errorCode` | string | **否** | 字符串业务错误码。**仅在失败时下发**，成功响应中不得出现该字段（`@JsonInclude(NON_NULL)`） |

- 前端判断成功与否 MUST 依据 `code === 0`，不得依据 HTTP 状态码。
- 前端展示错误文案 MUST 优先使用 `message`，`errorCode` 仅用于需要定向处理的分支（如聚焦到具体字段）。
- 业务错误一律返回 HTTP 200 + 非 0 `code`（限流 429 除外，见下）。
- 认证失败 MUST 返回 HTTP 401 且携带 `{code: 401, errorCode: "UNAUTHORIZED"}`。
- 限流 MUST 返回 `{code: 429, errorCode: "RATE_LIMITED"}`。
- 网络层错误（超时/断网）由前端统一提示「网络异常，请稍后重试」。

---

# 5. 非功能需求

## 5.1 性能（PERF）

| 编号 | 要求 |
|---|---|
| NFR-PERF-001 | 桌面端首屏可交互时间（TTI）≤ 2.0s（100Mbps，无缓存） |
| NFR-PERF-002 | 背景动画在中等配置设备上 MUST ≥ 50 FPS；星点上限 480，DPR 上限 2 |
| NFR-PERF-003 | 页面 JS 体积（gzip）≤ 300 KB（不含 Element Plus 按需部分） |
| NFR-PERF-004 | 窗口 resize 时重算星点 MUST 做防抖（≥ 200ms） |

## 5.2 安全（SEC）

| 编号 | 要求 |
|---|---|
| NFR-SEC-001 | 密码 MUST NOT 被写入浏览器存储或日志 |
| NFR-SEC-002 | 生产环境 MUST 通过 HTTPS 访问；HTTP MUST 301 跳转 |
| NFR-SEC-003 | 注册接口 MUST 具备频率限制（同 IP 每分钟 ≤ 5 次），防邀请码爆破 |
| NFR-SEC-004 | token 存储位置遵循 FR-LGN-005；XSS 场景下 localStorage 风险须在实现时评估 |
| NFR-SEC-005 | 页面 MUST NOT 在控制台输出任何用户敏感信息 |

## 5.3 兼容性与可维护性（COMP / MAINT）

| 编号 | 要求 |
|---|---|
| NFR-COMPAT-001 | 支持 2.3 节列出的全部浏览器；不支持 IE |
| NFR-COMPAT-002 | 在 320px 宽度下不得出现横向滚动 |
| NFR-MAINT-001 | 所有颜色、字号、间距 MUST 通过 CSS 变量引用，禁止硬编码散落在组件中 |
| NFR-MAINT-002 | 组件 MUST 拆分到 6.1 节定义的最小粒度，单文件不超过 300 行 |

## 5.4 可访问性（A11Y）

| 编号 | 要求 |
|---|---|
| NFR-A11Y-001 | 正文文本与背景对比度 ≥ 4.5:1；大字号 ≥ 3:1 |
| NFR-A11Y-002 | 所有表单控件 MUST 关联 `<label for>` |
| NFR-A11Y-003 | 图标按钮 MUST 具备 `aria-label` |
| NFR-A11Y-004 | 页签 MUST 使用 `role="tablist" / role="tab" / aria-selected` |
| NFR-A11Y-005 | 装饰性元素 MUST 标记 `aria-hidden="true"` |

## 5.5 隐私（PRIV）

| 编号 | 要求 |
|---|---|
| NFR-PRIV-001 | 访问者 IP MUST NOT 被写入应用日志或持久化存储；允许在内存中缓存 IP→城市 映射，但不落盘 |
| NFR-PRIV-002 | ~~必须向用户告知 IP 会提交给第三方定位服务~~ **v1.4.0 撤销**：产品决策为不在界面上显示该说明，避免干扰登录页视觉。若后续对外发布或需合规审查，再按需恢复（恢复点在天气卡脚注/卡片页脚） |
| NFR-PRIV-003 | 不得采集、存储或上报浏览器指纹、设备标识等与功能无关的数据 |

---

# 6. 设计规格

## 6.1 组件架构

```
LoginView.vue
├── SpaceBackground.vue        # 背景 5 层 + canvas 星场
├── BrandPanel.vue             # 左栏（桌面）
│   ├── BrandMark.vue          # M 徽标 + 英文名
│   └── WeatherCard.vue        # 天气面板
└── AuthCard.vue               # 右侧卡片
    ├── CardTabs.vue           # 登录 / 注册 页签
    ├── LoginPane.vue          # 登录表单
    ├── RegisterPane.vue       # 注册表单
    └── CardFooter.vue         # TLS + 版权

composables/
├── useStarfield.js            # FR-BGD-002/003/004
├── useClock.js                # FR-WTH-002
└── usePaneHeight.js           # FR-RSP-002
```

## 6.2 状态模型

### 6.2.1 页面级状态

| 状态 | 取值 | 说明 |
|---|---|---|
| `activeTab` | `'login' \| 'register'` | 当前页签，默认 `login` |
| `weather` | `Weather \| null` | 天气数据，null 表示加载中或失败 |
| `clock` | `{ time, date }` | 每 20 秒更新 |

### 6.2.2 表单状态

| 状态 | 取值 | 说明 |
|---|---|---|
| `idle` | — | 初始 |
| `validating` | — | 提交前校验 |
| `submitting` | — | 请求中，按钮禁用 |
| `error` | `{ field?, message }` | 字段级或全局错误 |
| `success` | — | 登录跳转 / 注册回填 |

### 6.2.3 页签切换时序

```
click(tab) → 更新 activeTab → 切换 .is-active class
          → requestAnimationFrame → 量取活动面板 offsetHeight
          → 设置容器 height（触发 0.32s 过渡）
```

## 6.3 布局与关键实现约束

### 6.3.1 主容器

```css
display: grid;
grid-template-columns: 1.12fr 1fr;
align-items: center;
gap: 4vw;
padding: 0 clamp(24px, 6vw, 110px);
max-width: 1560px;
margin: 0 auto;
height: 100%;
```

### 6.3.2 卡片尺寸

宽度 `min(430px, 100%)`，桌面右对齐；内边距 `26px 34px 30px`；圆角 18px。

### 6.3.3 天气面板尺寸

宽度 `min(520px, 100%)`；内边距 `18px 20px 16px`；圆角 16px。

### 6.3.4 面板容器（实现红线）

```css
.panes {
  position: relative;
  overflow: hidden;                 /* 必须：防止隐藏面板撑出溢出 */
  transition: height 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}
.pane {
  position: absolute; inset: 0 0 auto 0;
  height: 0;                        /* 必须：隐藏面板不得贡献高度 */
  overflow: hidden;
  opacity: 0; visibility: hidden; pointer-events: none;
}
.pane.is-active {
  height: auto; opacity: 1; visibility: visible; pointer-events: auto;
}
```

**反例**：若省略 `height: 0`，隐藏面板的 575px 高度仍参与溢出计算，卡片将出现滚动条（已实测复现）。

### 6.3.5 canvas 尺寸（实现红线）

```css
canvas { position: fixed; inset: 0; width: 100%; height: 100%; }
```

**反例**：canvas 是替换元素，仅有 `inset: 0` 时保持固有尺寸 300×150，星点会全部挤在左上角（已实测复现）。

## 6.4 动效指标

| 名称 | 参数 |
|---|---|
| 入场 `rise` | `0.9s cubic-bezier(0.22,1,0.36,1) both`；右栏延迟 0.12s |
| 扫描线 `scan` | `6s linear infinite` |
| 按钮高光 `shine` | `4.5s ease-in-out infinite` |
| 卡片外环 `spin` | `90s linear infinite` |
| 银河带 `bandDrift` | `38s / 26s ease-in-out alternate` |
| 尘埃 `breathe` | `22s ease-in-out infinite` |
| 页签高度 | `0.32s cubic-bezier(0.22,1,0.36,1)` |
| 页签透明度 | `0.2s ease` |

## 6.5 设计令牌

见附录 A。所有实现 MUST 引用令牌，禁止硬编码。

---

# 7. 验证与验收

## 7.1 测试策略

| 层次 | 范围 | 方法 |
|---|---|---|
| 单元测试 | 表单校验函数、高度计算 composable | Vitest |
| 组件测试 | 页签切换、错误态渲染 | Vitest + Testing Library |
| 端到端 | 登录、注册、降级、响应式 | Playwright |
| 视觉回归 | 1440×900、390×844 两套截图比对 | Playwright screenshot |
| 手工验收 | 动效、性能、可访问性 | 按 7.2 逐项勾选 |

## 7.2 验收标准

| 编号 | 验收项 | 对应需求 | 判定方法 | 状态 |
|---|---|---|---|---|
| AC-01 | 1440×900 双栏布局正确、无溢出 | FR-RSP-001 | 截图比对 | ☐ |
| AC-02 | 390×844 单栏布局正确、关键元素可见 | FR-RSP-001 | 截图比对 | ☐ |
| AC-03 | 登录空提交被拦截 | FR-LGN-002 | E2E | ☐ |
| AC-04 | 登录成功跳转 `/`（工作台） | FR-LGN-004/007 | E2E | ☐ |
| AC-05 | 登录失败提示正确且聚焦密码框 | FR-LGN-004 | E2E | ☐ |
| AC-06 | 注册必填邀请码 | FR-REG-003 | E2E | ☐ |
| AC-07 | 两次密码不一致被拦截 | FR-REG-004 | E2E | ☐ |
| AC-08 | 邀请码四种错误码提示正确 | FR-REG-005 | E2E（Mock） | ☐ |
| AC-09 | 页签切换高度平滑、无跳变 | FR-RSP-002 | 录屏 + 视觉 | ☐ |
| AC-10 | 任意状态 `card.scrollHeight === card.clientHeight` | FR-RSP-003 | 控制台断言 | ☐ |
| AC-11 | 矮屏（1280×720）页面滚动、卡片完整 | FR-RSP-004 | 手工 | ☐ |
| AC-12 | 星点呈斜向银河带分布 | FR-BGD-002 | 截图 | ☐ |
| AC-13 | 鼠标移动有光晕与视差 | FR-BGD-004 | 手工 | ☐ |
| AC-14 | `prefers-reduced-motion` 下动画停止 | FR-BGD-005 | DevTools 模拟 | ☐ |
| AC-15 | 天气接口失败时显示 `--` 不报错 | FR-WTH-003 | Mock 500 | ☐ |
| AC-16 | 键盘 Tab 顺序与焦点环正确 | NFR-A11Y-002/003 | 手工 | ☐ |
| AC-17 | 背景动画 ≥ 50 FPS | NFR-PERF-002 | Performance 面板 | ☐ |
| AC-18 | 320px 宽无横向滚动 | NFR-COMPAT-002 | 手工 | ☐ |

## 7.3 需求追溯矩阵

| 需求 | 设计条目 | 验收项 | 组件 |
|---|---|---|---|
| FR-LGN-001 | 6.3.2、附录 A | AC-01 | LoginPane |
| FR-LGN-004 | 4.2.1 | AC-04、AC-05 | LoginPane |
| FR-REG-002 | 3.2 FR-REG-002 表 | AC-06 | RegisterPane |
| FR-REG-005 | 4.2.2 | AC-08 | RegisterPane |
| FR-RSP-002 | 6.3.4 | AC-09 | AuthCard、usePaneHeight |
| FR-RSP-003 | 6.3.4 | AC-10 | AuthCard |
| FR-BGD-002 | 附录 B | AC-12 | useStarfield |
| FR-WTH-003 | 4.2.3 | AC-15 | WeatherCard |
| NFR-A11Y-001~005 | 4.1.2 | AC-16 | 全部表单组件 |

---

# 8. 风险与未决问题

## 8.1 未决问题（Open Issues）

| 编号 | 问题 | 影响 | 建议 | 状态 |
|---|---|---|---|---|
| OI-01 | 「记住登录状态」存储位置 | 影响 FR-LGN-005、NFR-SEC-004 | **已定稿**：勾选 → localStorage；不勾 → sessionStorage。XSS 风险由 NFR-SEC-004 承接 | 已解决 |
| OI-02 | 「忘记密码」是否实现 | 影响 FR-LGN-006 | **已定稿**：不做后端流程，点击展开内联说明（联系管理员），避免死链 | 已解决 |
| OI-03 | 邀请码是否需管理员审核 | 影响注册后的用户状态 | **已定稿**：注册即启用（`status=1`），管理员可后续置 0 禁用 | 已解决 |
| OI-04 | 天气数据源与位置来源 | 影响 4.2.3 实现 | **v1.2.0 重开并定稿**：数据源 Open-Meteo 不变；位置来源由「固定城市」改为**访问者 IP 定位**（ip-api.com，失败回退默认城市），见 FR-WTH-004。AQI 仍用欧洲口径 | 已解决 |
| OI-05 | 注册是否需独立路由 `/register` | 影响路由与 SEO（内部系统可忽略） | **已定稿**：保持页签，不占路由 | 已解决 |
| OI-06 | 已登录用户访问 `/login` 是否校验 token 有效性 | FR-LGN-007 | 当前仅判断 token 是否存在，不预请求 `/auth/me`；如需严格校验会多一次请求 | 待定 |

## 8.2 风险

| 编号 | 风险 | 概率 | 影响 | 缓解措施 |
|---|---|---|---|---|
| RSK-01 | 低端移动设备背景动画掉帧 | 中 | 体验下降 | 移动端减少星点数量、关闭 HUD 与外环 |
| RSK-02 | 邀请码被枚举爆破 | 低 | 安全 | NFR-SEC-003 频率限制 |
| RSK-03 | 第三方天气服务不可用 | 中 | 信息缺失 | FR-WTH-003 降级 |
| RSK-04 | 中文字体加载导致卡片高度测量偏差 | 中 | 切换跳动 | 在 `document.fonts.ready` 后重算 |

---

# 9. 附录

## 附录 A　设计令牌（Design Tokens）

```css
:root {
  /* 底色 */
  --void: #03050b;
  --deep: #060a16;

  /* 主色 */
  --cyan: #22d3ee;
  --blue: #3b82f6;
  --violet: #7c5cff;
  --magenta: #b45cff;

  /* 文本 */
  --text: #e8f2ff;
  --muted: #8095b0;

  /* 容器 */
  --card: rgba(10, 16, 30, 0.66);
  --radius: 18px;
  --radius-sm: 11px;

  /* 字体 */
  --font-sans: -apple-system, BlinkMacSystemFont, "Segoe UI", "PingFang SC",
               "Hiragino Sans GB", "Microsoft YaHei", sans-serif;
  --font-mono: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;

  /* 缓动 */
  --ease-out: cubic-bezier(0.22, 1, 0.36, 1);
}
```

### A.1 排版表

| 元素 | 字号 | 字重 | 行高 | 字距 |
|---|---|---|---|---|
| 主标题 | `clamp(30px, 3.5vw, 52px)` | 700 | 1.14 | 0.5px |
| 品牌英文 | 12px | 400 | — | 0.32em |
| 天气温度 | 44px | 600 | 1 | -1.5px |
| 温度单位 `°C` | 15px | 500 | — | 0 |
| 天气状况 | 15px | 500 | — | 0.02em |
| 天气地点 | 12px | 400 | — | 0.04em |
| 时钟 | 17px mono | 500 | 1.4 | 0.04em |
| 日期 | 11px mono | 400 | — | 0.06em |
| 指标行 | 12px | 400 | — | — |
| 穿衣建议 | 12.5px | 400 | 1.65 | — |
| 页签 | 15px | 500 | — | 0.06em |
| 卡片 eyebrow | 11px | 400 | — | 0.3em |
| 卡片标题 | 22px（≤980px 为 19px，≤380px 为 17px） | 600 | — | 0.5px |
| 卡片副标题 | 12.5px | 400 | — | — |
| 表单标签 | 12px | 400 | — | 0.08em |
| 输入文字 | 14px | 400 | — | 0.02em |
| 主按钮 | 15px | 600 | — | 0.16em |
| 页脚 | 11.5px | 400 | — | 0.04em |

### A.2 控件尺寸

| 控件 | 高度 | 圆角 |
|---|---|---|
| 输入框 | 46px（注册页 43px） | 11px |
| 主按钮 | 48px（注册页 46px） | 11px |
| 次级按钮 | 48px | 11px |
| 记住我复选框 | 15px | 4px |

### A.3 状态色

| 状态 | 描边 | 附加 |
|---|---|---|
| 默认 | `rgba(90,130,200,0.25)` | — |
| 悬停 | `rgba(90,130,200,0.45)` | — |
| 聚焦 | `rgba(34,211,238,0.75)` | `0 0 0 3px rgba(34,211,238,0.12)`、`0 0 22px rgba(124,92,255,0.18)` |
| 错误 | `#ff6b6b` | 错误文案 12px `#ff6b6b` |
| 禁用 | `rgba(90,130,200,0.18)` | 透明度 0.5 |

## 附录 B　背景系统参数

### B.1 底层渐变

```css
background:
  radial-gradient(1300px 900px at 50% 118%, rgba(24, 74, 128, 0.20), transparent 62%),
  radial-gradient(900px 700px at 84% 6%,    rgba(38, 66, 140, 0.10), transparent 66%),
  radial-gradient(760px 560px at 8% 78%,    rgba(26, 88, 120, 0.08), transparent 68%),
  linear-gradient(180deg, #04060d 0%, #05080f 52%, #020306 100%);
```

### B.2 银河带

| 属性 | 主带 | 核线 |
|---|---|---|
| 位置 | `top: 46%`，左右 `-25%` | `top: 47%` |
| 高度 | `34vh` | `9vh` |
| 变换 | `rotate(-17deg) translateY(-50%)` | 同左 |
| 模糊 | `34px` | `18px` |
| 峰值色 | `rgba(200,225,255,0.14)` | `rgba(225,240,255,0.16)` |
| 动画 | `bandDrift 38s alternate` | `26s reverse` |

### B.3 尘埃云

| 元素 | 尺寸 | 位置 | 颜色 | 动画 |
|---|---|---|---|---|
| `.d1` | 44vw × 30vw | 左下 | `rgba(40,80,170,0.34)` | `drift1 74s` |
| `.d2` | 38vw × 26vw | 右下 | `rgba(22,110,130,0.26)` | `drift2 92s` |

公共：`blur(90px)`、`mix-blend-mode: screen`、`breathe 22s`（0.42 ↔ 0.62）。

### B.4 星点参数

| 参数 | 值 |
|---|---|
| 数量 | `min(round(W×H/6200), 480)` |
| 带内占比 | 58% |
| 带中心线 | `bandY = H×0.46 − (x/W−0.5)×H×0.34` |
| 带内偏移 | 高斯，σ ≈ `H×0.075` |
| 深度 | `random^1.8` |
| 半径 | `0.3 + depth×1.35` |
| 基础透明度 | `0.18 + depth×0.5` |
| 闪烁 | `0.65 + 0.35×sin(t×tws + tw)` |
| 色温分布 | 白 72% / `#bad4ff` 21% / `#ffe8d6` 7% |
| 星芒比例 | 2.2%，长度 `5 + depth×9` |

### B.5 流星

| 参数 | 值 |
|---|---|
| 触发概率 | 0.009 / 帧 |
| 同屏上限 | 3 |
| 速度 | `vx = ±(5~8)`，`vy = 1.6~3.0` |
| 生命周期 | 70~110 帧 |
| 拖尾 | 速度 × 9 的线性渐变 |
| 头部 | 9px 径向光晕 |

## 附录 C　原型与预览

| 文件 | 用途 |
|---|---|
| `murphy-workstation/design/login.html` | 视觉与交互的唯一基准实现 |
| `murphy-workstation/design/desktop.html` | 1440×900 定尺寸预览 |
| `murphy-workstation/design/mobile.html` | 390×844 定尺寸预览 |
| `murphy-workstation/design/screenshots/` | 设计评审截图 |

## 附录 D　实现决策记录

记录实现阶段对 spec 未明确之处的技术决策，供后续维护追溯。

### D.1 前端

| 编号 | 决策 | 理由 |
|---|---|---|
| FE-D1 | 登录/注册/天气使用**裸 axios 实例**（`api/raw.js`），绕开 `http.js` 全局拦截器 | 否则业务错误会被拦截器转成 ElMessage，且 401 会被改写为「登录已过期」，破坏 FR-LGN-004 的分支处理 |
| FE-D2 | 错误提示渲染在**卡片内**（`.alert` + `role="alert"`） | 满足 CON-01（不受 Element Plus 皮肤影响），且便于 E2E 断言 |
| FE-D3 | 表单原语（`.field/.control/.btn/.alert`）抽到 `styles/login-ui.css` 共用 | 保证两个面板像素一致，且单文件 <300 行（NFR-MAINT-002） |
| FE-D4 | 深色底通过 `body.mws-login-active` 类切换 | 避免 SFC 全局样式在生产构建中被静态合并后污染工作台页面 |
| FE-D5 | 页面滚动由 `.login-page`（fixed + overflow-y:auto）承担 | 等价于 FR-RSP-004，且不依赖 body 高度 |
| FE-D6 | 扫描线终点改为 `calc(100% - 1px)` | 防止给卡片贡献 1px 溢出 |
| FE-D7 | 天气图标按状况本地映射 4 套内联 SVG | 遵守 CON-03（零外部依赖），不引图标库 |
| FE-D8 | `BrandMark.vue` 单独成组件 | spec §6.1 组件树已列出，便于复用于其他页面 |

### D.2 后端

| 编号 | 决策 | 理由 |
|---|---|---|
| BE-D1 | `errorCode` 以 `@JsonInclude(NON_NULL)` 挂在 `ApiResponse` | 成功响应不出现该字段，不破坏既有接口消费方 |
| BE-D2 | 邀请码消费用**条件 UPDATE 原子扣减**（`status=1 AND used_count<max_uses AND 未过期`） | 依靠 InnoDB 行锁防止并发超发；`affected=0` 时重读区分具体原因 |
| BE-D3 | 用户插入与邀请码扣减置于同一 `@Transactional`，扣减在前 | 插入失败（并发重名）时整体回滚，避免邀请码被误扣 |
| BE-D4 | 天气失败采用**60 秒退避 + 陈旧快照容忍 60 分钟**三级降级 | 避免上游故障时每次页面访问都阻塞在 3s 连接 + 8s 读超时上 |
| BE-D5 | `RestTemplate` 传 `URI` 对象而非 String | 避免 `Asia%2FShanghai` 被二次编码为 `%252F` 导致上游 400 |
| BE-D6 | AQI 单独 `try/catch`，失败降级为 `--` | 空气质量是附加信息，不应拖垮主天气数据 |
| BE-D7 | 注册限流为单机内存计数 | 当前单容器部署；多实例前须换分布式限流（已写入 4.2.3 约束） |
| BE-D8 | 初始邀请码首次启动时随机生成（`MWS-` + 8 位，可用 10 次，长期有效），并打印在启动日志中 | 仅用于开箱联调；生产环境应删除或置为禁用 |
| BE-D9 | 定位采用双源并行主备（ip-api 主 / vore.top 备） | 实测 ip-api 单源成功率约 80%（5 次 1 次挂起），单源会导致随机显示错误城市 |
| BE-D10 | 定位请求统一带浏览器 UA | 备源防护层直接拒绝 Java 默认 UA（403 / error 1010） |
| BE-D11 | 主源地名非中文时改用备源中文名 | 主源对小地名返回英文音译（如 Shizishan），中文界面不可接受 |

---

**文档结束**
