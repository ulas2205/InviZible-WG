# InviZible WG

![GitHub release (latest by date)](https://img.shields.io/github/v/release/ulas2205/InviZible-WG?style=plastic)
![GitHub Releases](https://img.shields.io/github/downloads/ulas2205/InviZible-WG/latest/total?color=blue&style=plastic)

Tor + DNSCrypt + I2P privacy on Android — now with **WireGuard**.

Maintained by **Ulaş Çavuşoğlu** ([@ulas2205](https://github.com/ulas2205))

### Download

- Android APK (arm64): [invizible-wg-7.6.0-wg1-arm64.apk](https://github.com/ulas2205/InviZible-WG/releases/download/v7.6.0-wg1/invizible-wg-7.6.0-wg1-arm64.apk)
- All releases: [Releases](https://github.com/ulas2205/InviZible-WG/releases)

## What this fork adds

- **WireGuard profiles:** import a single `.conf` or a ZIP of profiles, run
  them through the official WireGuard tunnel library.
- **DNS via DNSCrypt** for WireGuard traffic (toggle in WG settings).
- **Per-app filtering** for WireGuard: include or exclude individual apps.
- Keeps the upstream Tor / DNSCrypt / I2P modules, firewall, and land/TCP
  fingerprint protections of the original project.

Root is required for the DNSCrypt iptables redirect used by the WG DNS mode.
For detailed usage of the original modules, see the
[upstream wiki](https://github.com/Gedsh/InviZible/wiki).

## About this fork

InviZible WG is a fork of **[InviZible](https://github.com/Gedsh/InviZible) by Gedsh**, with added **WireGuard** support.

Original project: https://github.com/Gedsh/InviZible — all credit for the original Tor/DNSCrypt/I2P work goes to Gedsh and the upstream contributors. This fork is developed independently and is not affiliated with the upstream project.

Licensed under the **GNU General Public License v3** (see `LICENSE`).

## Support

For this fork (WireGuard support and releases), contact the maintainer:

- **Maintainer:** Ulaş Çavuşoğlu — [@ulas2205](https://github.com/ulas2205)
- **Issues / questions / feature requests:** [GitHub Issues for this repository](https://github.com/ulas2205/InviZible-WG/issues)

### Upstream project (original InviZible Pro, not this fork)

- Official site: [invizible.net](https://invizible.net)
- Telegram channel: [InviZiblePro](https://t.me/InviZiblePro)
- Telegram group: [InviZiblePro_Group](https://t.me/InviZiblePro_Group)
- Matrix group: [Matrix](https://matrix.to/#/#invizible-pro-en:matrix.org)

## Building

```bash
git clone --recursive https://github.com/ulas2205/InviZible-WG.git
```

Open the project in **Android Studio** and build the `fdroidArm64` variant
(or use the Gradle wrapper: `./gradlew :tordnscrypt:assembleFdroidArm64Release`).
You are expected to solve build problems yourself; see the
[upstream wiki](https://github.com/Gedsh/InviZible/wiki) for upstream build notes.

## Donations

If this fork is useful to you, you can buy me a coffee:

**Bitcoin (BTC):**

```
bc1qwldk2dzlvxc6xqyvtxqz6ade90srvlxkvxfazs
```

**IBAN (bank transfer; payments must be made in TL):**

```
TR22 0003 2000 0000 0090 2780 07
Ulaş Çavuşoğlu
```

## Credits & License

A big thank you to **@Gedsh** — the original author of InviZible — for years
of open-source work on Tor, DNSCrypt and I2P privacy on Android. This fork,
and its WireGuard support, exists only because that work was shared freely.

This product is produced independently from the **Tor®**, **DNSCrypt**,
**Purple I2P** software and carries no guarantee from The Above Projects
about quality, suitability or anything else.

[GNU General Public License version 3](https://www.gnu.org/licenses/gpl-3.0.txt)

Copyright (c) 2019-2026 Garmatin Oleksandr invizible.soft@gmail.com

WireGuard fork modifications Copyright (c) Ulaş Çavuşoğlu (https://github.com/ulas2205)

**InviZible Pro** is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your discretion) any later version.

**InviZible Pro** is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.

You should have received a copy of the GNU General Public License along with **InviZible Pro**. If not, see [http://www.gnu.org/licenses/](http://www.gnu.org/licenses/)
