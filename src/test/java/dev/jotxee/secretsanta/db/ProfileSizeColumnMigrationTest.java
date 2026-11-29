package dev.jotxee.secretsanta.db;

import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProfileSizeColumnMigrationTest {

    private static final List<String> SIZE_COLUMNS = List.of(
            "TALLA_CAMISA", "TALLA_PANTALON", "TALLA_ZAPATO", "TALLA_CHAQUETA"
    );

    @Test
    void migrationExpandsAllSizeColumnsTo100AndPreservesExistingValues() throws Exception {
        JdbcDataSource dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:profile_size_migration;MODE=PostgreSQL;DB_CLOSE_DELAY=-1");

        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE perfil_sorteo (
                        talla_camisa VARCHAR(50),
                        talla_pantalon VARCHAR(50),
                        talla_zapato VARCHAR(50),
                        talla_chaqueta VARCHAR(50)
                    )
                    """);
            statement.execute("INSERT INTO perfil_sorteo VALUES ('M', '42', '43', 'L')");

            ScriptUtils.executeSqlScript(connection,
                    new ClassPathResource("db/migration/V3__expand_profile_size_fields.sql"));

            for (String column : SIZE_COLUMNS) {
                try (ResultSet metadata = connection.getMetaData().getColumns(null, null, "PERFIL_SORTEO", column)) {
                    assertTrue(metadata.next(), "Expected migrated column " + column);
                    assertEquals(100, metadata.getInt("COLUMN_SIZE"), "Unexpected size for " + column);
                }
            }

            String longSize = "x".repeat(100);
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE perfil_sorteo SET talla_camisa = ?")) {
                update.setString(1, longSize);
                assertEquals(1, update.executeUpdate());
            }

            try (ResultSet row = statement.executeQuery(
                    "SELECT talla_camisa, talla_pantalon, talla_zapato, talla_chaqueta FROM perfil_sorteo")) {
                assertTrue(row.next());
                assertEquals(longSize, row.getString("talla_camisa"));
                assertEquals("42", row.getString("talla_pantalon"));
                assertEquals("43", row.getString("talla_zapato"));
                assertEquals("L", row.getString("talla_chaqueta"));
            }
        }
    }
}
