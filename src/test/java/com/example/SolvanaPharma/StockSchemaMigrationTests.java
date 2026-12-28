package com.example.SolvanaPharma;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;

import java.sql.DriverManager;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockSchemaMigrationTests {
	@Test
	void retainsTheStockIdAndQuantityWhenTheLegacyBatchIsUnambiguous() throws SQLException {
		String url = "jdbc:h2:mem:legacy-stock;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
		migrateLegacySchema(url);

		flyway(url).migrate();

		try (var connection = DriverManager.getConnection(url, "sa", "");
			 var statement = connection.createStatement();
			 var result = statement.executeQuery("SELECT id_stock, batch_id, quantity, reserved_quantity FROM stock")) {
			assertThat(result.next()).isTrue();
			assertThat(result.getInt("id_stock")).isEqualTo(11);
			assertThat(result.getInt("batch_id")).isEqualTo(21);
			assertThat(result.getInt("quantity")).isEqualTo(24);
			assertThat(result.getInt("reserved_quantity")).isZero();
			assertThat(result.next()).isFalse();
		}
	}

	@Test
	void refusesToAssignALegacyQuantityToOneOfSeveralBatches() throws SQLException {
		String url = "jdbc:h2:mem:ambiguous-stock;MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
		migrateLegacySchema(url);
		try (var connection = DriverManager.getConnection(url, "sa", "");
			 var statement = connection.createStatement()) {
			statement.executeUpdate("""
					INSERT INTO batch (name, status, id_product, id_stock) VALUES ('Second batch', 'AVAILABLE', 1, 11)
					""");
		}

		assertThatThrownBy(() -> flyway(url).migrate())
				.isInstanceOf(FlywayException.class)
				.hasMessageContaining("V2__stock_by_site_and_batch.sql")
				.hasMessageContaining("ALTER TABLE stock ALTER COLUMN batch_id SET NOT NULL");
	}

	private void migrateLegacySchema(String url) throws SQLException {
		Flyway.configure().dataSource(url, "sa", "").target("1").load().migrate();
		try (var connection = DriverManager.getConnection(url, "sa", "");
			 var statement = connection.createStatement()) {
			statement.executeUpdate("INSERT INTO site (id_site, name, active) VALUES (1, 'Legacy site', TRUE)");
			statement.executeUpdate("""
					INSERT INTO product (id_product, name, temperature_sensitive) VALUES (1, 'Legacy product', FALSE)
					""");
			statement.executeUpdate("""
					INSERT INTO stock (id_stock, quantity, id_site, id_product) VALUES (11, 24, 1, 1)
					""");
			statement.executeUpdate("""
					INSERT INTO batch (id_batch, name, status, id_product, id_stock)
					VALUES (21, 'Legacy batch', 'AVAILABLE', 1, 11)
					""");
		}
	}

	private Flyway flyway(String url) {
		return Flyway.configure().dataSource(url, "sa", "").load();
	}
}
