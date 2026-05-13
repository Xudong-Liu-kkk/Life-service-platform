# 生活服务平台 v1.0 设计文档

**日期：** 2026-05-13  
**状态：** 待审核

---

## 1. 项目概述

构建类大众点评的生活服务平台。v1.0 实现核心闭环：用户系统 → 商家管理 → 评价评分。

## 2. 技术选型

| 层级 | 技术 | 说明 |
|------|------|------|
| 后端框架 | Spring Boot 3.x | Java 21 |
| 数据库 | MySQL 8.x | 业务数据 |
| 缓存 | Redis 7.x | refresh_token、验证码、会话 |
| 前端 | Vue 3 + Vant UI | 移动端 UI 组件库 |
| 前端状态 | Pinia + Vue Router | 状态管理 + 路由 |
| 前端 HTTP | Axios | 请求封装、拦截器 |
| 部署 | nginx | 前端静态文件 + API 反向代理 |
| 构建 | Maven (后端) / Vite (前端) | 独立构建 |

## 3. 后端架构

### 3.1 项目结构（单体 + 模块化包）

```
backend/src/main/java/com/example/
├── common/
│   ├── Result.java            # 统一响应体 {code, message, data}
│   ├── BusinessException.java # 业务异常
│   └── BaseEntity.java        # 公共字段
├── config/
│   ├── SecurityConfig.java    # JWT 拦截、CORS
│   └── RedisConfig.java       # Redis 序列化配置
├── module/
│   ├── user/                  # 用户模块
│   │   ├── controller/
│   │   │   └── UserController.java
│   │   ├── service/
│   │   │   ├── UserService.java          # 接口
│   │   │   └── impl/
│   │   │       └── UserServiceImpl.java  # 实现类
│   │   ├── mapper/
│   │   │   └── UserMapper.java           # MyBatis-Plus Mapper
│   │   ├── entity/
│   │   │   └── User.java                 # 数据库实体
│   │   ├── dto/
│   │   │   ├── LoginDTO.java             # 登录请求参数
│   │   │   └── RegisterDTO.java          # 注册请求参数
│   │   └── vo/
│   │       └── UserVO.java               # 返回给前端的视图对象
│   ├── merchant/              # 商家模块 (v1.1)
│   └── review/                # 评价模块 (v1.2)
└── LifeServiceApplication.java
```

### 3.2 API 设计（统一前缀 /api）

#### 用户系统

| 方法 | 路径 | 说明 | 认证 |
|------|------|------|------|
| POST | `/api/user/register` | 手机号注册 | 否 |
| POST | `/api/user/login` | 登录，返回双 token | 否 |
| GET | `/api/user/profile` | 查看个人信息 | 是 |
| PUT | `/api/user/profile` | 修改个人信息 | 是 |
| POST | `/api/user/avatar` | 上传头像 | 是 |

#### 统一响应格式

```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

错误码：
- `200` — 成功
- `401` — 未认证
- `403` — 无权限
- `400` — 参数错误
- `500` — 服务端错误

## 4. 数据库设计

### 4.1 user 表

```sql
CREATE TABLE `user` (
    `id`          BIGINT        AUTO_INCREMENT PRIMARY KEY,
    `username`    VARCHAR(50)   NOT NULL UNIQUE COMMENT '用户名',
    `password`    VARCHAR(255)  NOT NULL             COMMENT '密码，BCrypt 加密',
    `phone`       VARCHAR(20)   NOT NULL UNIQUE COMMENT '手机号',
    `avatar`      VARCHAR(500)  DEFAULT NULL         COMMENT '头像URL',
    `role`        TINYINT       NOT NULL DEFAULT 0   COMMENT '0=普通用户, 1=商家, 2=管理员',
    `status`      TINYINT       NOT NULL DEFAULT 0   COMMENT '0=正常, 1=禁用',
    `created_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX `idx_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';
```

## 5. 认证方案

### 混合 Token 方案

```
登录 → 返回双 token：
       ├── access_token   (JWT, 30 分钟, 含 userId+role, 不查 Redis)
       └── refresh_token  (UUID, 7 天, 存 Redis: "refresh:{userId}" → token)

每个请求 → 带 access_token → 验 JWT 签名 (零 Redis 查询)

access_token 过期 → 用 refresh_token 换新 access_token
                   → 查 Redis 验证 refresh_token

踢人/封号 → 删 Redis 中的 refresh_token
            → 30 分钟后 access_token 自然过期
```

## 6. 前端设计

### 6.1 页面路由

| 路由 | 页面 | 说明 |
|------|------|------|
| `/login` | 登录页 | 手机号 + 密码 |
| `/register` | 注册页 | 手机号 + 密码 + 验证码（初期固定码） |
| `/` | 首页 | 登录后欢迎页，后续放商家列表 |
| `/profile` | 个人中心 | 查看/编辑资料、上传头像 |

### 6.2 前端结构

```
frontend/src/
├── api/
│   ├── request.js      # Axios 实例 + 拦截器（自动带 token、过期刷新）
│   └── user.js         # 用户 API 调用
├── router/
│   └── index.js        # 路由配置 + 导航守卫
├── stores/
│   └── user.js         # Pinia 用户状态
├── views/
│   ├── Login.vue
│   ├── Register.vue
│   ├── Home.vue
│   └── Profile.vue
├── App.vue
└── main.js
```

### 6.3 导航守卫逻辑

```
router.beforeEach:
  - 无 token → 跳转 /login（白名单除外）
  - 有 token → 允许通过
```

## 7. 非功能需求

- **密码安全：** BCrypt 加密，强制最少 6 位
- **API 安全：** CORS 白名单、JWT 拦截器、请求参数校验
- **扩展性：** `module/` 包结构为后续拆分微服务预留

## 8. 后续版本规划

- v1.1: 商家管理模块
- v1.2: 评价评分模块
- v1.3: 搜索发现
- v1.4: 优惠券团购
- v1.5: 预约排队
- v1.6: 社交互动
- v1.7: 管理后台

## 9. 待定决策

- MyBatis-Plus vs JPA：实现时根据团队偏好选择，推荐 MyBatis-Plus（更适合复杂查询）
- 验证码服务：初期用固定验证码（如"1234"），后续接入阿里云/腾讯云短信
- 文件存储：头像初期存本地磁盘，后续迁移到 OSS
