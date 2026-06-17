package org.nezxenka.unbanbot;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DatabaseManager {

    private final Logger logger = Logger.getLogger(DatabaseManager.class.getName());
    private final HikariDataSource authDataSource;
    private final HikariDataSource litebansDataSource;

    public DatabaseManager(ConfigManager config) {
        this.authDataSource = createDataSource(
                config.getAuthHost(),
                config.getAuthPort(),
                config.getAuthDatabase(),
                config.getAuthUsername(),
                config.getAuthPassword(),
                config.getAuthPoolSize(),
                config.getAuthMinimumIdle(),
                config.getAuthConnectionTimeout(),
                config.getAuthIdleTimeout(),
                config.getAuthMaxLifetime()
        );

        this.litebansDataSource = createDataSource(
                config.getLitebansHost(),
                config.getLitebansPort(),
                config.getLitebansDatabase(),
                config.getLitebansUsername(),
                config.getLitebansPassword(),
                config.getLitebansPoolSize(),
                config.getLitebansMinimumIdle(),
                config.getLitebansConnectionTimeout(),
                config.getLitebansIdleTimeout(),
                config.getLitebansMaxLifetime()
        );
    }

    private HikariDataSource createDataSource(String host, int port, String database,
                                              String username, String password,
                                              int maxPoolSize, int minIdle,
                                              long connectionTimeout, long idleTimeout,
                                              long maxLifetime) {
        HikariConfig hikariConfig = new HikariConfig();
        hikariConfig.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + database);
        hikariConfig.setUsername(username);
        hikariConfig.setPassword(password);
        hikariConfig.setMaximumPoolSize(maxPoolSize);
        hikariConfig.setMinimumIdle(minIdle);
        hikariConfig.setConnectionTimeout(connectionTimeout);
        hikariConfig.setIdleTimeout(idleTimeout);
        hikariConfig.setMaxLifetime(maxLifetime);

        hikariConfig.addDataSourceProperty("cachePrepStmts", "true");
        hikariConfig.addDataSourceProperty("prepStmtCacheSize", "250");
        hikariConfig.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        hikariConfig.addDataSourceProperty("useServerPrepStmts", "true");
        hikariConfig.addDataSourceProperty("useLocalSessionState", "true");
        hikariConfig.addDataSourceProperty("rewriteBatchedStatements", "true");
        hikariConfig.addDataSourceProperty("cacheResultSetMetadata", "true");
        hikariConfig.addDataSourceProperty("cacheServerConfiguration", "true");
        hikariConfig.addDataSourceProperty("elideSetAutoCommits", "true");
        hikariConfig.addDataSourceProperty("maintainTimeStats", "false");

        return new HikariDataSource(hikariConfig);
    }

    public Connection getAuthConnection() throws SQLException {
        return authDataSource.getConnection();
    }

    public Connection getLitebansConnection() throws SQLException {
        return litebansDataSource.getConnection();
    }

    public String getPlayerUUID(String nickname) {
        String query = "SELECT UUID FROM AUTH WHERE LOWERCASENICKNAME = ?";

        try (Connection connection = getAuthConnection();
             PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setString(1, nickname.toLowerCase());

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getString("UUID");
                }
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Ошибка при получении UUID для никнейма " + nickname, e);
        }
        return null;
    }

    public boolean isPlayerBanned(String uuid) {
        String query = "SELECT 1 FROM lite_bans WHERE uuid = ? AND active = 1 LIMIT 1";

        try (Connection connection = getLitebansConnection();
             PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setString(1, uuid);

            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Ошибка при проверке бана для UUID " + uuid, e);
        }
        return false;
    }

    public String getModeratorName(String uuid) {
        String query = "SELECT banned_by_name FROM lite_bans WHERE uuid = ? AND active = 1 LIMIT 1";

        try (Connection connection = getLitebansConnection();
             PreparedStatement statement = connection.prepareStatement(query)) {

            statement.setString(1, uuid);

            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getString("banned_by_name");
                }
            }
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "Ошибка при получении имени модератора для UUID " + uuid, e);
        }
        return null;
    }

    public void shutdown() {
        if (authDataSource != null && !authDataSource.isClosed()) {
            authDataSource.close();
        }
        if (litebansDataSource != null && !litebansDataSource.isClosed()) {
            litebansDataSource.close();
        }
    }
}