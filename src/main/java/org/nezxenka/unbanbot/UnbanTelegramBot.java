package org.nezxenka.unbanbot;

import org.bukkit.Bukkit;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class UnbanTelegramBot extends TelegramLongPollingBot {

    private final UnbanBot plugin;
    private final ConfigManager config;
    private final DatabaseManager databaseManager;
    private final CacheManager cacheManager;
    private final Logger logger = Logger.getLogger(UnbanTelegramBot.class.getName());
    private final Map<Long, UserSession> userSessions = new ConcurrentHashMap<>();
    private final Map<Long, Long> userCooldowns = new ConcurrentHashMap<>();
    private final Map<Long, Boolean> activeAppeals = new ConcurrentHashMap<>();
    private final ExecutorService executorService = Executors.newFixedThreadPool(4);
    private final Pattern nicknamePattern;

    public UnbanTelegramBot(UnbanBot plugin, DatabaseManager databaseManager, ConfigManager config) {
        this.plugin = plugin;
        this.databaseManager = databaseManager;
        this.config = config;
        this.cacheManager = new CacheManager(config);

        int minLength = config.getMinNicknameLength();
        int maxLength = config.getMaxNicknameLength();
        this.nicknamePattern = Pattern.compile("[a-zA-Z0-9_]{" + minLength + "," + maxLength + "}");
    }

    private static class UserSession {
        String state;
        String nickname;
        String appealText;
        String banType;

        UserSession(String state) {
            this.state = state;
        }
    }

    @Override
    public void onUpdateReceived(Update update) {
        executorService.submit(() -> processUpdate(update));
    }

    private void processUpdate(Update update) {
        if (update.hasMessage() && update.getMessage().hasText()) {
            String messageText = update.getMessage().getText();
            long chatId = update.getMessage().getChatId();

            if (messageText.equals("/start")) {
                clearUserSession(chatId);
                sendStartMessage(chatId);
                return;
            }

            UserSession session = userSessions.get(chatId);

            if (session != null) {
                if (isOnCooldown(chatId)) {
                    sendMessageToUser(chatId, config.getMessage("cooldown_message"));
                    return;
                }
                handleUserInput(chatId, messageText, session);
            } else {
                sendStartMessage(chatId);
            }
        } else if (update.hasCallbackQuery()) {
            String callbackData = update.getCallbackQuery().getData();
            long chatId = update.getCallbackQuery().getMessage().getChatId();

            if (callbackData.equals("anticheat")) {
                UserSession session = new UserSession("waiting_for_nickname");
                session.banType = "anticheat";
                userSessions.put(chatId, session);
                sendNicknameRequest(chatId);
            } else if (callbackData.startsWith("accept:")) {
                handleAcceptAppeal(update);
            } else if (callbackData.startsWith("reject:")) {
                handleRejectAppeal(update);
            }
        }
    }

    private void clearUserSession(long chatId) {
        userSessions.remove(chatId);
    }

    private boolean isOnCooldown(long chatId) {
        Long cooldownEnd = userCooldowns.get(chatId);
        if (cooldownEnd != null) {
            if (System.currentTimeMillis() < cooldownEnd) {
                return true;
            }
            userCooldowns.remove(chatId);
        }
        return false;
    }

    private void setCooldown(long chatId) {
        long cooldownMinutes = config.getCooldownMinutes();
        userCooldowns.put(chatId, System.currentTimeMillis() + (cooldownMinutes * 60 * 1000));
    }

    private void sendStartMessage(long chatId) {
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));
        message.setText(config.getMessage("start"));

        InlineKeyboardMarkup markupInline = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rowsInline = new ArrayList<>();
        List<InlineKeyboardButton> rowInline = new ArrayList<>();

        InlineKeyboardButton anticheatButton = new InlineKeyboardButton();
        anticheatButton.setText(config.getMessage("anticheat_button"));
        anticheatButton.setCallbackData("anticheat");
        rowInline.add(anticheatButton);

        rowsInline.add(rowInline);
        markupInline.setKeyboard(rowsInline);
        message.setReplyMarkup(markupInline);

        executeAsync(message);
    }

    private void sendNicknameRequest(long chatId) {
        sendMessageToUser(chatId, config.getMessage("nickname_request"));
    }

    private void handleUserInput(long chatId, String messageText, UserSession session) {
        if ("waiting_for_nickname".equals(session.state)) {
            if (!isValidNickname(messageText)) {
                String invalidMessage = config.getMessage("invalid_nickname")
                        .replace("%min%", String.valueOf(config.getMinNicknameLength()))
                        .replace("%max%", String.valueOf(config.getMaxNicknameLength()));
                sendMessageToUser(chatId, invalidMessage);
                return;
            }

            session.nickname = messageText;
            session.state = "waiting_for_appeal";

            String cachedUUID = cacheManager.getUUID(messageText);
            if (cachedUUID != null) {
                processNicknameValidation(chatId, messageText, cachedUUID, session);
                return;
            }

            executorService.submit(() -> {
                String uuid = databaseManager.getPlayerUUID(messageText);
                if (uuid != null) {
                    cacheManager.putUUID(messageText, uuid);
                }
                processNicknameValidation(chatId, messageText, uuid, session);
            });
        } else if ("waiting_for_appeal".equals(session.state)) {
            session.appealText = messageText;
            processAppeal(chatId, session);
        }
    }

    private void processNicknameValidation(long chatId, String nickname, String uuid, UserSession session) {
        if (uuid == null) {
            String noBanMessage = config.getMessage("no_ban_found").replace("%nickname%", nickname);
            sendMessageToUser(chatId, noBanMessage);
            clearUserSession(chatId);
            return;
        }

        Boolean cachedBanStatus = cacheManager.getBanStatus(uuid);
        if (cachedBanStatus != null) {
            if (!cachedBanStatus) {
                String noBanMessage = config.getMessage("no_ban_found").replace("%nickname%", nickname);
                sendMessageToUser(chatId, noBanMessage);
                clearUserSession(chatId);
                return;
            }
            checkModeratorAndProceed(chatId, uuid, nickname, session);
            return;
        }

        executorService.submit(() -> {
            boolean isBanned = databaseManager.isPlayerBanned(uuid);
            cacheManager.putBanStatus(uuid, isBanned);

            if (!isBanned) {
                String noBanMessage = config.getMessage("no_ban_found").replace("%nickname%", nickname);
                sendMessageToUser(chatId, noBanMessage);
                clearUserSession(chatId);
                return;
            }

            checkModeratorAndProceed(chatId, uuid, nickname, session);
        });
    }

    private void checkModeratorAndProceed(long chatId, String uuid, String nickname, UserSession session) {
        String moderatorName = databaseManager.getModeratorName(uuid);
        String antiCheatName = config.getAntiCheatModeratorName().replaceAll("&[0-9a-fk-or]", "").toLowerCase();

        if (moderatorName == null || !moderatorName.toLowerCase().contains(antiCheatName)) {
            String noBanMessage = config.getMessage("no_ban_found").replace("%nickname%", nickname);
            sendMessageToUser(chatId, noBanMessage);
            clearUserSession(chatId);
            return;
        }

        sendAppealRequest(chatId);
    }

    private void processAppeal(long chatId, UserSession session) {
        if (activeAppeals.containsKey(chatId) && activeAppeals.get(chatId)) {
            sendMessageToUser(chatId, config.getMessage("active_appeal_exists"));
            return;
        }

        activeAppeals.put(chatId, true);

        sendAppealToModerators(session.nickname, session.appealText, chatId);
        sendMessageToUser(chatId, config.getMessage("appeal_created"));
        clearUserSession(chatId);
        setCooldown(chatId);
    }

    private boolean isValidNickname(String nickname) {
        return nicknamePattern.matcher(nickname).matches();
    }

    private void sendAppealRequest(long chatId) {
        sendMessageToUser(chatId, config.getMessage("appeal_request"));
    }

    private void sendAppealToModerators(String nickname, String appealText, long userId) {
        SendMessage message = new SendMessage();
        message.setChatId(config.getModeratorChatId());

        String appealMessage = config.getMessage("moderator_appeal_format")
                .replace("%nickname%", nickname)
                .replace("%appeal%", appealText);

        message.setText(appealMessage);

        InlineKeyboardMarkup markupInline = new InlineKeyboardMarkup();
        List<List<InlineKeyboardButton>> rowsInline = new ArrayList<>();
        List<InlineKeyboardButton> rowInline = new ArrayList<>();

        InlineKeyboardButton accept = new InlineKeyboardButton();
        accept.setText(config.getMessage("accept_button"));
        accept.setCallbackData("accept:" + userId);
        rowInline.add(accept);

        InlineKeyboardButton reject = new InlineKeyboardButton();
        reject.setText(config.getMessage("reject_button"));
        reject.setCallbackData("reject:" + userId);
        rowInline.add(reject);

        rowsInline.add(rowInline);
        markupInline.setKeyboard(rowsInline);
        message.setReplyMarkup(markupInline);

        executeAsync(message);
    }

    private void handleAcceptAppeal(Update update) {
        String callbackData = update.getCallbackQuery().getData();
        long userId = Long.parseLong(callbackData.split(":")[1]);
        String nickname = extractNicknameFromMessage(update.getCallbackQuery().getMessage().getText());

        if (nickname == null) {
            return;
        }

        executorService.submit(() -> {
            String uuid = databaseManager.getPlayerUUID(nickname);
            if (uuid == null) {
                logger.warning("Не удалось получить UUID для никнейма: " + nickname);
                return;
            }

            Bukkit.getScheduler().runTask(plugin, () -> {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "unban " + uuid + " --sender=Бот");
            });

            cacheManager.invalidateBanStatus(uuid);
            activeAppeals.remove(userId);

            String acceptMessage = config.getMessage("appeal_accepted").replace("%nickname%", nickname);
            sendMessageToUser(userId, acceptMessage);
            editModeratorMessage(update, config.getMessage("accepted_status"));
        });
    }

    private void handleRejectAppeal(Update update) {
        String callbackData = update.getCallbackQuery().getData();
        long userId = Long.parseLong(callbackData.split(":")[1]);
        String nickname = extractNicknameFromMessage(update.getCallbackQuery().getMessage().getText());

        if (nickname == null) {
            return;
        }

        activeAppeals.remove(userId);
        setCooldown(userId);
        sendMessageToUser(userId, config.getMessage("appeal_rejected"));
        editModeratorMessage(update, config.getMessage("rejected_status"));
    }

    private void editModeratorMessage(Update update, String newText) {
        EditMessageText editMessage = new EditMessageText();
        editMessage.setChatId(config.getModeratorChatId());
        editMessage.setMessageId(update.getCallbackQuery().getMessage().getMessageId());

        String originalText = update.getCallbackQuery().getMessage().getText();
        String updatedText = originalText + "\n\n" + newText;

        editMessage.setText(updatedText);

        try {
            execute(editMessage);
        } catch (TelegramApiException e) {
            logger.log(Level.SEVERE, "Ошибка при обновлении сообщения модератора", e);
        }
    }

    private String extractNicknameFromMessage(String messageText) {
        String[] lines = messageText.split("\n");
        for (String line : lines) {
            if (line.startsWith("Никнейм игрока: ")) {
                String[] parts = line.split(": ", 2);
                if (parts.length > 1) {
                    return parts[1].trim();
                }
            }
        }
        return null;
    }

    private void sendMessageToUser(long chatId, String text) {
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));
        message.setText(text);
        executeAsync(message);
    }

    private void executeAsync(SendMessage message) {
        executorService.submit(() -> {
            try {
                execute(message);
            } catch (TelegramApiException e) {
                logger.log(Level.SEVERE, "Ошибка при отправке сообщения", e);
            }
        });
    }

    @Override
    public String getBotUsername() {
        return config.getBotUsername();
    }

    @Override
    public String getBotToken() {
        return config.getBotToken();
    }

    public void onClosing() {
        executorService.shutdown();
        try {
            super.onClosing();
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Ошибка при завершении работы бота", e);
        }
    }
}