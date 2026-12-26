CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    name VARCHAR(120) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'FAN',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS matches (
    id VARCHAR(64) PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    team_a VARCHAR(80) NOT NULL,
    team_b VARCHAR(80) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'LIVE',
    current_innings INT NOT NULL DEFAULT 1,
    total_runs INT NOT NULL DEFAULT 0,
    wickets INT NOT NULL DEFAULT 0,
    legal_balls INT NOT NULL DEFAULT 0,
    last_seq INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS ball_events (
    id BIGSERIAL PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    seq INT NOT NULL,
    innings INT NOT NULL,
    over_number INT NOT NULL,
    ball_in_over INT NOT NULL,
    batter VARCHAR(100) NOT NULL,
    bowler VARCHAR(100) NOT NULL,
    runs INT NOT NULL,
    extras INT NOT NULL DEFAULT 0,
    extra_type VARCHAR(20),
    is_legal BOOLEAN NOT NULL DEFAULT TRUE,
    is_wicket BOOLEAN NOT NULL DEFAULT FALSE,
    wicket_type VARCHAR(40),
    commentary TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    UNIQUE (match_id, seq)
);

CREATE INDEX IF NOT EXISTS idx_ball_events_match_seq ON ball_events(match_id, seq);

CREATE TABLE IF NOT EXISTS predictions (
    id BIGSERIAL PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    innings INT NOT NULL,
    over_number INT NOT NULL,
    bucket VARCHAR(10) NOT NULL,
    points_awarded INT,
    scored BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    UNIQUE (match_id, user_id, innings, over_number)
);

CREATE TABLE IF NOT EXISTS chat_messages (
    id BIGSERIAL PRIMARY KEY,
    match_id VARCHAR(64) NOT NULL REFERENCES matches(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_name VARCHAR(120) NOT NULL,
    text TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_chat_messages_match ON chat_messages(match_id, created_at DESC);

INSERT INTO matches (id, title, team_a, team_b, status, current_innings, total_runs, wickets, legal_balls, last_seq)
VALUES ('demo', 'IND vs AUS — Demo T20', 'IND', 'AUS', 'LIVE', 1, 0, 0, 0, 0)
ON CONFLICT (id) DO NOTHING;
