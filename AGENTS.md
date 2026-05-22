# Life Service Platform Agent Notes

## Project Shape

- Backend: Spring Boot 3.4, Java 21, MyBatis-Plus, MySQL, Redis, RabbitMQ.
- Frontend: `frontend-user`, Vue 3 + Vite + Vant.
- Tests: Spring Boot tests use H2 with `src/test/resources/sql/schema-h2.sql`.
- Keep the project as a single Maven module for now. Prefer clearer package boundaries and domain services before considering Maven multi-module splitting.

## Common Commands

- Backend targeted tests: `mvn "-Dtest=GroupPackageWalletServiceTest,SeckillPaymentServiceTest,ReviewServiceTest" test`
- Backend single test class: `mvn "-Dtest=ClassName" test`
- Frontend build: run `npm run build` from `frontend-user`
- Remove generated frontend build output after verification: `Remove-Item -LiteralPath frontend-user\dist -Recurse -Force`

## Business Rules

- Seckill coupons are coupon assets, not store verification orders.
- Group package orders are the real consumption orders. Merchant-side verification only applies to group package orders.
- Seckill flow: grab coupon, create seckill order asynchronously, pay seckill price, issue `user_coupon`.
- Group package flow: confirm package order, optionally select a usable coupon, submit order, pay by wallet, merchant verifies after consumption.
- Reviews require a used group package order. A paid seckill coupon alone does not grant review eligibility.
- Order status uses `OrderStatus`: `PENDING`, `PAID`, `CANCELLED`, `REFUNDED`, `USED`. `USED` is meaningful for group package orders.

## Design Conventions

- Keep controller methods thin. Put business rules in services.
- Prefer domain services for shared rules:
  - Wallet/payment debit, refund, and transaction creation should live in one wallet/payment domain service.
  - Coupon usability, consume, and restore logic should live in one coupon domain service.
- Avoid duplicating wallet or coupon state transitions in feature services.
- Use optimistic updates for money, coupon, stock, and order status transitions.
- For list pages, avoid N+1 VO assembly. Batch-load related data into maps when touching list queries.
- Add concise comments for non-obvious business decisions, especially around cache flow, MQ/Canal sync, list/detail cache separation, and seckill/coupon/order semantics.
- When a method has nested branches or multiple cache layers, leave a short comment at each decision point so the flow can be read top-down without mental backtracking.

## Safety

- The worktree may contain many user or generated changes. Do not revert unrelated edits.
- After backend behavior changes, remind the user to restart the backend.
- Do not commit unless the user explicitly asks.
