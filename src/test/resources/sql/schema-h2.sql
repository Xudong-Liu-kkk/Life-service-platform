CREATE TABLE IF NOT EXISTS user (
    id          BIGINT       AUTO_INCREMENT PRIMARY KEY,
    username    VARCHAR(50)  NOT NULL,
    password    VARCHAR(255) NOT NULL,
    phone       VARCHAR(20)  NOT NULL,
    avatar      VARCHAR(500) DEFAULT NULL,
    role        TINYINT      NOT NULL DEFAULT 0,
    status      TINYINT      NOT NULL DEFAULT 0,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (phone),
    UNIQUE (username)
);

CREATE TABLE IF NOT EXISTS wallet (
    id          BIGINT        AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT        NOT NULL,
    balance     DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    created_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id)
);

CREATE TABLE IF NOT EXISTS wallet_transaction (
    id            BIGINT        AUTO_INCREMENT PRIMARY KEY,
    wallet_id     BIGINT        NOT NULL,
    user_id       BIGINT        NOT NULL,
    type          TINYINT       NOT NULL,
    amount        DECIMAL(10,2) NOT NULL,
    balance_after DECIMAL(10,2) NOT NULL,
    order_id      BIGINT        DEFAULT NULL,
    remark        VARCHAR(200)  DEFAULT NULL,
    created_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS group_package (
    id             BIGINT        AUTO_INCREMENT PRIMARY KEY,
    merchant_id    BIGINT        NOT NULL,
    title          VARCHAR(100)  NOT NULL,
    content        TEXT          NOT NULL,
    original_price DECIMAL(10,2) NOT NULL,
    sale_price     DECIMAL(10,2) NOT NULL,
    stock          INT           NOT NULL DEFAULT 0,
    sold_count     INT           NOT NULL DEFAULT 0,
    start_time     TIMESTAMP     NOT NULL,
    end_time       TIMESTAMP     NOT NULL,
    status         TINYINT       NOT NULL DEFAULT 1,
    created_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS group_package_order (
    id              BIGINT        NOT NULL PRIMARY KEY,
    package_id      BIGINT        NOT NULL,
    merchant_id     BIGINT        NOT NULL,
    user_id         BIGINT        NOT NULL,
    user_coupon_id  BIGINT        DEFAULT NULL,
    package_amount  DECIMAL(10,2) NOT NULL,
    discount_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    pay_amount      DECIMAL(10,2) NOT NULL,
    status          TINYINT       NOT NULL DEFAULT 0,
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS category (
    id          BIGINT       AUTO_INCREMENT PRIMARY KEY,
    name        VARCHAR(50)  NOT NULL,
    icon        VARCHAR(500) DEFAULT NULL,
    sort_order  INT          NOT NULL DEFAULT 0,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS merchant (
    id              BIGINT       AUTO_INCREMENT PRIMARY KEY,
    name            VARCHAR(100) NOT NULL,
    category_id     BIGINT       NOT NULL,
    address         VARCHAR(300) NOT NULL,
    phone           VARCHAR(20)  NOT NULL,
    opening_time    TIME         DEFAULT NULL,
    closing_time    TIME         DEFAULT NULL,
    description     TEXT         DEFAULT NULL,
    cover_image     VARCHAR(500) DEFAULT NULL,
    images          VARCHAR(2000) DEFAULT NULL,
    latitude        DECIMAL(10,7) NOT NULL,
    longitude       DECIMAL(10,7) NOT NULL,
    user_id         BIGINT       NOT NULL,
    status          TINYINT      NOT NULL DEFAULT 0,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_category_id (category_id)
);

CREATE TABLE IF NOT EXISTS review (
    id           BIGINT        AUTO_INCREMENT PRIMARY KEY,
    user_id      BIGINT        NOT NULL,
    merchant_id  BIGINT        NOT NULL,
    rating       TINYINT       NOT NULL,
    content      TEXT          DEFAULT NULL,
    images       VARCHAR(2000) DEFAULT NULL,
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_merchant_id (merchant_id)
);

CREATE TABLE IF NOT EXISTS search_keyword (
    id           BIGINT       AUTO_INCREMENT PRIMARY KEY,
    keyword      VARCHAR(50)  NOT NULL,
    search_count INT          NOT NULL DEFAULT 0,
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (keyword)
);

CREATE TABLE IF NOT EXISTS coupon (
    id             BIGINT        AUTO_INCREMENT PRIMARY KEY,
    merchant_id    BIGINT        NOT NULL,
    title          VARCHAR(100)  NOT NULL,
    type           TINYINT       NOT NULL,
    coupon_type    TINYINT       NOT NULL DEFAULT 0,
    discount_value DECIMAL(10,2) NOT NULL,
    threshold      DECIMAL(10,2) DEFAULT 0,
    start_time     TIMESTAMP     NOT NULL,
    end_time       TIMESTAMP     NOT NULL,
    status         TINYINT       NOT NULL DEFAULT 1,
    description    TEXT          DEFAULT NULL,
    created_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS seckill_coupon (
    id             BIGINT        AUTO_INCREMENT PRIMARY KEY,
    coupon_id      BIGINT        NOT NULL,
    seckill_price  DECIMAL(10,2) NOT NULL,
    total_qty      INT           NOT NULL,
    remaining_qty  INT           NOT NULL,
    start_time     TIMESTAMP     NOT NULL,
    end_time       TIMESTAMP     NOT NULL,
    status         TINYINT       NOT NULL DEFAULT 2,
    created_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS seckill_order (
    id                BIGINT        NOT NULL PRIMARY KEY,
    coupon_id         BIGINT        NOT NULL,
    seckill_coupon_id BIGINT        NOT NULL,
    user_id           BIGINT        NOT NULL,
    seckill_price     DECIMAL(10,2) NOT NULL,
    status            TINYINT       NOT NULL DEFAULT 0,
    created_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS user_coupon (
    id          BIGINT       AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT       NOT NULL,
    coupon_id   BIGINT       NOT NULL,
    status      TINYINT      NOT NULL DEFAULT 0,
    code        VARCHAR(32)  NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    used_at     TIMESTAMP    DEFAULT NULL,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (code)
);

CREATE TABLE IF NOT EXISTS booking (
    id            BIGINT       AUTO_INCREMENT PRIMARY KEY,
    merchant_id   BIGINT       NOT NULL,
    user_id       BIGINT       NOT NULL,
    booking_time  TIMESTAMP    NOT NULL,
    guest_count   INT          NOT NULL DEFAULT 1,
    contact_name  VARCHAR(50)  NOT NULL,
    contact_phone VARCHAR(20)  NOT NULL,
    remark        VARCHAR(500) DEFAULT NULL,
    status        TINYINT      NOT NULL DEFAULT 0,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS post (
    id           BIGINT        AUTO_INCREMENT PRIMARY KEY,
    user_id      BIGINT        NOT NULL,
    merchant_id  BIGINT        DEFAULT NULL,
    title        VARCHAR(200)  NOT NULL,
    content      TEXT          NOT NULL,
    cover_image  VARCHAR(500)  DEFAULT NULL,
    images       VARCHAR(3000) DEFAULT NULL,
    view_count   INT           NOT NULL DEFAULT 0,
    like_count   INT           NOT NULL DEFAULT 0,
    status       TINYINT       NOT NULL DEFAULT 1,
    created_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS post_like (
    id         BIGINT    AUTO_INCREMENT PRIMARY KEY,
    user_id    BIGINT    NOT NULL,
    post_id    BIGINT    NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, post_id)
);

CREATE TABLE IF NOT EXISTS follow (
    id          BIGINT    AUTO_INCREMENT PRIMARY KEY,
    follower_id BIGINT    NOT NULL,
    followee_id BIGINT    NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (follower_id, followee_id)
);

CREATE TABLE IF NOT EXISTS favorite (
    id          BIGINT   AUTO_INCREMENT PRIMARY KEY,
    user_id     BIGINT   NOT NULL,
    merchant_id BIGINT   NOT NULL,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, merchant_id)
);
