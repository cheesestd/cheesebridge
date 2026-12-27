package xyz.cheesestd.cheesebridge;

import org.bukkit.command.CommandSender;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class BridgeConfig {
    private static final Pattern DURATION = Pattern.compile("^(\\d{1,6})([smhd])$", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    boolean validationEnabled = true;

    String apiUrl = "https://api.cheesestd.xyz/v2/server/join-ticket/check";
    String serverKey = "";
    int timeoutMs = 2000;
    boolean failOpen = false;

    boolean bypassEnabled = true;
    String bypassPermission = "cheesebridge.bypass";
    int maxBypassMinutes = 10080;

    String prefix = "&8[&bCheeseBridge&8]&r ";
    String kickDenied = "&cВход на сервер только через Epoch Launcher.";
    String kickUnavailable = "&cНе удалось проверить вход через лаунчер.";
    String noPermission = "&cНедостаточно прав.";

    static BridgeConfig from(org.bukkit.configuration.file.FileConfiguration cfg) {
        BridgeConfig c = new BridgeConfig();
        c.validationEnabled = cfg.getBoolean("validation.enabled", true);

        c.apiUrl = cfg.getString("api.url", c.apiUrl).trim();
        c.serverKey = cfg.getString("api.server-key", c.serverKey).trim();
        c.timeoutMs = Math.max(250, Math.min(10000, cfg.getInt("api.timeout-ms", c.timeoutMs)));
        c.failOpen = cfg.getBoolean("api.fail-open", false);

        c.bypassEnabled = cfg.getBoolean("bypass.enabled", true);
        c.bypassPermission = cfg.getString("bypass.permission", c.bypassPermission).trim();
        if (c.bypassPermission.isEmpty()) c.bypassPermission = "cheesebridge.bypass";
        c.maxBypassMinutes = Math.max(1, cfg.getInt("bypass.max-duration-minutes", c.maxBypassMinutes));

        c.prefix = cfg.getString("messages.prefix", c.prefix);
        c.kickDenied = cfg.getString("messages.kick-denied", c.kickDenied);
        c.kickUnavailable = cfg.getString("messages.kick-unavailable", c.kickUnavailable);
        c.noPermission = cfg.getString("messages.no-permission", c.noPermission);
        return c;
    }

    boolean keyConfigured() {
        return !serverKey.isEmpty() && !"CHANGE_ME_SERVER_KEY".equalsIgnoreCase(serverKey);
    }

    String coloredPrefix() {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', prefix);
    }

    String color(String text) {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    void send(CommandSender sender, String text) {
        sender.sendMessage(coloredPrefix() + color(text));
    }

    static long parseDurationMillis(String raw, int maxMinutes) {
        Matcher m = DURATION.matcher(raw == null ? "" : raw.trim());
        if (!m.matches()) return -1;
        long value;
        try {
            value = Long.parseLong(m.group(1));
        } catch (NumberFormatException e) {
            return -1;
        }
        if (value <= 0) return -1;
        char unit = Character.toLowerCase(m.group(2).charAt(0));
        long seconds = switch (unit) {
            case 's' -> value;
            case 'm' -> value * 60;
            case 'h' -> value * 3600;
            case 'd' -> value * 86400;
            default -> -1;
        };
        if (seconds <= 0) return -1;
        long maxMs = maxMinutes * 60_000L;
        if (seconds * 1000L > maxMs) return -2;
        return seconds * 1000L;
    }

    static String formatRemaining(long millis) {
        if (millis <= 0) return "0с";
        long sec = (millis + 999) / 1000;
        long d = sec / 86400;
        sec %= 86400;
        long h = sec / 3600;
        sec %= 3600;
        long m = sec / 60;
        sec %= 60;
        StringBuilder out = new StringBuilder();
        if (d > 0) out.append(d).append("д ");
        if (h > 0) out.append(h).append("ч ");
        if (m > 0) out.append(m).append("м ");
        if (sec > 0 || out.isEmpty()) out.append(sec).append("с");
        return out.toString().trim();
    }

    static String formatTime(long epochMillis) {
        return TIME_FORMAT.format(Instant.ofEpochMilli(epochMillis));
    }

    static String durationText(Duration duration) {
        return formatRemaining(Math.max(0, duration.toMillis()));
    }
}
