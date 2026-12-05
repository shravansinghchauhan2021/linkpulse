CREATE TABLE short_links (
    id           BIGINT        NOT NULL AUTO_INCREMENT,
    code         VARCHAR(32)   NOT NULL,
    original_url VARCHAR(2048) NOT NULL,
    created_at   DATETIME(3)   NOT NULL,
    expires_at   DATETIME(3)   NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_short_links_code (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE click_events (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    code       VARCHAR(32)  NOT NULL,
    clicked_at DATETIME(3)  NOT NULL,
    referrer   VARCHAR(255) NULL,
    user_agent VARCHAR(255) NULL,
    PRIMARY KEY (id),
    KEY idx_click_events_code_time (code, clicked_at),
    CONSTRAINT fk_click_events_code FOREIGN KEY (code) REFERENCES short_links (code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
