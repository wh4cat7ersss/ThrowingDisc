# ThrowingDisc

[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
[![Servers](https://img.shields.io/badge/Purpur%20%7C%20Paper%20%7C%20Spigot%20%7C%20Bukkit-1.21.4%20--%2026.3-blue.svg)](https://papermc.io/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF.svg)](https://kotlinlang.org/)

<p align="left">
  <img src="assets/renders/copper_throwing_disc.png" width="72" alt="Copper Throwing Disc" />
  <img src="assets/renders/iron_throwing_disc.png" width="72" alt="Iron Throwing Disc" />
  <img src="assets/renders/golden_throwing_disc.png" width="72" alt="Golden Throwing Disc" />
  <img src="assets/renders/diamond_throwing_disc.png" width="72" alt="Diamond Throwing Disc" />
  <img src="assets/renders/netherite_throwing_disc.png" width="72" alt="Netherite Throwing Disc" />
</p>

**[English](#english) · [Русский](#русский)**

---

<a id="english"></a>

## English

An open-source **Purpur, Paper, Spigot, and CraftBukkit** plugin created by **WHersss** that brings Minecraft's **Throwing Disc** weapon (inspired by Mojang's official reveal and *Throwing Disc Backport*) to Java servers without client-side mods, complete with dedicated resource packs for `1.21.4`, `1.21.11`, `26.1`, `26.2`, and `26.3`.

All discs look and behave like native vanilla items using the `item_name` component, green vanilla weapon attribute modifiers, `ItemDisplay` zero-gravity flight with gyroscopic wobble, clean vector ricochets, two-way mob piercing, and automatic per-player **English / Russian** localization.

### Supported Versions & Resource Packs

Pre-built plugin JARs and matching resource pack ZIPs are available on the [Releases](https://github.com/wh4cat7ersss/ThrowingDisc/releases) page. For `server.properties`, use the direct release ZIP URL and its corresponding SHA‑1 hash below.

| Minecraft Version | Server Platforms | Plugin Module | Resource Pack | Java | `pack_format` | Resource Pack SHA‑1 |
| --- | --- | --- | --- | --- | --- | --- |
| **26.3** | Purpur / Paper / Spigot / Bukkit | `paper/paper-26.3` | `ThrowingDisc-RP-26.3.zip` | 25 | `97` | `a14210759effc14cc2f54ea82d47dade26ec3b81` |
| **26.2** | Purpur / Paper / Spigot / Bukkit | `paper/paper-26.2` | `ThrowingDisc-RP-26.2.zip` | 25 | `88` | `4a03b8b289665018313936c829043f38eb4f866c` |
| **26.1** | Purpur / Paper / Spigot / Bukkit | `paper/paper-26.1` | `ThrowingDisc-RP-26.1.zip` | 25 | `84` | `fb370d588d71332de217c8aa010320aea9aab539` |
| **1.21.11** | Purpur / Paper / Spigot / Bukkit | `paper/paper-1.21.11` | `ThrowingDisc-RP-1.21.11.zip` | 21 | `75` | `e6bd17ed8f685b45dc6a217570c9f121568653ea` |
| **1.21.4** | Purpur / Paper / Spigot / Bukkit | `paper/paper-1.21.4` | `ThrowingDisc-RP-1.21.4.zip` | 21 | `46` | `8e33cedb3bdda0e5283081e2b76c84cff538a798` |

No external library plugins are required (`kotlin-stdlib` is shaded and relocated inside each JAR).

### Installation

1. Download the release matching your server version from [Releases](https://github.com/wh4cat7ersss/ThrowingDisc/releases) or build from source with `./gradlew build`.
2. Drop `ThrowingDisc-1.0.0-<version>.jar` into your server's `plugins` folder.
3. Distribute `ThrowingDisc-RP-<version>.zip` to players via their client `resourcepacks` directory or `resource-pack` + `resource-pack-sha1` in `server.properties`.
4. Start the server once to generate `plugins/ThrowingDisc/config.yml`.
5. Adjust language, flight physics, sound pitches, or tier stats if desired, then run `/tg reload`.

### Commands

Main command: `/throwingdisc` · Short alias: `/tg` (also `/tdisc`, `/disc`):

- `/tg show` — open the 5-slot Hopper menu displaying all 5 Throwing Discs; left-click a disc to receive `1`.
- `/tg give <id> [@s/@p/@a/@r/@e/player]` — give a Throwing Disc (or `all`) to a player or entity selector.
- `/tg reload` — reload `config.yml` and re-register crafting and smithing recipes.

Requires permission `throwingdisc.admin` (granted to server operators by default).

### Item IDs & Crafting

Every disc uses `CustomModelData = 1` on its corresponding hoe (`copper_hoe` on `1.21.11+` and `stone_hoe` on `1.21.4` for the Copper tier). Hoe dirt-tilling and block-mining speed bonuses are disabled.

| ID for `/tg give` | English Name | Russian Name | Damage (Thrown / Melee) | Durability | Max Bounces | Recipe |
| --- | --- | --- | --- | --- | --- | --- |
| `copper_disc` | Copper Throwing Disc | Медный метательный диск | `5.0` / `4.0` | `190` | `4` | Ring of 4 Copper Ingots |
| `iron_disc` | Iron Throwing Disc | Железный метательный диск | `6.0` / `5.0` | `250` | `5` | Ring of 4 Iron Ingots |
| `golden_disc` | Golden Throwing Disc | Золотой метательный диск | `4.5` / `3.5` | `64` | `6` | Ring of 4 Gold Ingots |
| `diamond_disc` | Diamond Throwing Disc | Алмазный метательный диск | `7.0` / `6.0` | `1561` | `6` | Ring of 4 Diamonds |
| `netherite_disc` | Netherite Throwing Disc | Незеритовый метательный диск | `8.0` / `7.0` | `2031` | `7` | Smithing Table (`Diamond Disc` + `Template` + `Netherite Ingot`) |

All crafting and smithing recipes unlock automatically in the green Recipe Book (`Knowledge Book`).

### Localization (`settings.language`)

- `auto` *(default)* — automatically uses **Russian** for players whose Minecraft client language is set to Russian (`ru_*`), and **English** for players using **any other client language**.
- `en` — forces **English** globally across all item names, menus, recipes, and messages.
- `ru` — forces **Russian** globally across all item names, menus, recipes, and messages.

### Mechanics

- **Zero-Gravity `ItemDisplay` Flight:** `1.3x` display scale, `40°/tick` spin, and smooth `±10°` gyroscopic wobble with sign-matched quaternion SLERP interpolation.
- **Vector Ricochets:** clean reflections off walls, floors, ceilings, and tight 90° corners, extending air time per bounce. Soft blocks (wool, leaves, moss, hay, honey, sponge, powder snow) absorb momentum and trigger immediate boomerang return.
- **Two-Way Piercing:** slices through multiple mobs both on the outward throw and on the curved return flight back into the exact slot it was thrown from (supports both Main Hand and Off-Hand).
- **World & Combat Interactions:** shatters decorated pots mid-flight, rings bells, triggers target blocks and buttons, detonates End Crystals, bounces off raised shields, and supports Smithing upgrades & Anvil enchanting (`Sharpness`, `Smite`, `Bane of Arthropods`, `Fire Aspect`, `Knockback`, `Unbreaking`, `Mending`).

---

<a id="русский"></a>

## Русский

Open-source плагин на метательные диски для серверов **Purpur, Paper, Spigot и CraftBukkit**, созданный **WHersss**. Переносит оружие **Throwing Disc** (анонс Mojang / порт *Throwing Disc Backport*) на серверную сторону без клиентских модов вместе с отдельными ресурспаками под `1.21.4`, `1.21.11`, `26.1`, `26.2` и `26.3`.

Предметы оформлены как нативные ванильные оружия через `item_name` без курсива, зелёные атрибуты урона и скорости атаки, физику полёта на `ItemDisplay` с гироскопическим шатанием, векторными рикошетами, двусторонним пробитием и автоматической локализацией **RU / EN**.

### Установка

1. Скачай релиз под версию сервера из раздела [Releases](https://github.com/wh4cat7ersss/ThrowingDisc/releases) или собери проект командой `./gradlew build`.
2. Перемести `ThrowingDisc-1.0.0-<версия>.jar` в папку `plugins`.
3. Подключи `ThrowingDisc-RP-<версия>.zip` игрокам локально в `resourcepacks` либо через `resource-pack` и `resource-pack-sha1` в `server.properties` (SHA‑1 указаны в таблице выше).
4. Запусти сервер для генерации `plugins/ThrowingDisc/config.yml`.
5. При необходимости настрой язык, физику, звуки и характеристики тиров, после чего выполни `/tg reload`.

### Команды и локализация

Основная команда — `/throwingdisc`, короткий алиас — `/tg` (также `/tdisc`, `/disc`), право — `throwingdisc.admin`:

- `/tg show` — открыть меню-воронку (`HOPPER`) на 5 слотов со всеми дисками; ЛКМ выдаёт 1 диск.
- `/tg give <id> [@s/@p/@a/@r/@e/ник]` — выдать диск (или `all`) игроку либо по селектору.
- `/tg reload` — перезагрузить `config.yml` и рецепты.

Параметр `settings.language` в `config.yml`:

- `auto` *(по умолчанию)* — если у игрока в клиенте стоит русский язык (`ru_*`), весь плагин, меню и названия дисков для него отображаются **на русском**; если стоит любой другой язык — **на английском**.
- `ru` — принудительно включает **только русский язык** для всех игроков на сервере.
- `en` — принудительно включает **только английский язык** для всех игроков на сервере.

---

## Building from Source / Сборка из исходников

```bash
git clone https://github.com/wh4cat7ersss/ThrowingDisc.git
cd ThrowingDisc
./gradlew build
```

Compiled JARs are placed in `paper/paper-<version>/build/libs/` (`1.21.x` modules target JDK 21; `26.x` modules target JDK 25).

## License / Лицензия

Copyright (c) 2026 **WHersss**. Released as open-source software under the [MIT License](LICENSE). Disc textures are based on *Throwing Disc Backport* assets.
