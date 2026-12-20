package com.thomasgreg.ecommerce.schema;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import com.thomasgreg.ecommerce.support.IntegrationTest;

/**
 * The database is the last line of defence: these rules must hold even if application code has a bug.
 * Each test rolls back, and each ends with the single statement expected to fail (a failed statement
 * aborts the PostgreSQL transaction).
 */
@IntegrationTest
@Transactional
class SchemaConstraintsIT {

	@Autowired
	JdbcClient jdbc;

	private long newUser() {
		return jdbc.sql("""
				INSERT INTO app_user (email, password_hash, full_name, role)
				VALUES (:email, 'x', 'Test', 'CUSTOMER') RETURNING id""")
			.param("email", "u-" + UUID.randomUUID() + "@example.com").query(Long.class).single();
	}

	private long newProduct() {
		return jdbc.sql("INSERT INTO product (sku, name, price) VALUES (:sku, 'P', 10.00) RETURNING id")
			.param("sku", "SKU-" + UUID.randomUUID().toString().substring(0, 8)).query(Long.class).single();
	}

	private void insertPromotion(String from, String to, boolean active) {
		jdbc.sql("INSERT INTO promotion (name, starts_at, ends_at, active) VALUES ('p', :a::timestamptz, :b::timestamptz, :active)")
			.param("a", from).param("b", to).param("active", active).update();
	}

	private void insertOrder(long customerId, UUID key, String subtotal, String discount, String total) {
		jdbc.sql("""
				INSERT INTO orders (customer_id, status, order_type, created_at, subtotal, discount_total, total,
				                    idempotency_key, request_hash)
				VALUES (:c, 'PLACED', 'STANDARD', now(), :s::numeric, :d::numeric, :t::numeric, :k, repeat('a', 64))""")
			.param("c", customerId).param("k", key).param("s", subtotal).param("d", discount).param("t", total).update();
	}

	@Test
	void auditLogCannotBeUpdated() {
		jdbc.sql("INSERT INTO audit_log (action, entity_type) VALUES ('X', 'Y')").update();

		assertThatThrownBy(() -> jdbc.sql("UPDATE audit_log SET action = 'tampered'").update())
			.isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
	}

	@Test
	void auditLogCannotBeDeleted() {
		jdbc.sql("INSERT INTO audit_log (action, entity_type) VALUES ('X', 'Y')").update();

		assertThatThrownBy(() -> jdbc.sql("DELETE FROM audit_log").update())
			.isInstanceOf(DataAccessException.class).hasMessageContaining("append-only");
	}

	@Test
	void adjacentPromotionWindowsAreAllowedButOverlapsAreNot() {
		insertPromotion("2026-01-01T00:00:00Z", "2026-02-01T00:00:00Z", true);
		// [Jan 1, Feb 1) and [Feb 1, Mar 1) touch but do not overlap, because the interval is half-open.
		assertThatCode(() -> insertPromotion("2026-02-01T00:00:00Z", "2026-03-01T00:00:00Z", true)).doesNotThrowAnyException();
		// An inactive promotion may overlap anything.
		assertThatCode(() -> insertPromotion("2026-01-10T00:00:00Z", "2026-01-20T00:00:00Z", false)).doesNotThrowAnyException();

		assertThatThrownBy(() -> insertPromotion("2026-01-15T00:00:00Z", "2026-02-15T00:00:00Z", true))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void promotionWindowMustHavePositiveLength() {
		assertThatThrownBy(() -> insertPromotion("2026-02-01T00:00:00Z", "2026-02-01T00:00:00Z", true))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void promotionPercentagesCannotAddUpToMoreThanOneHundred() {
		assertThatThrownBy(() -> jdbc.sql("""
				INSERT INTO promotion (name, starts_at, ends_at, random_pct, frequent_bonus_pct)
				VALUES ('p', '2026-01-01T00:00:00Z', '2026-02-01T00:00:00Z', 99, 5)""").update())
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void stockCannotBeNegative() {
		long product = newProduct();

		assertThatThrownBy(() -> jdbc.sql("INSERT INTO inventory (product_id, quantity_on_hand) VALUES (:p, -1)")
				.param("p", product).update())
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void conditionalStockUpdateRefusesToOversell() {
		long product = newProduct();
		jdbc.sql("INSERT INTO inventory (product_id, quantity_on_hand) VALUES (:p, 3)").param("p", product).update();

		int sold = jdbc.sql("UPDATE inventory SET quantity_on_hand = quantity_on_hand - 5 WHERE product_id = :p AND quantity_on_hand >= 5")
			.param("p", product).update();

		org.assertj.core.api.Assertions.assertThat(sold).isZero();
	}

	@Test
	void orderTotalMustEqualSubtotalMinusDiscount() {
		long customer = newUser();

		assertThatThrownBy(() -> insertOrder(customer, UUID.randomUUID(), "100.00", "10.00", "95.00"))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void sameIdempotencyKeyCannotCreateTwoOrdersForTheSameCustomer() {
		long customer = newUser();
		UUID key = UUID.randomUUID();
		insertOrder(customer, key, "100.00", "10.00", "90.00");

		assertThatThrownBy(() -> insertOrder(customer, key, "100.00", "10.00", "90.00"))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void lineSubtotalMustEqualPriceTimesQuantity() {
		long customer = newUser();
		long product = newProduct();
		insertOrder(customer, UUID.randomUUID(), "100.00", "0.00", "100.00");
		long order = jdbc.sql("SELECT max(id) FROM orders").query(Long.class).single();

		assertThatThrownBy(() -> jdbc.sql("""
				INSERT INTO order_item (order_id, product_id, sku_snapshot, name_snapshot, unit_price, quantity, line_subtotal)
				VALUES (:o, :p, 'S', 'N', 10.00, 3, 99.00)""").param("o", order).param("p", product).update())
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void emailsMustBeStoredInLowercase() {
		assertThatThrownBy(() -> jdbc.sql("""
				INSERT INTO app_user (email, password_hash, full_name, role) VALUES ('Mixed@Example.com', 'x', 'T', 'CUSTOMER')""")
				.update())
			.isInstanceOf(DataIntegrityViolationException.class);
	}

}
