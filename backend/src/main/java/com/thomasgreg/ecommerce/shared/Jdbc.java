package com.thomasgreg.ecommerce.shared;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Small helpers for the SQL-based modules (inventory, reporting, audit). */
public final class Jdbc {

	private Jdbc() {
	}

	/** pgjdbc does not bind java.time.Instant directly; OffsetDateTime is the supported type for timestamptz. */
	public static OffsetDateTime ts(Instant instant) {
		return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
	}

	public static Instant instant(ResultSet rs, String column) throws SQLException {
		OffsetDateTime value = rs.getObject(column, OffsetDateTime.class);
		return value == null ? null : value.toInstant();
	}

	/** Escapes LIKE wildcards so user input is matched literally. */
	public static String likeEscape(String input) {
		return input.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

}
