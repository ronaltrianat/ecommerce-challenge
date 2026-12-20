-- Demo data, loaded only with the "demo" Spring profile (spring.flyway.locations adds db/demo).
-- Never part of the production schema. All demo accounts share the password "Demo-Password-1";
-- it is hashed here with bcrypt (pgcrypto), so no secret or precomputed hash lives in the repository.
--
-- Designed so the demo shows something at every screen:
--   * ana is a FREQUENT customer (6 orders in the last 70 days); luis is new; maria and pedro are regular
--   * 15 products (1 inactive, 2 active ones with stock 2, i.e. low stock)
--   * top-5 reports have no ties: MOU-001 11 units, HDP-001 7, KEY-001 6, NTB-001 5, BTL-001 4
--   * a promotion is in force today (10% / 50% random / +5% frequent), all historic orders are older than its window

CREATE EXTENSION IF NOT EXISTS pgcrypto;

INSERT INTO app_user (email, password_hash, full_name, role) VALUES
    ('admin@demo.local', '{bcrypt}' || crypt('Demo-Password-1', gen_salt('bf', 10)), 'Administrador Demo', 'ADMIN'),
    ('ana@demo.local',   '{bcrypt}' || crypt('Demo-Password-1', gen_salt('bf', 10)), 'Ana Gómez (cliente frecuente)', 'CUSTOMER'),
    ('luis@demo.local',  '{bcrypt}' || crypt('Demo-Password-1', gen_salt('bf', 10)), 'Luis Pérez (cliente nuevo)', 'CUSTOMER'),
    ('maria@demo.local', '{bcrypt}' || crypt('Demo-Password-1', gen_salt('bf', 10)), 'María Rodríguez', 'CUSTOMER'),
    ('pedro@demo.local', '{bcrypt}' || crypt('Demo-Password-1', gen_salt('bf', 10)), 'Pedro Castro', 'CUSTOMER');

INSERT INTO category (name) VALUES ('Tecnología'), ('Hogar'), ('Oficina'), ('Deportes');

WITH p(sku, name, descr, cat, price, active, stock) AS (VALUES
    ('LAP-001', 'Portátil 14 pulgadas',       'Procesador de 8 núcleos, 16 GB de RAM y SSD de 512 GB.', 'Tecnología', 1299.00, true,  25),
    ('PHN-001', 'Smartphone 128 GB',          'Pantalla OLED de 6.5 pulgadas y cámara dual.',           'Tecnología',  799.00, true,  40),
    ('HDP-001', 'Audífonos Bluetooth',        'Cancelación de ruido y 30 horas de batería.',            'Tecnología',   89.90, true,  60),
    ('MOU-001', 'Mouse inalámbrico',          'Ergonómico, receptor USB, 12 meses de batería.',         'Tecnología',   24.50, true, 120),
    ('KEY-001', 'Teclado mecánico',           'Switches táctiles, distribución en español.',            'Tecnología',   79.00, true,  45),
    ('MON-001', 'Monitor 27 pulgadas',        'Resolución QHD, 75 Hz, panel IPS.',                      'Tecnología',  329.00, true,  18),
    ('LMP-001', 'Lámpara de escritorio',      'LED regulable con carga inalámbrica.',                   'Hogar',        34.90, true,  50),
    ('COF-001', 'Cafetera de goteo',          'Jarra de 1.2 litros con temporizador.',                  'Hogar',        59.90, true,   2),
    ('BLN-001', 'Licuadora de vaso',          'Motor de 700 W y vaso de vidrio.',                       'Hogar',        69.00, true,  30),
    ('OLD-001', 'Producto descontinuado',     'Ya no se vende; se conserva por el historial.',          'Hogar',         9.99, false,  8),
    ('CHR-001', 'Silla ergonómica',           'Soporte lumbar ajustable y malla transpirable.',         'Oficina',     249.00, true,  12),
    ('DSK-001', 'Escritorio regulable',       'Altura eléctrica con memoria de 3 posiciones.',          'Oficina',     399.00, true,   2),
    ('NTB-001', 'Cuadernos pack x3',          'Tapa dura, 100 hojas rayadas.',                          'Oficina',      12.00, true, 200),
    ('YOG-001', 'Tapete de yoga',             'Antideslizante de 6 mm.',                                'Deportes',     29.90, true,  70),
    ('BTL-001', 'Botella térmica 750 ml',     'Acero inoxidable, mantiene el frío 24 horas.',           'Deportes',     19.90, true, 150)
), ins AS (
    INSERT INTO product (sku, name, description, category_id, price, active, created_at, updated_at)
    SELECT p.sku, p.name, p.descr, c.id, p.price, p.active, now() - interval '120 days', now() - interval '120 days'
    FROM p JOIN category c ON c.name = p.cat
    RETURNING id, sku
)
INSERT INTO inventory (product_id, quantity_on_hand, updated_at)
SELECT ins.id, p.stock, now() - interval '120 days' FROM ins JOIN p USING (sku);

INSERT INTO inventory_movement (product_id, delta, reason, resulting_qty, created_at)
SELECT product_id, quantity_on_hand, 'INITIAL', quantity_on_hand, now() - interval '120 days'
FROM inventory WHERE quantity_on_hand > 0;

-- Historic orders. They go through the same rules as real ones: snapshot prices, stock decremented, kardex written.
DO $$
DECLARE
    spec record;
    line jsonb;
    v_order bigint;
    v_customer bigint;
    v_subtotal numeric(14,2);
    v_created timestamptz;
    v_pid bigint;
    v_sku text;
    v_name text;
    v_price numeric(12,2);
    v_qty int;
    v_remaining int;
BEGIN
    FOR spec IN SELECT * FROM (VALUES
        ('ana@demo.local',   70, 'PLACED',    '[{"sku":"LAP-001","qty":1},{"sku":"MOU-001","qty":2}]'),
        ('ana@demo.local',   55, 'PLACED',    '[{"sku":"HDP-001","qty":2},{"sku":"BTL-001","qty":1}]'),
        ('ana@demo.local',   40, 'PLACED',    '[{"sku":"KEY-001","qty":1},{"sku":"MOU-001","qty":1},{"sku":"NTB-001","qty":2}]'),
        ('ana@demo.local',   25, 'PLACED',    '[{"sku":"MOU-001","qty":3}]'),
        ('ana@demo.local',   15, 'PLACED',    '[{"sku":"HDP-001","qty":1},{"sku":"YOG-001","qty":1}]'),
        ('ana@demo.local',    8, 'PLACED',    '[{"sku":"BTL-001","qty":2},{"sku":"NTB-001","qty":1}]'),
        ('maria@demo.local', 60, 'PLACED',    '[{"sku":"KEY-001","qty":2},{"sku":"MOU-001","qty":2}]'),
        ('maria@demo.local', 30, 'PLACED',    '[{"sku":"HDP-001","qty":3},{"sku":"NTB-001","qty":1}]'),
        ('maria@demo.local', 12, 'PLACED',    '[{"sku":"MOU-001","qty":1},{"sku":"BTL-001","qty":1}]'),
        ('pedro@demo.local', 45, 'PLACED',    '[{"sku":"KEY-001","qty":2},{"sku":"NTB-001","qty":1}]'),
        ('pedro@demo.local', 33, 'CANCELLED', '[{"sku":"MON-001","qty":1}]'),
        ('pedro@demo.local', 20, 'PLACED',    '[{"sku":"MOU-001","qty":2},{"sku":"LAP-001","qty":1}]'),
        ('luis@demo.local',  10, 'PLACED',    '[{"sku":"HDP-001","qty":1},{"sku":"KEY-001","qty":1}]')
    ) AS t(email, days_ago, status, lines) LOOP
        SELECT id INTO v_customer FROM app_user WHERE email = spec.email;
        v_created := now() - make_interval(days => spec.days_ago);

        SELECT sum(p.price * (l->>'qty')::int) INTO v_subtotal
        FROM jsonb_array_elements(spec.lines::jsonb) l JOIN product p ON p.sku = l->>'sku';

        INSERT INTO orders (customer_id, status, order_type, created_at, frequent_customer, subtotal, discount_total, total,
                            idempotency_key, request_hash)
        VALUES (v_customer, spec.status, 'STANDARD', v_created, false, v_subtotal, 0, v_subtotal,
                gen_random_uuid(), repeat('d', 64))
        RETURNING id INTO v_order;

        FOR line IN SELECT * FROM jsonb_array_elements(spec.lines::jsonb) LOOP
            v_qty := (line->>'qty')::int;
            SELECT id, sku, name, price INTO v_pid, v_sku, v_name, v_price FROM product WHERE sku = line->>'sku';

            INSERT INTO order_item (order_id, product_id, sku_snapshot, name_snapshot, unit_price, quantity, line_subtotal)
            VALUES (v_order, v_pid, v_sku, v_name, v_price, v_qty, v_price * v_qty);

            UPDATE inventory SET quantity_on_hand = quantity_on_hand - v_qty, updated_at = v_created
            WHERE product_id = v_pid RETURNING quantity_on_hand INTO v_remaining;
            INSERT INTO inventory_movement (product_id, delta, reason, order_id, resulting_qty, created_at)
            VALUES (v_pid, -v_qty, 'ORDER', v_order, v_remaining, v_created);

            IF spec.status = 'CANCELLED' THEN
                UPDATE inventory SET quantity_on_hand = quantity_on_hand + v_qty, updated_at = v_created + interval '1 hour'
                WHERE product_id = v_pid RETURNING quantity_on_hand INTO v_remaining;
                INSERT INTO inventory_movement (product_id, delta, reason, order_id, resulting_qty, created_at)
                VALUES (v_pid, v_qty, 'CANCEL', v_order, v_remaining, v_created + interval '1 hour');
            END IF;
        END LOOP;
    END LOOP;
END
$$;

-- A promotion that is in force today. It can be moved live from the Promotions screen.
INSERT INTO promotion (name, starts_at, ends_at, base_pct, random_pct, frequent_bonus_pct, frequent_min_orders, frequent_window_days)
VALUES ('Promoción de temporada', date_trunc('day', now()) - interval '7 days', date_trunc('day', now()) + interval '30 days', 10, 50, 5, 3, 90);

INSERT INTO audit_log (actor_name, action, entity_type, details)
VALUES ('system', 'DEMO_DATA_LOADED', 'System', '{"note": "Demo users, catalog, history and promotion loaded by the demo profile"}');
