package xyz.cheesestd.cheesebridge;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

final class BridgeClient {
    enum Outcome { ALLOWED, DENIED, UNAVAILABLE }

    record CheckResponse(Outcome outcome, String detail) {}

    private final CheeseBridgePlugin plugin;

    BridgeClient(CheeseBridgePlugin plugin) {
        this.plugin = plugin;
    }

    CheckResponse check(String nickname, UUID uuid, String ip) {
        BridgeConfig cfg = plugin.bridgeConfig();
        if (!cfg.keyConfigured()) {
            return new CheckResponse(Outcome.UNAVAILABLE, "server-key не настроен");
        }
        if (cfg.apiUrl.isEmpty()) {
            return new CheckResponse(Outcome.UNAVAILABLE, "api.url не настроен");
        }
        URI uri;
        try {
            uri = URI.create(cfg.apiUrl);
        } catch (IllegalArgumentException e) {
            return new CheckResponse(Outcome.UNAVAILABLE, "некорректный api.url");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) {
            return new CheckResponse(Outcome.UNAVAILABLE, "api.url должен начинаться с https://");
        }

        String body = "{\"nickname\":\"" + jsonEscape(nickname)
                + "\",\"uuid\":\"" + jsonEscape(uuid == null ? "" : uuid.toString())
                + "\",\"ip\":\"" + jsonEscape(ip == null ? "" : ip) + "\"}";

        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofMillis(cfg.timeoutMs))
                    .followRedirects(HttpClient.Redirect.NEVER)
                    .build();
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofMillis(cfg.timeoutMs))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .header("User-Agent", "CheeseBridge/" + plugin.getDescription().getVersion())
                    .header("X-CheeseBridge-Key", cfg.serverKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            if (status == 200) {
                return new CheckResponse(Outcome.ALLOWED, "ticket");
            }
            if (status == 403) {
                return new CheckResponse(Outcome.DENIED, "no-ticket");
            }
            if (status == 404) {
                plugin.getLogger().warning("API CheeseBridge не нашёл /server/join-ticket/check (HTTP 404). Обнови и перезапусти API Epoch.");
                return new CheckResponse(Outcome.UNAVAILABLE, "api-not-updated");
            }
            if (status == 401) {
                plugin.getLogger().warning("API отклонил server-key CheeseBridge (HTTP 401). Проверь api.server-key в config.yml.");
                return new CheckResponse(Outcome.UNAVAILABLE, "bad-server-key");
            }
            if (status == 400) {
                return new CheckResponse(Outcome.DENIED, "bad-request");
            }
            if (status >= 500) {
                return new CheckResponse(Outcome.UNAVAILABLE, "http-" + status);
            }
            return new CheckResponse(Outcome.UNAVAILABLE, "http-" + status);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new CheckResponse(Outcome.UNAVAILABLE, "interrupted");
        } catch (Exception e) {
            return new CheckResponse(Outcome.UNAVAILABLE, "unreachable");
        }
    }

    private static String jsonEscape(String value) {
        if (value == null) return "";
        StringBuilder out = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) out.append(String.format("\\u%04x", (int) c));
                    else out.append(c);
                }
            }
        }
        return out.toString();
    }
}
