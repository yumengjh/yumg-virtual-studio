CREATE TABLE IF NOT EXISTS users (
    id TEXT PRIMARY KEY,
    email TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    display_name TEXT NOT NULL,
    role TEXT NOT NULL DEFAULT 'USER',
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS credit_accounts (
    user_id TEXT PRIMARY KEY REFERENCES users(id),
    available INTEGER NOT NULL DEFAULT 0,
    held INTEGER NOT NULL DEFAULT 0,
    lifetime_granted INTEGER NOT NULL DEFAULT 0,
    lifetime_spent INTEGER NOT NULL DEFAULT 0,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS credit_ledger (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES users(id),
    session_id TEXT,
    kind TEXT NOT NULL,
    amount INTEGER NOT NULL,
    idempotency_key TEXT NOT NULL UNIQUE,
    metadata_json TEXT NOT NULL DEFAULT '{}',
    created_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS scene_templates (
    id TEXT PRIMARY KEY,
    slug TEXT NOT NULL UNIQUE,
    name TEXT NOT NULL,
    description TEXT NOT NULL,
    prompt_template TEXT NOT NULL,
    enabled INTEGER NOT NULL DEFAULT 1,
    cost_per_minute INTEGER NOT NULL DEFAULT 10,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS studio_sessions (
    id TEXT PRIMARY KEY,
    user_id TEXT NOT NULL REFERENCES users(id),
    scene_id TEXT NOT NULL REFERENCES scene_templates(id),
    provider TEXT NOT NULL,
    provider_session_id TEXT,
    state TEXT NOT NULL,
    reserved_credits INTEGER NOT NULL DEFAULT 0,
    spent_credits INTEGER NOT NULL DEFAULT 0,
    idempotency_key TEXT NOT NULL UNIQUE,
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    closed_at TEXT
);

CREATE INDEX IF NOT EXISTS idx_sessions_user_created ON studio_sessions(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ledger_user_created ON credit_ledger(user_id, created_at DESC);

INSERT OR IGNORE INTO scene_templates(id, slug, name, description, prompt_template, cost_per_minute, created_at, updated_at)
VALUES
 ('scene-character', 'character-replace', '角色替换', '把实时画面中的人物替换为指定角色。', 'Keep the motion and camera framing. Replace the character with {{character}}.', 12, datetime('now'), datetime('now')),
 ('scene-outfit', 'virtual-outfit', '虚拟换衣', '在保持动作和光照的同时替换服装。', 'Keep face, pose and lighting. Change the outfit to {{outfit}}.', 10, datetime('now'), datetime('now')),
 ('scene-style', 'style-shift', '风格切换', '将画面转化为指定视觉风格。', 'Preserve identity and motion. Apply the visual style {{style}}.', 8, datetime('now'), datetime('now'));
