
CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id VARCHAR(36) UNIQUE NOT NULL,
    "name" VARCHAR(255) NOT NULL,
    profile_picture_url VARCHAR(255) NULL,
    email VARCHAR(255) UNIQUE NULL,
    role VARCHAR(32) NULL
);

CREATE TABLE IF NOT EXISTS resumes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id VARCHAR(64) NOT NULL,
    original_file_name VARCHAR(255) NOT NULL,
    stored_file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(150) NOT NULL,
    size_bytes BIGINT NOT NULL,
    uploaded_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS job_postings (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id VARCHAR(32) NOT NULL, -- user who created it
    job_name VARCHAR(32) NOT NULL, -- position
    company VARCHAR(32) NOT NULL,
    description VARCHAR(512) NOT NULL,
    location VARCHAR(64) NOT NULL, -- address or remote
    category VARCHAR(64) NOT NULL, -- full-time/part-time/contract/internship
    salary VARCHAR(64) NOT NULL, -- could be a range
    date_created TIMESTAMP NOT NULL,
    deadline TIMESTAMP NOT NULL,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    deadline_alerted BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE IF NOT EXISTS job_applications (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    job_posting_id INTEGER NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    resume_id INTEGER NOT NULL,
    status VARCHAR(32) NOT NULL,
    applied_at TIMESTAMP NOT NULL,
    interview_time_slot TIMESTAMP,
    interview_alerted BOOLEAN NOT NULL DEFAULT FALSE,
    notes TEXT NULL,
    UNIQUE (job_posting_id, user_id)
);

CREATE TABLE IF NOT EXISTS saved_jobs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id VARCHAR(64) NOT NULL,
    job_posting_id INTEGER NOT NULL,
    saved_at TIMESTAMP NOT NULL,
    UNIQUE (user_id, job_posting_id)
);

CREATE TABLE IF NOT EXISTS notifications (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER NOT NULL,
    notification_type VARCHAR(32),
    job_posting_id INTEGER,
    job_name VARCHAR(32),
    date_sent TIMESTAMP NOT NULL,
    has_been_read BOOLEAN NOT NULL
);