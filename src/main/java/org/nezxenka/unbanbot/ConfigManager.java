package org.nezxenka.unbanbot;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class ConfigManager {

    private final JavaPlugin plugin;
    private FileConfiguration config;

    public ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.config = plugin.getConfig();
    }

    public void reload() {
        plugin.reloadConfig();
        this.config = plugin.getConfig();
    }

    public String getBotToken() {
        return config.getString("bot.token", "");
    }

    public String getBotUsername() {
        return config.getString("bot.username", "UnbanBot");
    }

    public String getModeratorChatId() {
        return config.getString("bot.moderator_chat_id", "");
    }

    public String getAuthHost() {
        return config.getString("database.auth.host", "localhost");
    }

    public int getAuthPort() {
        return config.getInt("database.auth.port", 3306);
    }

    public String getAuthDatabase() {
        return config.getString("database.auth.database", "global_auth");
    }

    public String getAuthUsername() {
        return config.getString("database.auth.username", "plugins");
    }

    public String getAuthPassword() {
        return config.getString("database.auth.password", "PASSWORD");
    }

    public int getAuthPoolSize() {
        return config.getInt("database.auth.pool.maximum-pool-size", 20);
    }

    public int getAuthMinimumIdle() {
        return config.getInt("database.auth.pool.minimum-idle", 5);
    }

    public long getAuthConnectionTimeout() {
        return config.getLong("database.auth.pool.connection-timeout", 5000);
    }

    public long getAuthIdleTimeout() {
        return config.getLong("database.auth.pool.idle-timeout", 600000);
    }

    public long getAuthMaxLifetime() {
        return config.getLong("database.auth.pool.max-lifetime", 1800000);
    }

    public String getLitebansHost() {
        return config.getString("database.litebans.host", "localhost");
    }

    public int getLitebansPort() {
        return config.getInt("database.litebans.port", 3306);
    }

    public String getLitebansDatabase() {
        return config.getString("database.litebans.database", "global_litebans");
    }

    public String getLitebansUsername() {
        return config.getString("database.litebans.username", "plugins");
    }

    public String getLitebansPassword() {
        return config.getString("database.litebans.password", "PASSWORD");
    }

    public int getLitebansPoolSize() {
        return config.getInt("database.litebans.pool.maximum-pool-size", 20);
    }

    public int getLitebansMinimumIdle() {
        return config.getInt("database.litebans.pool.minimum-idle", 5);
    }

    public long getLitebansConnectionTimeout() {
        return config.getLong("database.litebans.pool.connection-timeout", 5000);
    }

    public long getLitebansIdleTimeout() {
        return config.getLong("database.litebans.pool.idle-timeout", 600000);
    }

    public long getLitebansMaxLifetime() {
        return config.getLong("database.litebans.pool.max-lifetime", 1800000);
    }

    public String getAntiCheatModeratorName() {
        return config.getString("settings.anti-cheat_moderator_name", "&c&lАнтиЧит");
    }

    public int getCooldownMinutes() {
        return config.getInt("settings.cooldown_minutes", 60);
    }

    public int getMinNicknameLength() {
        return config.getInt("settings.min_nickname_length", 3);
    }

    public int getMaxNicknameLength() {
        return config.getInt("settings.max_nickname_length", 16);
    }

    public int getUuidCacheExpireMinutes() {
        return config.getInt("settings.cache.player-uuids.expire-after-write-minutes", 30);
    }

    public int getUuidCacheMaxSize() {
        return config.getInt("settings.cache.player-uuids.maximum-size", 10000);
    }

    public int getBanCacheExpireMinutes() {
        return config.getInt("settings.cache.active-bans.expire-after-write-minutes", 5);
    }

    public int getBanCacheMaxSize() {
        return config.getInt("settings.cache.active-bans.maximum-size", 5000);
    }

    public String getMessage(String path) {
        return config.getString("messages." + path, "");
    }
}