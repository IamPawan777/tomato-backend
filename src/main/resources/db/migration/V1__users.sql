CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    email         VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    TIMESTAMP(6) NOT NULL
);

CREATE TABLE riders (
    user_id       BIGINT NOT NULL PRIMARY KEY,
    capacity      INT    NOT NULL,
    active_orders INT    NOT NULL DEFAULT 0,
    CONSTRAINT fk_riders_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT chk_riders_load CHECK (active_orders >= 0 AND active_orders <= capacity)
);

CREATE TABLE restaurants (
    user_id BIGINT NOT NULL PRIMARY KEY,
    lat     DOUBLE NOT NULL,
    lng     DOUBLE NOT NULL,
    CONSTRAINT fk_restaurants_user FOREIGN KEY (user_id) REFERENCES users (id)
);
