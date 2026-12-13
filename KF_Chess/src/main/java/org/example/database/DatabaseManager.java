package org.example.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

@Slf4j
public class DatabaseManager {

    private static final String DB_URL =
            System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/kfchess");
    private static final String DB_USER =
            System.getenv().getOrDefault("DB_USER", "postgres");
    private static final String DB_PASSWORD =
            System.getenv().getOrDefault("DB_PASSWORD", "password");

    private static final HikariDataSource dataSource;

    static {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(DB_URL);
        config.setUsername(DB_USER);
        config.setPassword(DB_PASSWORD);

        config.setMaximumPoolSize(20);
        config.setMinimumIdle(5);
        config.setIdleTimeout(30000);
        config.setConnectionTimeout(10000);
        config.setDriverClassName("org.postgresql.Driver");

        dataSource = new HikariDataSource(config);

        initDatabase();
    }

    public static Connection connect() throws SQLException {
        return dataSource.getConnection();
    }

    public static void initDatabase() {
        String createTableSQL = "CREATE TABLE IF NOT EXISTS users ("
                + "username VARCHAR(50) PRIMARY KEY, "
                + "password VARCHAR(255) NOT NULL, "
                + "rating INT DEFAULT 1200"
                + ");";

        try (Connection conn = connect();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createTableSQL);
            log.info("[PostgreSQL] DB initialized successfully.");
        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Failed to initialize PostgreSQL schema at " + DB_URL +
                            " -- refusing to start with an unknown schema state.", e);
        }
    }
}
