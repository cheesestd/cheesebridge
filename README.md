<p align="center">
  <a href="https://github.com/cheesestd/cheesebridge/releases/latest"><img src="https://img.shields.io/github/v/release/cheesestd/cheesebridge?label=version&color=9B6BFF" alt="Latest version"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-555" alt="License GPL-3.0"></a>
</p>

*English | Russian version: [README.ru.md](README.ru.md)*

CheeseBridge is a Paper/Spigot plugin that lets only players who started Minecraft through Epoch Launcher 2.2.0 or newer join the server. It runs on Minecraft 1.21.1 with Java 21; Arclight 1.21.1 on NeoForge is a known-good setup.

The server stays in `online-mode=false`, so Microsoft and offline accounts are both welcome. What gets checked is not the Minecraft account but a short-lived join ticket that the launcher receives from the Epoch API.

## Install

1. Download [CheeseBridge-1.2.0.jar](https://github.com/cheesestd/cheesebridge/releases/latest/download/CheeseBridge-1.2.0.jar) or the jar from [Releases](https://github.com/cheesestd/cheesebridge/releases/latest).
2. Put it into the server's `plugins/` folder and start the server once. The plugin creates `plugins/CheeseBridge/config.yml`.
3. Open `config.yml` and replace `api.server-key` with the value of `CHEESEBRIDGE_SERVER_KEY` from the Epoch API environment. The placeholder `CHANGE_ME_SERVER_KEY` is rejected, so nobody can join until the key is set.
4. Check the API environment:
   - `CHEESEBRIDGE_SERVER_KEY` — shared key between the plugin and the API;
   - `CHEESEBRIDGE_TICKET_TTL` — ticket lifetime in seconds (default `600`); the launcher renews it every 20 seconds while the game is running;
   - `CHEESEBRIDGE_BIND_IP` — bind the ticket to the launcher's IP (`false` by default, keep it off for dynamic IPs).
5. Restart the server or run `/cb reload`.

The API must be the Epoch API build that includes the CheeseBridge join-ticket endpoints. The launcher needs no extra secret: it requests a ticket with the player's Epoch account.

## What it does

- On every login the plugin asks the API whether this nickname has an active ticket (`POST /v2/server/join-ticket/check` by default). HTTP 200 lets the player in; everything else is handled as a missing ticket or as an unavailable API.
- Pressing Play in Epoch Launcher 2.2.0+ requests a ticket for the nickname that is about to join. While Minecraft is open the ticket is renewed every 20 seconds, so a long loading screen is fine; closing the game revokes it.
- A player who joins directly, from another launcher or with someone else's nickname has no ticket and is kicked with `kick-denied`.
- If the API cannot be reached, the player sees `kick-unavailable`. Set `api.fail-open: true` if you would rather let everyone in while the API is down; it is off by default.
- While the game stays open, a player can leave and rejoin the server without restarting the launcher.
- Staff can skip the check with the `cheesebridge.bypass` permission (LuckPerms) or with a temporary `/cb bypass <nick> <time>`.

## Commands

Main command: `/cheesebridge`, alias: `/cb`.

| Command | What it does |
| --- | --- |
| `/cb` or `/cb help` | Show help |
| `/cb status` | Protection status, API, key, sessions and bypass counts |
| `/cb reload` | Reload `config.yml` |
| `/cb sessions` | List players who passed the check |
| `/cb bypass <nick> <time>` | Temporary bypass: `10s`, `5m`, `2h`, `1d` |
| `/cb bypass <nick> off` | Remove a temporary bypass |
| `/cb bypass list` | List temporary bypasses |
| `/cb bypass <nick>` | Show a player's bypass status |
| `/cb version` | Plugin version and links |

Temporary bypasses live in memory and are cleared when the server restarts.

## Permissions

Everything is a regular Bukkit permission node, so LuckPerms and similar plugins manage it as usual.

| Permission | What it allows |
| --- | --- |
| `cheesebridge.use` | Access to `/cheesebridge` and `/cb` |
| `cheesebridge.admin` | Every `/cb` subcommand (includes `cheesebridge.use` and all `cheesebridge.command.*` nodes) |
| `cheesebridge.command.status` | `/cb status` |
| `cheesebridge.command.reload` | `/cb reload` |
| `cheesebridge.command.sessions` | `/cb sessions` |
| `cheesebridge.command.bypass` | `/cb bypass ...` |
| `cheesebridge.command.version` | `/cb version` |
| `cheesebridge.bypass` | Always skip the launcher check |

All nodes except `cheesebridge.bypass` default to ops.

```text
/lp group admin permission set cheesebridge.admin true
/lp group helper permission set cheesebridge.use true
/lp group helper permission set cheesebridge.command.status true
/lp group helper permission set cheesebridge.command.sessions true
/lp user <nick> permission set cheesebridge.bypass true
```

## Configuration

`plugins/CheeseBridge/config.yml`:

```yaml
validation:
  enabled: true

api:
  url: "https://api.cheesestd.xyz/v2/server/join-ticket/check"
  server-key: "CHANGE_ME_SERVER_KEY"
  timeout-ms: 2000
  fail-open: false

bypass:
  enabled: true
  permission: "cheesebridge.bypass"
  max-duration-minutes: 10080

messages:
  prefix: "&8[&bCheeseBridge&8]&r "
  kick-denied: "&cВход на сервер только через Epoch Launcher.\n&7Скачай лаунчер: &fhttps://cheesestd.xyz"
  kick-unavailable: "&cНе удалось проверить вход через лаунчер.\n&7Попробуй подключиться ещё раз чуть позже."
  no-permission: "&cНедостаточно прав."
```

`validation.enabled: false` turns the check off completely, which is handy for debugging. `api.timeout-ms` is clamped between 250 and 10000 ms. `bypass.max-duration-minutes` limits the longest temporary bypass; the default is 7 days. The default kick messages are in Russian and can be replaced with any text using `&` color codes.

## FAQ

<details>
<summary><b>Do players need to install anything besides the launcher?</b></summary>

No. Epoch Launcher 2.2.0 or newer takes care of the ticket by itself, and vanilla clients started through it work without mods.
</details>

<details>
<summary><b>Can players with an offline account join?</b></summary>

Yes. The server stays in `online-mode=false`, and the check looks at the launcher ticket, not at the Minecraft account type.
</details>

<details>
<summary><b>I am an admin and the API is down. How do I get in?</b></summary>

Give yourself `cheesebridge.bypass` in LuckPerms or run `/cb bypass <nick> 1h` from the console. Without either, `api.fail-open: true` lets everyone through until you turn it back off.
</details>

<details>
<summary><b>A player is kicked with "Вход на сервер только через Epoch Launcher"</b></summary>

The API answered that there is no active ticket for this nickname. Ask the player to start the game from Epoch Launcher 2.2.0+, check that the nickname in the launcher matches the one joining, and look at `/cb sessions` to see who is actually verified.
</details>

<details>
<summary><b>Everyone is kicked with the "unavailable" message</b></summary>

Check the server log. `api.server-key` must match `CHEESEBRIDGE_SERVER_KEY` in the API, and the API build must have the `/v2/server/join-ticket/check` endpoint. `/cb status` shows whether the URL and key are configured.
</details>

<details>
<summary><b>Something does not work</b></summary>

Write to [Telegram](https://t.me/siiam96) or open an issue. Attach the server log and the relevant part of `config.yml` without the server key.
</details>

## For developers

Java 21, Maven 3.9+ and the Paper API 1.21.1. Build the jar with:

```bash
mvn -DskipTests package
```

The result is `target/CheeseBridge-1.2.0.jar`. The source is a handful of classes under `src/main/java/xyz/cheesestd/cheesebridge`: the plugin entry point, the HTTP client for the API, the login listener and the `/cb` command. License: [GPL-3.0-only](LICENSE).

## Copyright / DMCA

Copyright and DMCA takedown notices: [dmca@cheesestd.xyz](mailto:dmca@cheesestd.xyz). What a notice must contain: [DMCA.md](DMCA.md).

<sub>NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT. Minecraft is a trademark of Mojang Synergies AB / Microsoft; all rights to the game belong to their owners.</sub>
