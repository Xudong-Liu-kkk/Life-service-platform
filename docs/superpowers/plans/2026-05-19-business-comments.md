# Business Comment Cleanup Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add concise, useful comments to the main business flows so the merchant, search, coupon, order, review, cache, and sync logic can be read top-down without guessing.

**Architecture:** Keep the code behavior unchanged. Add comments only at non-obvious decision points: cache lookup/fallback, ES/DB fallback, GEO search fallback, coupon and order state transitions, review eligibility, and MQ/cache invalidation. Favor short explanatory comments over broad narration.

**Tech Stack:** Spring Boot, MyBatis-Plus, Redis, RabbitMQ, Elasticsearch, Caffeine.

---

### Task 1: Comment merchant/cache/sync flow

**Files:**
- Modify: `src/main/java/com/example/service/impl/MerchantServiceImpl.java`
- Modify: `src/main/java/com/example/service/impl/MerchantDetailCacheServiceImpl.java`
- Modify: `src/main/java/com/example/service/impl/MerchantListCacheServiceImpl.java`
- Modify: `src/main/java/com/example/listener/MerchantSyncListener.java`

- [ ] **Step 1: Add comments at cache hit/miss, GEO fallback, and invalidation points**

```java
// Example target style:
// 列表页先查缓存：同一组筛选条件会反复访问，先挡住最热的分页请求。
// 附近列表分两层：Redis GEO 只负责找“附近有哪些商户 ID”，MerchantVO 仍复用详情缓存。
// 商户基础信息、评价和搜索索引变更后，详情缓存和列表缓存都要一起失效。
```

- [ ] **Step 2: Verify the merchant/search code still compiles conceptually after comment-only edits**

Run: `mvn -DskipTests compile`
Expected: compile succeeds

### Task 2: Comment search flow

**Files:**
- Modify: `src/main/java/com/example/service/impl/SearchServiceImpl.java`

- [ ] **Step 1: Add comments on ES preference, DB fallback, suggestion assembly, and search card shaping**

```java
// Example target style:
// 商户结果优先走 ES；如果 ES 不可用，再回退数据库。
// 搜索建议先用历史热词，再补商户名称联想，保证输入框联想既常用又贴近商户。
// 搜索卡片尽量自己带齐展示字段，避免结果页再回表补字段。
```

- [ ] **Step 2: Verify the search code still compiles conceptually after comment-only edits**

Run: `mvn -DskipTests compile`
Expected: compile succeeds

### Task 3: Comment coupon/order/review flow

**Files:**
- Modify: `src/main/java/com/example/service/impl/CouponServiceImpl.java`
- Modify: `src/main/java/com/example/service/impl/GroupPackageServiceImpl.java`
- Modify: `src/main/java/com/example/service/impl/ReviewServiceImpl.java`

- [ ] **Step 1: Add comments on ownership checks, coupon usage, stock transitions, payment/refund, and review eligibility**

```java
// Example target style:
// 只有团购订单被商家核销后才代表真实到店消费；秒杀券只是下单时的优惠工具。
// 支付成功后先更新订单状态，再扣钱包、再核销优惠券，避免重复支付和重复消费。
// 我的优惠券需要返回 user_coupon 的状态，便于前端区分待使用/已使用。
```

- [ ] **Step 2: Verify the order/coupon/review code still compiles conceptually after comment-only edits**

Run: `mvn -DskipTests compile`
Expected: compile succeeds

### Task 4: Comment controller entry points

**Files:**
- Modify: `src/main/java/com/example/controller/MerchantController.java`
- Modify: `src/main/java/com/example/controller/CouponController.java`
- Modify: `src/main/java/com/example/controller/FollowController.java`
- Modify: `src/main/java/com/example/controller/FavoriteController.java`

- [ ] **Step 1: Add short comments that explain each public API is an entry point to the corresponding service flow**

```java
// Example target style:
// 商家列表入口：分页 + 筛选条件都收敛到 MerchantService，控制器只负责参数接收。
// 商家优惠券列表：公开接口，登录态只用于判断“是否已领取”。
```

- [ ] **Step 2: Verify controller files remain comment-only changes**

Run: `mvn -DskipTests compile`
Expected: compile succeeds

### Task 5: Quick self-check

**Files:**
- Review all modified files

- [ ] **Step 1: Scan for overly verbose or duplicate comments and trim them**
- [ ] **Step 2: Make sure the comments explain why, not what**
- [ ] **Step 3: Confirm no business logic changed**
