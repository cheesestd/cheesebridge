*[English version: README.md](README.md) | Русский*

<p align="center">
  <a href="https://github.com/cheesestd/cheesebridge/releases/latest"><img src="https://img.shields.io/github/v/release/cheesestd/cheesebridge?label=%D0%B2%D0%B5%D1%80%D1%81%D0%B8%D1%8F&color=9B6BFF" alt="Последняя версия"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/%D0%BB%D0%B8%D1%86%D0%B5%D0%BD%D0%B7%D0%B8%D1%8F-GPL--3.0-555" alt="Лицензия GPL-3.0"></a>
</p>

CheeseBridge — плагин для Paper/Spigot, который пускает на сервер только игроков, запустивших Minecraft через Epoch Launcher 2.2.0 или новее. Работает на Minecraft 1.21.1 с Java 21; проверенная связка — Arclight 1.21.1 на NeoForge.

Сервер остаётся в `online-mode=false`, поэтому подходят и Microsoft-, и офлайн-аккаунты. Проверяется не аккаунт Minecraft, а одноразовый пропуск входа, который лаунчер получает у API Epoch.

## Установка

1. Скачай [CheeseBridge-1.2.0.jar](https://github.com/cheesestd/cheesebridge/releases/latest/download/CheeseBridge-1.2.0.jar) или jar со страницы [релизов](https://github.com/cheesestd/cheesebridge/releases/latest).
2. Положи файл в папку `plugins/` сервера и один раз запусти его — появится `plugins/CheeseBridge/config.yml`.
3. Открой `config.yml` и замени `api.server-key` на значение `CHEESEBRIDGE_SERVER_KEY` из окружения API Epoch. Заглушка `CHANGE_ME_SERVER_KEY` не принимается, так что до настройки ключа никто не зайдёт.
4. Проверь переменные API:
   - `CHEESEBRIDGE_SERVER_KEY` — общий ключ плагина и API;
   - `CHEESEBRIDGE_TICKET_TTL` — время жизни пропуска в секундах (по умолчанию `600`); пока игра запущена, лаунчер продлевает его каждые 20 секунд;
   - `CHEESEBRIDGE_BIND_IP` — привязывать пропуск к IP лаунчера (`false` по умолчанию, для динамического IP оставляй выключенным).
5. Перезапусти сервер или выполни `/cb reload`.

API должен быть той сборки Epoch API, где уже есть эндпоинты пропусков CheeseBridge. Отдельный секрет в лаунчере не хранится: пропуск запрашивается по Epoch-аккаунту игрока.

## Что умеет

- При каждом входе плагин спрашивает у API, есть ли у этого ника активный пропуск (`POST /v2/server/join-ticket/check` по умолчанию). Ответ HTTP 200 пускает игрока, всё остальное считается отсутствием пропуска или недоступностью API.
- Нажатие «Играть» в Epoch Launcher 2.2.0+ запрашивает пропуск для ника, под которым игрок заходит. Пока Minecraft открыт, пропуск продлевается каждые 20 секунд, так что долгая загрузка не мешает; при закрытии игры он отзывается.
- Игрок, зашедший напрямую, через другой лаунчер или с чужим ником, пропуска не имеет и получает кик с сообщением `kick-denied`.
- Если API недоступен, игрок видит `kick-unavailable`. Если в такой момент лучше пускать всех, включи `api.fail-open: true`; по умолчанию выключено.
- Пока игра запущена, можно выходить с сервера и заходить обратно без перезапуска лаунчера.
- Персонал может обходить проверку по праву `cheesebridge.bypass` (LuckPerms) или временно командой `/cb bypass <ник> <время>`.

## Команды

Основная команда: `/cheesebridge`, алиас: `/cb`.

| Команда | Что делает |
| --- | --- |
| `/cb` или `/cb help` | Справка |
| `/cb status` | Статус защиты, API, ключа, сессий и обходов |
| `/cb reload` | Перезагрузить `config.yml` |
| `/cb sessions` | Игроки, прошедшие проверку |
| `/cb bypass <ник> <время>` | Временный обход: `10s`, `5m`, `2h`, `1d` |
| `/cb bypass <ник> off` | Снять временный обход |
| `/cb bypass list` | Список временных обходов |
| `/cb bypass <ник>` | Статус обхода игрока |
| `/cb version` | Версия плагина и ссылки |

Временные обходы хранятся в памяти и сбрасываются при перезапуске сервера.

## Права

Это обычные права Bukkit, поэтому LuckPerms и аналоги управляют ими как всегда.

| Право | Что даёт |
| --- | --- |
| `cheesebridge.use` | Доступ к `/cheesebridge` и `/cb` |
| `cheesebridge.admin` | Все подкоманды `/cb` (включает `cheesebridge.use` и все `cheesebridge.command.*`) |
| `cheesebridge.command.status` | `/cb status` |
| `cheesebridge.command.reload` | `/cb reload` |
| `cheesebridge.command.sessions` | `/cb sessions` |
| `cheesebridge.command.bypass` | `/cb bypass ...` |
| `cheesebridge.command.version` | `/cb version` |
| `cheesebridge.bypass` | Всегда пропускать без проверки лаунчера |

Все права, кроме `cheesebridge.bypass`, по умолчанию выданы операторам.

```text
/lp group admin permission set cheesebridge.admin true
/lp group helper permission set cheesebridge.use true
/lp group helper permission set cheesebridge.command.status true
/lp group helper permission set cheesebridge.command.sessions true
/lp user <ник> permission set cheesebridge.bypass true
```

## Настройка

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

`validation.enabled: false` полностью выключает проверку — удобно для отладки. `api.timeout-ms` ограничен диапазоном от 250 до 10000 мс. `bypass.max-duration-minutes` задаёт максимальную длительность временного обхода, по умолчанию 7 дней. Тексты киков по умолчанию на русском, их можно заменить на любые другие с цветами через `&`.

## Вопросы

<details>
<summary><b>Игрокам нужно что-то ставить кроме лаунчера?</b></summary>

Нет. Epoch Launcher 2.2.0 или новее сам получает пропуск, а обычный клиент, запущенный через него, работает без модов.
</details>

<details>
<summary><b>Могут ли заходить игроки с офлайн-аккаунтом?</b></summary>

Да. Сервер остаётся в `online-mode=false`, а проверка смотрит на пропуск лаунчера, а не на тип аккаунта Minecraft.
</details>

<details>
<summary><b>Я админ, а API лежит. Как зайти?</b></summary>

Выдай себе `cheesebridge.bypass` в LuckPerms или выполни `/cb bypass <ник> 1h` из консоли. Если ни того, ни другого нет, `api.fail-open: true` пустит всех, пока ты его не выключишь.
</details>

<details>
<summary><b>Игрока кикает с «Вход на сервер только через Epoch Launcher»</b></summary>

API ответил, что активного пропуска для этого ника нет. Попроси игрока запустить игру через Epoch Launcher 2.2.0+, проверь, что ник в лаунчере совпадает с тем, под которым он заходит, и посмотри `/cb sessions` — там видно, кто действительно прошёл проверку.
</details>

<details>
<summary><b>Всех кикает с сообщением про недоступную проверку</b></summary>

Смотри лог сервера. `api.server-key` должен совпадать с `CHEESEBRIDGE_SERVER_KEY` в API, а в сборке API должен быть эндпоинт `/v2/server/join-ticket/check`. `/cb status` показывает, заданы ли адрес и ключ.
</details>

<details>
<summary><b>Что-то не работает</b></summary>

Напиши в [Telegram](https://t.me/siiam96) или заведи issue. Приложи лог сервера и нужный кусок `config.yml` без ключа сервера.
</details>

## Разработчикам

Java 21, Maven 3.9+ и Paper API 1.21.1. Сборка:

```bash
mvn -DskipTests package
```

Готовый файл — `target/CheeseBridge-1.2.0.jar`. Исходники — несколько классов в `src/main/java/xyz/cheesestd/cheesebridge`: точка входа плагина, HTTP-клиент к API, слушатель входа и команда `/cb`. Лицензия: [GPL-3.0-only](LICENSE).

## Авторские права / DMCA

Уведомления об авторских правах и DMCA: [dmca@cheesestd.xyz](mailto:dmca@cheesestd.xyz). Что должно быть в уведомлении: [DMCA.ru.md](DMCA.ru.md).

<sub>Не является официальным продуктом Minecraft. Не одобрено Mojang или Microsoft и не связано с ними. Minecraft — товарный знак Mojang Synergies AB / Microsoft; все права на игру принадлежат их владельцам.</sub>
