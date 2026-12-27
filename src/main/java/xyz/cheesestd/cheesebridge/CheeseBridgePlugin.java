package xyz.cheesestd.cheesebridge;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class CheeseBridgePlugin extends JavaPlugin {
    private volatile BridgeConfig config;
    private volatile BridgeClient client;
    private final Map<String, Long> tempBypass = new ConcurrentHashMap<>();
    private BridgeListener listener;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadBridge();
        listener = new BridgeListener(this);
        getServer().getPluginManager().registerEvents(listener, this);

        PluginCommand command = getCommand("cheesebridge");
        if (command != null) {
            BridgeCommand executor = new BridgeCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        } else {
            getLogger().severe("Команда cheesebridge не найдена в plugin.yml!");
        }

        getLogger().info("CheeseBridge включён. Проверка входа: " + (config.validationEnabled ? "включена" : "выключена"));
        if (config.validationEnabled && !config.keyConfigured()) {
            getLogger().warning("api.server-key не настроен — игроки не смогут пройти проверку.");
        }
    }

    @Override
    public void onDisable() {
        tempBypass.clear();
        getLogger().info("CheeseBridge выключен.");
    }

    public boolean reloadBridge() {
        try {
            reloadConfig();
            BridgeConfig next = BridgeConfig.from(getConfig());
            this.config = next;
            this.client = new BridgeClient(this);
            if (!next.apiUrl.isEmpty()) {
                try {
                    java.net.URI uri = java.net.URI.create(next.apiUrl);
                    if (uri.getHost() == null) getLogger().warning("api.url выглядит некорректно: " + next.apiUrl);
                } catch (IllegalArgumentException e) {
                    getLogger().warning("api.url выглядит некорректно: " + next.apiUrl);
                }
            }
            return true;
        } catch (Exception e) {
            getLogger().severe("Ошибка загрузки config.yml: " + e.getMessage());
            if (this.config == null) this.config = new BridgeConfig();
            if (this.client == null) this.client = new BridgeClient(this);
            return false;
        }
    }

    public BridgeConfig bridgeConfig() {
        return config;
    }

    public BridgeClient bridgeClient() {
        return client;
    }

    public BridgeListener listener() {
        return listener;
    }

    public Map<String, Long> tempBypass() {
        return tempBypass;
    }

    public boolean isTempBypassed(String nickname, long now) {
        if (nickname == null) return false;
        String key = nickname.toLowerCase(Locale.ROOT);
        Long until = tempBypass.get(key);
        if (until == null) return false;
        if (until <= now) {
            tempBypass.remove(key, until);
            return false;
        }
        return true;
    }

    public int activeTempBypassCount(long now) {
        purgeExpired(now);
        return tempBypass.size();
    }

    public void purgeExpired(long now) {
        tempBypass.entrySet().removeIf(e -> e.getValue() == null || e.getValue() <= now);
        if (listener != null) {
            long stale = 60_000L;
            listener.preLogin().entrySet().removeIf(e -> e.getValue() == null || now - e.getValue().at() > stale);
            listener.pendingJoin().entrySet().removeIf(e -> e.getValue() == null || now - e.getValue().at() > stale);
        }
    }
}
