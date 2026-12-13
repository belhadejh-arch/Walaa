CREATE TABLE IF NOT EXISTS app_users (
  firebase_uid TEXT PRIMARY KEY,
  email TEXT NOT NULL UNIQUE,
  display_name TEXT NOT NULL DEFAULT '',
  role TEXT NOT NULL DEFAULT 'customer' CHECK (role IN ('customer', 'super_admin')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS merchants (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  logo_url TEXT NOT NULL DEFAULT '',
  phone TEXT NOT NULL DEFAULT '',
  email TEXT NOT NULL DEFAULT '',
  address TEXT NOT NULL DEFAULT '',
  brand_color TEXT NOT NULL DEFAULT '#176B5B',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS loyalty_programs (
  id TEXT PRIMARY KEY,
  merchant_id TEXT NOT NULL REFERENCES merchants(id) ON DELETE CASCADE,
  name TEXT NOT NULL,
  description TEXT NOT NULL DEFAULT '',
  card_type TEXT NOT NULL DEFAULT 'POINTS',
  reward_description TEXT NOT NULL DEFAULT '',
  required_goal INTEGER NOT NULL DEFAULT 100 CHECK (required_goal > 0),
  status TEXT NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'paused')),
  google_class_id TEXT,
  google_review_status TEXT NOT NULL DEFAULT 'NOT_CREATED',
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (merchant_id, name)
);

ALTER TABLE loyalty_programs
  ADD COLUMN IF NOT EXISTS google_review_status TEXT NOT NULL DEFAULT 'NOT_CREATED';

CREATE TABLE IF NOT EXISTS loyalty_cards (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  customer_uid TEXT NOT NULL REFERENCES app_users(firebase_uid) ON DELETE CASCADE,
  program_id TEXT NOT NULL REFERENCES loyalty_programs(id) ON DELETE CASCADE,
  current_points INTEGER NOT NULL DEFAULT 0 CHECK (current_points >= 0),
  current_stamps INTEGER NOT NULL DEFAULT 0 CHECK (current_stamps >= 0),
  total_visits INTEGER NOT NULL DEFAULT 0 CHECK (total_visits >= 0),
  qr_token TEXT NOT NULL UNIQUE,
  apple_serial TEXT NOT NULL UNIQUE,
  apple_auth_token TEXT NOT NULL,
  google_object_id TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE (customer_uid, program_id)
);

CREATE TABLE IF NOT EXISTS loyalty_transactions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  card_id UUID NOT NULL REFERENCES loyalty_cards(id) ON DELETE CASCADE,
  type TEXT NOT NULL CHECK (type IN ('ADD_POINTS', 'RECORD_VISIT', 'REDEEM_REWARD', 'CANCEL')),
  value INTEGER NOT NULL DEFAULT 0,
  reason TEXT NOT NULL DEFAULT '',
  actor_uid TEXT NOT NULL REFERENCES app_users(firebase_uid),
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS apple_device_registrations (
  device_library_identifier TEXT NOT NULL,
  pass_type_identifier TEXT NOT NULL,
  serial_number TEXT NOT NULL REFERENCES loyalty_cards(apple_serial) ON DELETE CASCADE,
  push_token TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  PRIMARY KEY (device_library_identifier, pass_type_identifier, serial_number)
);

CREATE TABLE IF NOT EXISTS wallet_settings (
  singleton BOOLEAN PRIMARY KEY DEFAULT TRUE CHECK (singleton),
  google_issuer_id TEXT NOT NULL DEFAULT '',
  apple_pass_type_id TEXT NOT NULL DEFAULT '',
  apple_team_id TEXT NOT NULL DEFAULT '',
  public_base_url TEXT NOT NULL DEFAULT '',
  updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

INSERT INTO wallet_settings (singleton) VALUES (TRUE) ON CONFLICT (singleton) DO NOTHING;

CREATE TABLE IF NOT EXISTS wallet_integration_errors (
  id BIGSERIAL PRIMARY KEY,
  provider TEXT NOT NULL CHECK (provider IN ('google', 'apple')),
  operation TEXT NOT NULL,
  message TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS wallet_share_tokens (
  token_hash TEXT PRIMARY KEY,
  card_id UUID NOT NULL REFERENCES loyalty_cards(id) ON DELETE CASCADE,
  expires_at TIMESTAMPTZ NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_wallet_cards_customer ON loyalty_cards(customer_uid, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_wallet_transactions_card ON loyalty_transactions(card_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_apple_registrations_serial ON apple_device_registrations(serial_number);
CREATE INDEX IF NOT EXISTS idx_wallet_errors_created ON wallet_integration_errors(created_at DESC);
