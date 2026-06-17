package org.nezxenka.unbanbot;

import org.bukkit.plugin.java.JavaPlugin;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

public class UnbanBot extends JavaPlugin {

    private UnbanTelegramBot telegramBot;
    private ConfigManager configManager;
    private DatabaseManager databaseManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        configManager = new ConfigManager(this);
        databaseManager = new DatabaseManager(configManager);

        telegramBot = new UnbanTelegramBot(this, databaseManager, configManager);

        try {
            TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
            botsApi.registerBot(telegramBot);
            getLogger().info("Telegram бот успешно запущен");
        } catch (TelegramApiException e) {
            getLogger().severe("Ошибка при запуске Telegram бота: " + e.getMessage());
            e.printStackTrace();
        }
    }

    @Override
    public void onDisable() {
        if (telegramBot != null) {
            telegramBot.onClosing();
        }
        if (databaseManager != null) {
            databaseManager.shutdown();
        }
        getLogger().info("Telegram бот остановлен");
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }
}