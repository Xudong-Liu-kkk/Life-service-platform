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
    business_hours  VARCHAR(100) DEFAULT NULL,
    description     TEXT         DEFAULT NULL,
    cover_image     VARCHAR(500) DEFAULT NULL,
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
