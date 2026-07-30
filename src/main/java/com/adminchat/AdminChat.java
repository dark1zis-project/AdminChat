package com.adminchat;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * AdminChat v1
 * Плагин административного чата.
 * <p>
 * Команды:
 * /ch a          - войти/выйти из режима админ чата
 * /ch a [текст]  - отправить одно сообщение в админ чат без входа в режим
 * <p>
 * Совместимость: Spigot/Paper 1.16.5 и новее.
 */
public class AdminChat extends JavaPlugin implements CommandExecutor, Listener {

    private final Set<UUID> adminChatPlayers = new HashSet<>();

    private String prefix;
    private boolean logToConsole;
    private String msgToggleOn;
    private String msgToggleOff;
    private String msgNoPermission;
    private String msgOnlyPlayers;
    private String msgUsage;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadConfigValues();

        if (getCommand("ch") != null) {
            getCommand("ch").setExecutor(this);
        } else {
            getLogger().warning("Команда 'ch' не найдена в plugin.yml!");
        }

        getServer().getPluginManager().registerEvents(this, this);

        String cfgVersion = getConfig().getString("version", "неизвестно");
        getLogger().info("AdminChat запущен. Версия конфигурации: " + cfgVersion
                + " | Версия плагина: " + getDescription().getVersion());
    }

    @Override
    public void onDisable() {
        adminChatPlayers.clear();
        getLogger().info("AdminChat выключен.");
    }

    private void loadConfigValues() {
        reloadConfig();
        prefix = color(getConfig().getString("prefix", "&8[&cAdmin&8] &f"));
        logToConsole = getConfig().getBoolean("log-to-console", true);
        msgToggleOn = color(getConfig().getString("messages.toggle-on", "&aВы вошли в админ чат."));
        msgToggleOff = color(getConfig().getString("messages.toggle-off", "&cВы вышли из админ чата."));
        msgNoPermission = color(getConfig().getString("messages.no-permission", "&cУ вас нет прав для использования этой команды."));
        msgOnlyPlayers = color(getConfig().getString("messages.only-players", "&cЭту команду может использовать только игрок."));
        msgUsage = color(getConfig().getString("messages.usage", "&cИспользование: /ch a [текст]"));
    }

    private String color(String input) {
        if (input == null) return "";
        return ChatColor.translateAlternateColorCodes('&', input);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("ch")) {
            return false;
        }

        // /ch reload — перезагрузка конфига (бонус, та же права)
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("adminchat.use")) {
                sender.sendMessage(msgNoPermission);
                return true;
            }
            loadConfigValues();
            sender.sendMessage(color("&aКонфигурация AdminChat перезагружена."));
            return true;
        }

        if (!sender.hasPermission("adminchat.use")) {
            sender.sendMessage(msgNoPermission);
            return true;
        }

        if (args.length == 0 || !args[0].equalsIgnoreCase("a")) {
            sender.sendMessage(msgUsage);
            return true;
        }

        // /ch a  -> переключение режима админ чата (только для игроков)
        if (args.length == 1) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(msgOnlyPlayers);
                return true;
            }
            Player player = (Player) sender;
            UUID uuid = player.getUniqueId();

            if (adminChatPlayers.contains(uuid)) {
                adminChatPlayers.remove(uuid);
                player.sendMessage(msgToggleOff);
            } else {
                adminChatPlayers.add(uuid);
                player.sendMessage(msgToggleOn);
            }
            return true;
        }

        // /ch a [текст] -> одноразовая отправка, без входа в режим чата
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < args.length; i++) {
            sb.append(args[i]);
            if (i != args.length - 1) sb.append(' ');
        }

        String senderName = (sender instanceof Player) ? sender.getName() : "Console";
        broadcastAdminMessage(senderName, sb.toString());
        return true;
    }

    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (!adminChatPlayers.contains(player.getUniqueId())) {
            return;
        }

        // Игрок в режиме админ чата — перехватываем обычное сообщение
        event.setCancelled(true);
        String message = event.getMessage();

        // Переносим отправку в основной поток сервера
        Bukkit.getScheduler().runTask(this, () -> broadcastAdminMessage(player.getName(), message));
    }

    private void broadcastAdminMessage(String senderName, String message) {
        String formatted = color(prefix + senderName + "&8: &f" + message);

        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.hasPermission("adminchat.use")) {
                online.sendMessage(formatted);
            }
        }

        if (logToConsole) {
            Bukkit.getConsoleSender().sendMessage(formatted);
        }
    }
}
