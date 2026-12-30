-- HiEra e-commerce schema (PostgreSQL 18)
-- Idempotent: safe to re-run on startup. Existing payment/ledger tables are preserved.

-- ============================ Platform ============================
CREATE TABLE IF NOT EXISTS outbox_events (
    event_id VARCHAR(64) PRIMARY KEY,
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    topic VARCHAR(128) NOT NULL,
    payload JSONB NOT NULL DEFAULT '{}'::jsonb,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    last_error TEXT,
    occurred_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_outbox_pending ON outbox_events (status, occurred_at) WHERE status = 'PENDING';
CREATE INDEX IF NOT EXISTS idx_outbox_topic ON outbox_events (topic);

CREATE TABLE IF NOT EXISTS idempotency_records (
    scope VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(256) NOT NULL,
    result_ref VARCHAR(128) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (scope, idempotency_key)
);

CREATE TABLE IF NOT EXISTS audit_logs (
    id VARCHAR(64) PRIMARY KEY,
    actor VARCHAR(128),
    action VARCHAR(128) NOT NULL,
    target VARCHAR(128),
    details JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL
);

-- ============================ IAM ============================
CREATE TABLE IF NOT EXISTS users (
    id VARCHAR(64) PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(256) NOT NULL,
    display_name VARCHAR(128),
    member_level VARCHAR(32) NOT NULL DEFAULT 'STANDARD',
    phone_enc TEXT,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_users_username ON users (username);

CREATE TABLE IF NOT EXISTS addresses (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    receiver VARCHAR(128) NOT NULL,
    phone_enc TEXT NOT NULL,
    province VARCHAR(64),
    city VARCHAR(64),
    detail TEXT NOT NULL,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_addresses_user ON addresses (user_id);

CREATE TABLE IF NOT EXISTS roles (
    id VARCHAR(64) PRIMARY KEY,
    code VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_roles_code ON roles (code);

CREATE TABLE IF NOT EXISTS user_roles (
    user_id VARCHAR(64) NOT NULL,
    role_id VARCHAR(64) NOT NULL,
    PRIMARY KEY (user_id, role_id)
);

-- ============================ Catalog (no price) ============================
CREATE TABLE IF NOT EXISTS categories (
    id VARCHAR(64) PRIMARY KEY,
    parent_id VARCHAR(64),
    name VARCHAR(128) NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
);
CREATE INDEX IF NOT EXISTS idx_categories_parent ON categories (parent_id);

CREATE TABLE IF NOT EXISTS brands (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_brands_name ON brands (name);

CREATE TABLE IF NOT EXISTS spus (
    id VARCHAR(64) PRIMARY KEY,
    category_id VARCHAR(64) NOT NULL,
    brand_id VARCHAR(64),
    title VARCHAR(256) NOT NULL,
    description TEXT,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_spus_category ON spus (category_id, status);

CREATE TABLE IF NOT EXISTS skus (
    id VARCHAR(64) PRIMARY KEY,
    spu_id VARCHAR(64) NOT NULL,
    sku_code VARCHAR(128) NOT NULL,
    attributes JSONB NOT NULL DEFAULT '{}'::jsonb,
    status VARCHAR(16) NOT NULL DEFAULT 'DRAFT',
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_skus_code ON skus (sku_code);
CREATE INDEX IF NOT EXISTS idx_skus_spu ON skus (spu_id, status);

-- ============================ Pricing ============================
CREATE TABLE IF NOT EXISTS prices (
    id VARCHAR(64) PRIMARY KEY,
    sku_id VARCHAR(64) NOT NULL,
    member_level VARCHAR(32) NOT NULL DEFAULT 'STANDARD',
    amount NUMERIC(19,4) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'CNY',
    valid_from TIMESTAMPTZ NOT NULL,
    valid_to TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_prices_lookup ON prices (sku_id, member_level, valid_from DESC);

CREATE TABLE IF NOT EXISTS price_snapshots (
    id VARCHAR(64) PRIMARY KEY,
    sku_id VARCHAR(64) NOT NULL,
    price_id VARCHAR(64),
    amount NUMERIC(19,4) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'CNY',
    created_at TIMESTAMPTZ NOT NULL
);

-- ============================ Inventory ============================
CREATE TABLE IF NOT EXISTS inventory (
    sku_id VARCHAR(64) PRIMARY KEY,
    sale_limit BIGINT NOT NULL CHECK (sale_limit >= 0),
    available BIGINT NOT NULL CHECK (available >= 0),
    reserved BIGINT NOT NULL DEFAULT 0 CHECK (reserved >= 0),
    confirmed BIGINT NOT NULL DEFAULT 0 CHECK (confirmed >= 0),
    version BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT ck_inventory_conservation CHECK (sale_limit = available + reserved + confirmed)
);

CREATE TABLE IF NOT EXISTS inventory_reservation (
    id VARCHAR(64) PRIMARY KEY,
    sku_id VARCHAR(64) NOT NULL,
    order_id VARCHAR(64),
    quantity INT NOT NULL CHECK (quantity > 0),
    status VARCHAR(16) NOT NULL DEFAULT 'RESERVED',
    created_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    resolved_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_reservation_order ON inventory_reservation (order_id);
CREATE INDEX IF NOT EXISTS idx_reservation_expiry ON inventory_reservation (status, expires_at);

CREATE TABLE IF NOT EXISTS inventory_ledger (
    id VARCHAR(64) PRIMARY KEY,
    sku_id VARCHAR(64) NOT NULL,
    delta_available BIGINT NOT NULL,
    delta_reserved BIGINT NOT NULL,
    delta_confirmed BIGINT NOT NULL,
    reason VARCHAR(64) NOT NULL,
    ref_id VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_inventory_ledger_sku ON inventory_ledger (sku_id, created_at);

-- ============================ Promotion ============================
CREATE TABLE IF NOT EXISTS promotions (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    type VARCHAR(32) NOT NULL,
    rules JSONB NOT NULL DEFAULT '{}'::jsonb,
    priority INT NOT NULL DEFAULT 0,
    stackable BOOLEAN NOT NULL DEFAULT FALSE,
    valid_from TIMESTAMPTZ NOT NULL,
    valid_to TIMESTAMPTZ NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
);

CREATE TABLE IF NOT EXISTS coupons (
    id VARCHAR(64) PRIMARY KEY,
    promotion_id VARCHAR(64),
    code VARCHAR(64) NOT NULL,
    discount_amount NUMERIC(19,4),
    min_spend NUMERIC(19,4) NOT NULL DEFAULT 0,
    currency CHAR(3) NOT NULL DEFAULT 'CNY',
    total_quantity INT NOT NULL,
    issued_quantity INT NOT NULL DEFAULT 0,
    valid_from TIMESTAMPTZ NOT NULL,
    valid_to TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_coupons_code ON coupons (code);

CREATE TABLE IF NOT EXISTS user_coupons (
    id VARCHAR(64) PRIMARY KEY,
    coupon_id VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    order_id VARCHAR(64),
    status VARCHAR(16) NOT NULL DEFAULT 'AVAILABLE',
    acquired_at TIMESTAMPTZ NOT NULL,
    used_at TIMESTAMPTZ,
    UNIQUE (coupon_id, user_id)
);

-- ============================ Cart ============================
CREATE TABLE IF NOT EXISTS cart_items (
    id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    sku_id VARCHAR(64) NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    selected BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    UNIQUE (user_id, sku_id)
);
CREATE INDEX IF NOT EXISTS idx_cart_user ON cart_items (user_id);

-- ============================ Order ============================
CREATE TABLE IF NOT EXISTS orders (
    id VARCHAR(64) PRIMARY KEY,
    order_no VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    address_snapshot JSONB NOT NULL DEFAULT '{}'::jsonb,
    subtotal NUMERIC(19,4) NOT NULL,
    discount NUMERIC(19,4) NOT NULL DEFAULT 0,
    freight NUMERIC(19,4) NOT NULL DEFAULT 0,
    payable NUMERIC(19,4) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'CNY',
    status VARCHAR(32) NOT NULL,
    idempotency_key VARCHAR(256) NOT NULL,
    paid_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_orders_idempotency ON orders (idempotency_key);
CREATE UNIQUE INDEX IF NOT EXISTS ux_orders_no ON orders (order_no);
CREATE INDEX IF NOT EXISTS idx_orders_user ON orders (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_orders_expiry ON orders (status, expires_at);

CREATE TABLE IF NOT EXISTS order_items (
    id VARCHAR(64) PRIMARY KEY,
    order_id VARCHAR(64) NOT NULL,
    sku_id VARCHAR(64) NOT NULL,
    sku_title VARCHAR(256) NOT NULL,
    quantity INT NOT NULL CHECK (quantity > 0),
    unit_price NUMERIC(19,4) NOT NULL,
    price_snapshot_id VARCHAR(64) NOT NULL,
    subtotal NUMERIC(19,4) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'CNY'
);
CREATE INDEX IF NOT EXISTS idx_order_items_order ON order_items (order_id);

CREATE TABLE IF NOT EXISTS order_state_logs (
    id VARCHAR(64) PRIMARY KEY,
    order_id VARCHAR(64) NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32) NOT NULL,
    reason VARCHAR(256),
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_order_state_logs ON order_state_logs (order_id, created_at);

-- ============================ Payment (legacy-compatible) ============================
CREATE TABLE IF NOT EXISTS payments (
    id VARCHAR(64) PRIMARY KEY,
    order_id VARCHAR(64),
    tenant_id VARCHAR(128) NOT NULL DEFAULT 'ecommerce',
    agent_id VARCHAR(128),
    merchant VARCHAR(256) NOT NULL DEFAULT 'ecommerce-sandbox',
    amount NUMERIC(19,4) NOT NULL,
    currency CHAR(3) NOT NULL,
    purpose VARCHAR(512),
    idempotency_key VARCHAR(256) NOT NULL,
    mandate_id VARCHAR(128),
    credential TEXT,
    status VARCHAR(32) NOT NULL,
    approval_task_id VARCHAR(64),
    protocol_reference VARCHAR(256),
    failure_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_payments_idempotency_key ON payments (idempotency_key);
CREATE INDEX IF NOT EXISTS idx_payments_order ON payments (order_id);
CREATE INDEX IF NOT EXISTS idx_payments_tenant ON payments (tenant_id);

CREATE TABLE IF NOT EXISTS payment_attempts (
    id VARCHAR(64) PRIMARY KEY,
    payment_id VARCHAR(64) NOT NULL,
    channel VARCHAR(64) NOT NULL,
    external_ref VARCHAR(128),
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_payment_attempts_payment ON payment_attempts (payment_id);

-- ============================ Ledger (existing hash chain) ============================
CREATE SEQUENCE IF NOT EXISTS ledger_event_seq START WITH 1 INCREMENT BY 1;
SELECT setval('ledger_event_seq', COALESCE((SELECT MAX(sequence) FROM ledger_events), 1), true);

CREATE TABLE IF NOT EXISTS ledger_events (
    sequence BIGINT PRIMARY KEY DEFAULT nextval('ledger_event_seq'),
    payment_id VARCHAR(64) NOT NULL,
    tenant_id VARCHAR(128) NOT NULL,
    type VARCHAR(64) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    attributes JSONB NOT NULL DEFAULT '{}'::jsonb,
    previous_hash CHAR(64) NOT NULL,
    hash CHAR(64) NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ledger_events_payment ON ledger_events (payment_id, sequence);

CREATE TABLE IF NOT EXISTS reconciliations (
    id VARCHAR(64) PRIMARY KEY,
    scope VARCHAR(64) NOT NULL,
    ref_id VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    discrepancy NUMERIC(19,4) NOT NULL DEFAULT 0,
    note TEXT,
    created_at TIMESTAMPTZ NOT NULL
);

-- ============================ AfterSales ============================
CREATE TABLE IF NOT EXISTS after_sales (
    id VARCHAR(64) PRIMARY KEY,
    order_id VARCHAR(64) NOT NULL,
    order_item_id VARCHAR(64),
    user_id VARCHAR(64) NOT NULL,
    type VARCHAR(32) NOT NULL,
    reason TEXT,
    amount NUMERIC(19,4) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'CNY',
    status VARCHAR(32) NOT NULL,
    idempotency_key VARCHAR(256) NOT NULL,
    provider_scope VARCHAR(128) NOT NULL DEFAULT 'ecommerce-sandbox',
    provider_refund_id VARCHAR(128),
    evidence_ref TEXT,
    handoff_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
ALTER TABLE after_sales ADD COLUMN IF NOT EXISTS provider_scope VARCHAR(128) NOT NULL DEFAULT 'ecommerce-sandbox';
ALTER TABLE after_sales ADD COLUMN IF NOT EXISTS provider_refund_id VARCHAR(128);
ALTER TABLE after_sales ADD COLUMN IF NOT EXISTS evidence_ref TEXT;
ALTER TABLE after_sales ADD COLUMN IF NOT EXISTS handoff_reason TEXT;
ALTER TABLE after_sales ADD COLUMN IF NOT EXISTS account_scope VARCHAR(128) NOT NULL DEFAULT 'ecommerce-sandbox';
CREATE UNIQUE INDEX IF NOT EXISTS ux_after_sales_idempotency ON after_sales (idempotency_key);
CREATE INDEX IF NOT EXISTS idx_after_sales_order ON after_sales (order_id);

CREATE TABLE IF NOT EXISTS refunds (
    id VARCHAR(64) PRIMARY KEY,
    after_sale_id VARCHAR(64) NOT NULL,
    payment_id VARCHAR(64) NOT NULL,
    amount NUMERIC(19,4) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'CNY',
    status VARCHAR(32) NOT NULL,
    external_ref VARCHAR(128),
    provider_scope VARCHAR(128) NOT NULL DEFAULT 'ecommerce-sandbox',
    idempotency_key VARCHAR(256) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 1,
    deadline_at TIMESTAMPTZ,
    next_poll_at TIMESTAMPTZ,
    last_error TEXT,
    created_at TIMESTAMPTZ NOT NULL
);
ALTER TABLE refunds ADD COLUMN IF NOT EXISTS provider_scope VARCHAR(128) NOT NULL DEFAULT 'ecommerce-sandbox';
ALTER TABLE refunds ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(256);
ALTER TABLE refunds ADD COLUMN IF NOT EXISTS attempt_count INT NOT NULL DEFAULT 1;
ALTER TABLE refunds ADD COLUMN IF NOT EXISTS deadline_at TIMESTAMPTZ;
ALTER TABLE refunds ADD COLUMN IF NOT EXISTS next_poll_at TIMESTAMPTZ;
ALTER TABLE refunds ADD COLUMN IF NOT EXISTS last_error TEXT;
UPDATE refunds SET idempotency_key = id WHERE idempotency_key IS NULL;
ALTER TABLE refunds ADD COLUMN IF NOT EXISTS account_scope VARCHAR(128) NOT NULL DEFAULT 'ecommerce-sandbox';
ALTER TABLE refunds ALTER COLUMN idempotency_key SET NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS ux_refunds_scope_idem ON refunds (provider_scope, idempotency_key);
CREATE INDEX IF NOT EXISTS idx_refunds_after_sale ON refunds (after_sale_id);
CREATE INDEX IF NOT EXISTS idx_refunds_poll ON refunds (status, next_poll_at);

-- ============================ Fulfillment ============================
CREATE TABLE IF NOT EXISTS shipments (
    id VARCHAR(64) PRIMARY KEY,
    order_id VARCHAR(64) NOT NULL,
    carrier VARCHAR(128),
    tracking_no VARCHAR(128),
    status VARCHAR(32) NOT NULL,
    shipped_at TIMESTAMPTZ,
    received_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_shipments_order ON shipments (order_id);

CREATE TABLE IF NOT EXISTS logistics_traces (
    id VARCHAR(64) PRIMARY KEY,
    shipment_id VARCHAR(64) NOT NULL,
    description TEXT NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_logistics_traces_shipment ON logistics_traces (shipment_id, occurred_at);

-- ============================ Refund Provider (Q01 authoritative side) ============================
-- Independent provider-side ledger: visible_at models query lag / lost ack / delayed settlement.
CREATE TABLE IF NOT EXISTS provider_refund_records (
    provider_scope VARCHAR(128) NOT NULL,
    idempotency_key VARCHAR(256) NOT NULL,
    provider_refund_id VARCHAR(128) NOT NULL,
    order_id VARCHAR(64) NOT NULL,
    payment_id VARCHAR(64) NOT NULL,
    operation_id VARCHAR(64) NOT NULL,
    account_id VARCHAR(128) NOT NULL,
    amount NUMERIC(19,4) NOT NULL,
    currency CHAR(3) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PROCESSING',
    visible_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (provider_scope, idempotency_key)
);
