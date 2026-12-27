package xyz.cheesestd.cheesebridge;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

final class BridgeCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBCOMMANDS = List.of("status", "reload", "sessions", "bypass", "version", "help");
    private static final List<String> DURATION_SUGGESTIONS = List.of("10m", "1h", "6h", "1d", "off");

    private final CheeseBridgePlugin plugin;

    BridgeCommand(CheeseBridgePlugin plugin) {
        this.plugin = plugin;
    }

    private boolean canUse(CommandSender sender) {
        return sender.hasPermission("cheesebridge.use") || sender.hasPermission("cheesebridge.admin");
    }

    private boolean can(CommandSender sender, String sub) {
        return sender.hasPermission("cheesebridge.admin") || sender.hasPermission("cheesebridge.command." + sub);
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        BridgeConfig cfg = plugin.bridgeConfig();
        if (!canUse(sender)) {
            cfg.send(sender, cfg.noPermission);
            return true;
        }
        if (args.length == 0) {
            sendHelp(sender, label);
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> {
                sendHelp(sender, label);
                return true;
            }
            case "status" -> {
                if (!require(sender, cfg, "status")) return true;
                status(sender, cfg);
                return true;
            }
            case "reload" -> {
                if (!require(sender, cfg, "reload")) return true;
                if (plugin.reloadBridge()) cfg.send(sender, "&aКонфигурация CheeseBridge перезагружена.");
                else cfg.send(sender, "&cНе удалось перезагрузить конфигурацию — подробности в консоли.");
                return true;
            }
            case "sessions" -> {
                if (!require(sender, cfg, "sessions")) return true;
                sessions(sender, cfg);
                return true;
            }
            case "bypass" -> {
                if (!require(sender, cfg, "bypass")) return true;
                bypass(sender, cfg, args, label);
                return true;
            }
            case "version" -> {
                if (!require(sender, cfg, "version")) return true;
                cfg.send(sender, "&bCheeseBridge &fv" + plugin.getDescription().getVersion()
                        + " &8| &7автор: &fsiiam96 &8| &7сайт: &fhttps://cheesestd.xyz");
                return true;
            }
            default -> {
                cfg.send(sender, "&cНеизвестная подкоманда. Используй &f/" + label + " help&c.");
                return true;
            }
        }
    }

    private boolean require(CommandSender sender, BridgeConfig cfg, String sub) {
        if (can(sender, sub)) return true;
        cfg.send(sender, cfg.noPermission);
        return false;
    }

    private void sendHelp(CommandSender sender, String label) {
        BridgeConfig cfg = plugin.bridgeConfig();
        String p = cfg.coloredPrefix();
        sender.sendMessage(p + "&bCheeseBridge &8— &7управление проверкой входа");
        sender.sendMessage(cfg.color("&8• &f/" + label + " status &8— &7статус защиты"));
        sender.sendMessage(cfg.color("&8• &f/" + label + " reload &8— &7перезагрузить конфиг"));
        sender.sendMessage(cfg.color("&8• &f/" + label + " sessions &8— &7активные сессии"));
        sender.sendMessage(cfg.color("&8• &f/" + label + " bypass <ник> <время> &8— &7временный обход"));
        sender.sendMessage(cfg.color("&8• &f/" + label + " bypass <ник> off &8— &7снять обход"));
        sender.sendMessage(cfg.color("&8• &f/" + label + " bypass list &8— &7список обходов"));
        sender.sendMessage(cfg.color("&8• &f/" + label + " version &8— &7версия плагина"));
    }

    private void status(CommandSender sender, BridgeConfig cfg) {
        long now = System.currentTimeMillis();
        plugin.purgeExpired(now);
        Map<UUID, BridgeListener.SessionInfo> sessions = plugin.listener().sessions();
        int online = Bukkit.getOnlinePlayers().size();
        int verified = 0, bypass = 0, other = 0;
        for (BridgeListener.SessionInfo info : sessions.values()) {
            if ("luckperms-bypass".equals(info.source())) bypass++;
            else if ("temp-bypass".equals(info.source())) other++;
            else verified++;
        }
        cfg.send(sender, "&bСтатус CheeseBridge:");
        sender.sendMessage(cfg.color(" &8• &7Проверка: " + (cfg.validationEnabled ? "&aвключена" : "&cвыключена")));
        sender.sendMessage(cfg.color(" &8• &7API: &f" + (cfg.apiUrl.isEmpty() ? "&cне задан" : cfg.apiUrl)));
        sender.sendMessage(cfg.color(" &8• &7Ключ сервера: " + (cfg.keyConfigured() ? "&aзадан" : "&cне задан")));
        sender.sendMessage(cfg.color(" &8• &7Fail-open: " + (cfg.failOpen ? "&eда" : "&aнет")));
        sender.sendMessage(cfg.color(" &8• &7Онлайн: &f" + online + " &8| &7сессий: &f" + sessions.size()));
        sender.sendMessage(cfg.color(" &8• &7Лаунчер: &f" + verified + " &8| &7LuckPerms-обход: &f" + bypass
                + " &8| &7врем. обход: &f" + other));
        sender.sendMessage(cfg.color(" &8• &7Активных временных обходов: &f" + plugin.activeTempBypassCount(now)));
    }

    private void sessions(CommandSender sender, BridgeConfig cfg) {
        Map<UUID, BridgeListener.SessionInfo> sessions = plugin.listener().sessions();
        if (sessions.isEmpty()) {
            cfg.send(sender, "&7Активных сессий CheeseBridge нет.");
            return;
        }
        cfg.send(sender, "&bАктивные сессии CheeseBridge:");
        List<Map.Entry<UUID, BridgeListener.SessionInfo>> list = new ArrayList<>(sessions.entrySet());
        list.sort((a, b) -> Long.compare(a.getValue().at(), b.getValue().at()));
        for (Map.Entry<UUID, BridgeListener.SessionInfo> entry : list) {
            BridgeListener.SessionInfo info = entry.getValue();
            sender.sendMessage(cfg.color(" &8• &f" + info.name() + " &8— &7" + sourceLabel(info.source())
                    + " &8(&f" + BridgeConfig.formatRemaining(System.currentTimeMillis() - info.at()) + "&8)"));
        }
    }

    private static String sourceLabel(String source) {
        if ("luckperms-bypass".equals(source)) return "обход LuckPerms";
        if ("temp-bypass".equals(source)) return "временный обход";
        if ("disabled".equals(source)) return "проверка выключена";
        if ("fail-open".equals(source)) return "fail-open";
        if ("ticket".equals(source)) return "лаунчер";
        return source;
    }

    private void bypass(CommandSender sender, BridgeConfig cfg, String[] args, String label) {
        if (args.length < 2) {
            cfg.send(sender, "&cИспользование: /" + label + " bypass <ник> <время|off> или /" + label + " bypass list");
            return;
        }
        if ("list".equalsIgnoreCase(args[1])) {
            long now = System.currentTimeMillis();
            plugin.purgeExpired(now);
            Map<String, Long> active = plugin.tempBypass();
            if (active.isEmpty()) {
                cfg.send(sender, "&7Активных временных обходов нет.");
                return;
            }
            cfg.send(sender, "&bВременные обходы:");
            active.entrySet().stream()
                    .sorted((a, b) -> Long.compare(a.getValue(), b.getValue()))
                    .forEach(e -> sender.sendMessage(cfg.color(" &8• &f" + e.getKey() + " &8— &7до &f"
                            + BridgeConfig.formatTime(e.getValue()) + " &8(осталось &f"
                            + BridgeConfig.formatRemaining(e.getValue() - now) + "&8)")));
            return;
        }
        String nick = args[1].trim();
        if (!nick.matches("[A-Za-z0-9_]{1,16}")) {
            cfg.send(sender, "&cНекорректный ник.");
            return;
        }
        String key = nick.toLowerCase(Locale.ROOT);
        long now = System.currentTimeMillis();
        if (args.length == 2) {
            Long until = plugin.tempBypass().get(key);
            if (until == null || until <= now) {
                cfg.send(sender, "&7У игрока &f" + nick + " &7нет активного временного обхода.");
            } else {
                cfg.send(sender, "&7Временный обход &f" + nick + " &7действует до &f"
                        + BridgeConfig.formatTime(until) + " &8(осталось &f"
                        + BridgeConfig.formatRemaining(until - now) + "&8).");
            }
            return;
        }
        String value = args[2].trim();
        if ("off".equalsIgnoreCase(value) || "remove".equalsIgnoreCase(value)) {
            Long removed = plugin.tempBypass().remove(key);
            if (removed != null) cfg.send(sender, "&aВременный обход для &f" + nick + " &aснят.");
            else cfg.send(sender, "&7У игрока &f" + nick + " &7не было временного обхода.");
            return;
        }
        long duration = BridgeConfig.parseDurationMillis(value, cfg.maxBypassMinutes);
        if (duration == -1) {
            cfg.send(sender, "&cНеверный формат времени. Примеры: &f10s&c, &f5m&c, &f2h&c, &f1d&c.");
            return;
        }
        if (duration == -2) {
            cfg.send(sender, "&cМаксимальная длительность обхода — &f" + cfg.maxBypassMinutes + " мин&c.");
            return;
        }
        long until = now + duration;
        plugin.tempBypass().put(key, until);
        cfg.send(sender, "&aВременный обход для &f" + nick + " &aвключён до &f"
                + BridgeConfig.formatTime(until) + " &8(осталось &f"
                + BridgeConfig.formatRemaining(duration) + "&8).");
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String alias, @NotNull String[] args) {
        if (!canUse(sender)) return new ArrayList<>();
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(prefix) && (sub.equals("help") || can(sender, sub))) out.add(sub);
            }
            return out;
        }
        if (args[0].equalsIgnoreCase("bypass")) {
            if (args.length == 2) {
                String prefix = args[1].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                if ("list".startsWith(prefix)) out.add("list");
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) out.add(p.getName());
                }
                return out;
            }
            if (args.length == 3) {
                String prefix = args[2].toLowerCase(Locale.ROOT);
                List<String> out = new ArrayList<>();
                for (String d : DURATION_SUGGESTIONS) {
                    if (d.startsWith(prefix)) out.add(d);
                }
                return out;
            }
        }
        return Arrays.asList();
    }
}
