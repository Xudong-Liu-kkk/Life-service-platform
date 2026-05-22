# Group Package Wallet Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add merchant group-package sales and wallet recharge/payment so users can buy packages with eligible coupons and wallet balance.

**Architecture:** Add package/order/wallet tables and focused services. Package order payment is transactional: validate order, validate coupon, debit wallet, write wallet transaction, mark coupon used, update order paid.

**Tech Stack:** Spring Boot 3, MyBatis-Plus, H2/MySQL DDL, Vue 3, Vant, Axios.

---

### Task 1: Backend Core

**Files:**
- Create: `src/main/java/com/example/entity/GroupPackage.java`
- Create: `src/main/java/com/example/entity/GroupPackageOrder.java`
- Create: `src/main/java/com/example/entity/Wallet.java`
- Create: `src/main/java/com/example/entity/WalletTransaction.java`
- Create: `src/main/java/com/example/dto/GroupPackageCreateDTO.java`
- Create: `src/main/java/com/example/dto/GroupPackageOrderPayDTO.java`
- Create: `src/main/java/com/example/dto/WalletRechargeDTO.java`
- Create: `src/main/java/com/example/vo/GroupPackageVO.java`
- Create: `src/main/java/com/example/vo/GroupPackageOrderVO.java`
- Create: `src/main/java/com/example/vo/WalletVO.java`
- Create: `src/main/java/com/example/mapper/GroupPackageMapper.java`
- Create: `src/main/java/com/example/mapper/GroupPackageOrderMapper.java`
- Create: `src/main/java/com/example/mapper/WalletMapper.java`
- Create: `src/main/java/com/example/mapper/WalletTransactionMapper.java`
- Create: `src/main/java/com/example/service/GroupPackageService.java`
- Create: `src/main/java/com/example/service/WalletService.java`
- Create: `src/main/java/com/example/service/impl/GroupPackageServiceImpl.java`
- Create: `src/main/java/com/example/service/impl/WalletServiceImpl.java`
- Modify: `src/main/resources/sql/schema.sql`
- Modify: `src/test/resources/sql/schema-h2.sql`
- Test: `src/test/java/com/example/GroupPackageWalletServiceTest.java`

- [ ] Write failing service tests for create package, create pending order, recharge wallet, pay with coupon.
- [ ] Add entities, mappers, DTOs, VOs.
- [ ] Implement wallet recharge/debit and group package order payment transaction.
- [ ] Run `mvn -Dtest=GroupPackageWalletServiceTest test`.

### Task 2: Backend APIs

**Files:**
- Create: `src/main/java/com/example/controller/GroupPackageController.java`
- Create: `src/main/java/com/example/controller/WalletController.java`
- Modify: `src/main/java/com/example/service/CouponService.java`
- Modify: `src/main/java/com/example/service/impl/CouponServiceImpl.java`
- Test: extend `src/test/java/com/example/GroupPackageWalletServiceTest.java`

- [ ] Expose merchant package CRUD/list and user order/pay APIs.
- [ ] Expose wallet balance, recharge, transaction APIs.
- [ ] Add coupon query for package payment eligibility.

### Task 3: Frontend

**Files:**
- Create: `frontend-user/src/api/groupPackage.js`
- Create: `frontend-user/src/api/wallet.js`
- Create: `frontend-user/src/views/PackageManage.vue`
- Create: `frontend-user/src/views/PackageOrderPay.vue`
- Create: `frontend-user/src/views/MyWallet.vue`
- Modify: `frontend-user/src/views/Profile.vue`
- Modify: `frontend-user/src/views/MerchantDetail.vue`
- Modify: `frontend-user/src/router/index.js`

- [ ] Add wallet entry and wallet recharge page.
- [ ] Add package management entry from merchant coupon/manage flow.
- [ ] Show packages on merchant detail, create pending order on buy.
- [ ] Add package order pay page with eligible coupon selector and wallet payment.
- [ ] Run `npm run build` in `frontend-user`.
