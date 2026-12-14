CREATE TABLE IF NOT EXISTS clients (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(120) NOT NULL,
    company    VARCHAR(160),
    email      VARCHAR(160),
    phone      VARCHAR(40),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS translators (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(120) NOT NULL,
    email         VARCHAR(160),
    phone         VARCHAR(40),
    languages     VARCHAR(160) NOT NULL,
    rate_per_word DECIMAL(10,2) NOT NULL DEFAULT 0,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS jobs (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    client_id     INT NOT NULL,
    translator_id INT NULL,
    title         VARCHAR(200) NOT NULL,
    source_lang   VARCHAR(80) NOT NULL,
    target_lang   VARCHAR(80) NOT NULL,
    word_count    INT NOT NULL DEFAULT 0,
    rate_per_word DECIMAL(10,2) NOT NULL DEFAULT 0,
    amount        DECIMAL(12,2) NOT NULL DEFAULT 0,
    status        ENUM('PENDING','IN_PROGRESS','COMPLETED','DELIVERED') NOT NULL DEFAULT 'PENDING',
    due_date      DATE NULL,
    notes         TEXT,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_client FOREIGN KEY (client_id) REFERENCES clients(id),
    CONSTRAINT fk_job_translator FOREIGN KEY (translator_id) REFERENCES translators(id)
);
