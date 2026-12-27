package xyz.cheesestd.cheesebridge;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerLoginEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.net.InetAddress;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

final class BridgeListener implements Listener {
    record PreLoginResult(BridgeClient.Outcome outcome, String detail, long at) {}
    record JoinMeta(String source, long at) {}
    record SessionInfo(String name, String source, long at) {}

    private final CheeseBridgePlugin plugin;
    private final Map<UUID, PreLoginResult> preLogin = new ConcurrentHashMap<>();
    private final Map<UUID, JoinMeta> pendingJoin = new ConcurrentHashMap<>();
    private final Map<UUID, SessionInfo> sessions = new ConcurrentHashMap<>();

    BridgeListener(CheeseBridgePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAsyncPreLogin(AsyncPlayerPreLoginEvent event) {
        long now = System.currentTimeMillis();
        plugin.purgeExpired(now);
        UUID id = event.getUniqueId();
        String name = event.getName();
        BridgeConfig cfg = plugin.bridgeConfig();

        if (!cfg.validationEnabled) {
            preLogin.put(id, new PreLoginResult(BridgeClient.Outcome.ALLOWED, "disabled", now));
            return;
        }
        if (plugin.isTempBypassed(name, now)) {
            preLogin.put(id, new PreLoginResult(BridgeClient.Outcome.ALLOWED, "temp-bypass", now));
            return;
        }

        InetAddress address = event.getAddress();
        String ip = address == null ? "" : address.getHostAddress();
        BridgeClient.CheckResponse response = plugin.bridgeClient().check(name, id, ip);
        preLogin.put(id, new PreLoginResult(response.outcome(), response.detail(), now));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPlayerLogin(PlayerLoginEvent event) {
        BridgeConfig cfg = plugin.bridgeConfig();
        UUID id = event.getPlayer().getUniqueId();
        PreLoginResult result = preLogin.remove(id);
        long now = System.currentTimeMillis();

        if (cfg.bypassEnabled && event.getPlayer().hasPermission(cfg.bypassPermission)) {
            pendingJoin.put(id, new JoinMeta("luckperms-bypass", now));
            return;
        }

        if (!cfg.validationEnabled) {
            pendingJoin.put(id, new JoinMeta("disabled", now));
            return;
        }

        if (result == null) {
            if (cfg.failOpen) {
                pendingJoin.put(id, new JoinMeta("fail-open", now));
                return;
            }
            event.disallow(PlayerLoginEvent.Result.KICK_OTHER, cfg.color(cfg.kickUnavailable));
            return;
        }

        switch (result.outcome()) {
            case ALLOWED -> pendingJoin.put(id, new JoinMeta(result.detail(), now));
            case UNAVAILABLE -> {
                if (cfg.failOpen) {
                    pendingJoin.put(id, new JoinMeta("fail-open", now));
                } else {
                    plugin.getLogger().warning("Проверка CheeseBridge для " + event.getPlayer().getName()
                            + " недоступна: " + result.detail());
                    event.disallow(PlayerLoginEvent.Result.KICK_OTHER, cfg.color(cfg.kickUnavailable));
                }
            }
            case DENIED -> {
                plugin.getLogger().warning("CheeseBridge: вход " + event.getPlayer().getName()
                        + " отклонён — " + result.detail() + " (ник " + event.getPlayer().getName() + ")");
                event.disallow(PlayerLoginEvent.Result.KICK_OTHER, cfg.color(cfg.kickDenied));
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        JoinMeta meta = pendingJoin.remove(id);
        if (meta == null) meta = new JoinMeta("unknown", System.currentTimeMillis());
        sessions.put(id, new SessionInfo(event.getPlayer().getName(), meta.source(), meta.at()));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        sessions.remove(id);
        pendingJoin.remove(id);
        preLogin.remove(id);
    }

    Map<UUID, SessionInfo> sessions() {
        return sessions;
    }

    Map<UUID, PreLoginResult> preLogin() {
        return preLogin;
    }

    Map<UUID, JoinMeta> pendingJoin() {
        return pendingJoin;
    }
}
