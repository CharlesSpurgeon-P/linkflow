CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    email         VARCHAR(255) NOT NULL,
    name          VARCHAR(100) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE short_urls (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    short_code   VARCHAR(30)   CHARACTER SET utf8mb4 COLLATE utf8mb4_bin NOT NULL,
    original_url VARCHAR(2048) NOT NULL,
    custom_alias BIT(1)        NOT NULL,
    active       BIT(1)        NOT NULL,
    expires_at   DATETIME(6)   NULL,
    click_count  BIGINT        NOT NULL DEFAULT 0,
    user_id      BIGINT        NOT NULL,
    created_at   DATETIME(6)   NOT NULL,
    updated_at   DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_short_urls_short_code UNIQUE (short_code),
    CONSTRAINT fk_short_urls_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    INDEX idx_short_urls_user_created (user_id, created_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE click_events (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    short_url_id BIGINT       NOT NULL,
    clicked_at   DATETIME(6)  NOT NULL,
    visitor_hash VARCHAR(64)  NULL,
    referrer     VARCHAR(512) NULL,
    user_agent   VARCHAR(512) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_click_events_short_url FOREIGN KEY (short_url_id) REFERENCES short_urls (id) ON DELETE CASCADE,
    INDEX idx_click_events_url_clicked (short_url_id, clicked_at)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
