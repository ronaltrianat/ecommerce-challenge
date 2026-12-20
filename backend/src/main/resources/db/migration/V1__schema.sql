-- V1: base schema for the e-commerce challenge (PRT-232).
-- Money: NUMERIC(12,2). Dates: timestamptz. Keys: bigint identity.

CREATE EXTENSION IF NOT EXISTS btree_gist;  -- for the non-overlapping promotion windows
CREATE EXTENSION IF NOT EXISTS pg_trgm;     -- for product name search

-- ---------------------------------------------------------------- users
CREATE TABLE app_user (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email         varchar(254) NOT NULL,   -- stored lowercase by the application
    password_hash varchar(255) NOT NULL,
    full_name     varchar(120) NOT NULL,
    role          varchar(20)  NOT NULL CHECK (role IN ('ADMIN', 'CUSTOMER')),
    status        varchar(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'DISABLED')),
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    version       bigint       NOT NULL DEFAULT 0,
    CONSTRAINT ck_app_user_email_lower CHECK (email = lower(email))
);
CREATE UNIQUE INDEX ux_app_user_email ON app_user (email);

-- -------------------------------------------------------------- catalog
CREATE TABLE category (
    id   bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name varchar(80) NOT NULL UNIQUE
);

CREATE TABLE product (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sku         varchar(40)   NOT NULL UNIQUE,
    name        varchar(160)  NOT NULL,
    description text,
    category_id bigint REFERENCES category (id),
    price       numeric(12,2) NOT NULL CHECK (price >= 0),
    active      boolean       NOT NULL DEFAULT true,
    created_at  timestamptz   NOT NULL DEFAULT now(),
    updated_at  timestamptz   NOT NULL DEFAULT now(),
    version     bigint        NOT NULL DEFAULT 0
);
CREATE INDEX ix_product_category ON product (category_id);
CREATE INDEX ix_product_price    ON product (price);
CREATE INDEX ix_product_name_trgm ON product USING gin (lower(name) gin_trgm_ops);

-- ------------------------------------------------------------ inventory
CREATE TABLE inventory (
    product_id       bigint PRIMARY KEY REFERENCES product (id),
    quantity_on_hand integer     NOT NULL CHECK (quantity_on_hand >= 0),  -- last line of defence against overselling
    updated_at       timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE inventory_movement (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id    bigint      NOT NULL REFERENCES product (id),
    delta         integer     NOT NULL CHECK (delta <> 0),
    reason        varchar(20) NOT NULL CHECK (reason IN ('INITIAL', 'ORDER', 'CANCEL', 'ADJUSTMENT')),
    order_id      bigint,                       -- FK added below, once orders exists
    actor_id      bigint REFERENCES app_user (id),
    resulting_qty integer     NOT NULL,
    created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_inventory_movement_product ON inventory_movement (product_id, created_at);

-- ----------------------------------------------------------- promotions
-- One configurable promotion window. Half-open interval [starts_at, ends_at).
CREATE TABLE promotion (
    id                    bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name                  varchar(120)  NOT NULL,
    starts_at             timestamptz   NOT NULL,
    ends_at               timestamptz   NOT NULL,
    base_pct              numeric(5,2)  NOT NULL DEFAULT 10,
    random_pct            numeric(5,2)  NOT NULL DEFAULT 50,
    frequent_bonus_pct    numeric(5,2)  NOT NULL DEFAULT 5,
    frequent_min_orders   integer       NOT NULL DEFAULT 3 CHECK (frequent_min_orders >= 1),
    frequent_window_days  integer       NOT NULL DEFAULT 90 CHECK (frequent_window_days >= 1),
    active                boolean       NOT NULL DEFAULT true,
    created_at            timestamptz   NOT NULL DEFAULT now(),
    updated_at            timestamptz   NOT NULL DEFAULT now(),
    version               bigint        NOT NULL DEFAULT 0,
    CONSTRAINT ck_promotion_window CHECK (ends_at > starts_at),
    CONSTRAINT ck_promotion_pct CHECK (
        base_pct BETWEEN 0 AND 100 AND random_pct BETWEEN 0 AND 100 AND frequent_bonus_pct BETWEEN 0 AND 100
        AND GREATEST(base_pct, random_pct) + frequent_bonus_pct <= 100),
    CONSTRAINT ex_promotion_no_overlap EXCLUDE USING gist (tstzrange(starts_at, ends_at, '[)') WITH &&) WHERE (active)
);

-- --------------------------------------------------------------- orders
CREATE TABLE orders (
    id                bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    customer_id       bigint        NOT NULL REFERENCES app_user (id),
    status            varchar(20)   NOT NULL CHECK (status IN ('PLACED', 'CANCELLED')),
    order_type        varchar(20)   NOT NULL CHECK (order_type IN ('STANDARD', 'RANDOM')),
    created_at        timestamptz   NOT NULL,
    promotion_id      bigint REFERENCES promotion (id),
    frequent_customer boolean       NOT NULL DEFAULT false,   -- snapshot at order time
    subtotal          numeric(14,2) NOT NULL CHECK (subtotal >= 0),
    discount_total    numeric(14,2) NOT NULL CHECK (discount_total >= 0),
    total             numeric(14,2) NOT NULL CHECK (total >= 0),
    idempotency_key   uuid          NOT NULL,
    request_hash      varchar(64)   NOT NULL,
    version           bigint        NOT NULL DEFAULT 0,
    CONSTRAINT ux_orders_idempotency UNIQUE (customer_id, idempotency_key),
    CONSTRAINT ck_orders_total CHECK (total = subtotal - discount_total)
);
CREATE INDEX ix_orders_customer_created ON orders (customer_id, created_at DESC);
CREATE INDEX ix_orders_status_created   ON orders (status, created_at);

CREATE TABLE order_item (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id      bigint        NOT NULL REFERENCES orders (id),
    product_id    bigint        NOT NULL REFERENCES product (id),
    sku_snapshot  varchar(40)   NOT NULL,
    name_snapshot varchar(160)  NOT NULL,
    unit_price    numeric(12,2) NOT NULL CHECK (unit_price >= 0),  -- price at order time
    quantity      integer       NOT NULL CHECK (quantity > 0),
    line_subtotal numeric(14,2) NOT NULL,
    CONSTRAINT ux_order_item_product UNIQUE (order_id, product_id),
    CONSTRAINT ck_order_item_subtotal CHECK (line_subtotal = unit_price * quantity)
);
CREATE INDEX ix_order_item_product ON order_item (product_id);

-- Breakdown of the discount applied to an order (one row per rule that applied).
CREATE TABLE order_discount (
    id        bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_id  bigint        NOT NULL REFERENCES orders (id),
    rule_code varchar(30)   NOT NULL CHECK (rule_code IN ('RANGE_BASE', 'RANDOM_ORDER', 'FREQUENT_CUSTOMER')),
    percent   numeric(5,2)  NOT NULL,
    amount    numeric(14,2) NOT NULL
);
CREATE INDEX ix_order_discount_order ON order_discount (order_id);

ALTER TABLE inventory_movement
    ADD CONSTRAINT fk_inventory_movement_order FOREIGN KEY (order_id) REFERENCES orders (id);

-- ---------------------------------------------------------------- audit
CREATE TABLE audit_log (
    id          bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    occurred_at timestamptz  NOT NULL DEFAULT now(),
    actor_id    bigint,
    actor_name  varchar(254),
    action      varchar(60)  NOT NULL,
    entity_type varchar(40)  NOT NULL,
    entity_id   varchar(64),
    details     jsonb,
    request_id  varchar(64)
);
CREATE INDEX ix_audit_entity ON audit_log (entity_type, entity_id, occurred_at);
CREATE INDEX ix_audit_actor  ON audit_log (actor_id, occurred_at);

-- Append-only: the audit trail cannot be edited or deleted.
CREATE FUNCTION audit_log_immutable() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'audit_log is append-only';
END;
$$;
CREATE TRIGGER trg_audit_log_immutable
    BEFORE UPDATE OR DELETE ON audit_log
    FOR EACH ROW EXECUTE FUNCTION audit_log_immutable();
