# InviZible WG

![GitHub release (latest by date)](https://img.shields.io/github/v/release/ulas2205/InviZible-WG?style=plastic)
![GitHub Releases](https://img.shields.io/github/downloads/ulas2205/InviZible-WG/latest/total?color=blue&style=plastic)

### Download

- Android APK (arm64): [invizible-wg-7.6.0-wg1-arm64.apk](https://github.com/ulas2205/InviZible-WG/releases/download/v7.6.0-wg1/invizible-wg-7.6.0-wg1-arm64.apk)
- All releases: [Releases](https://github.com/ulas2205/InviZible-WG/releases)

## About this fork

InviZible WG is a fork of **[InviZible](https://github.com/Gedsh/InviZible) by Gedsh**, with added **WireGuard** support: import WireGuard profiles (single `.conf` or ZIP), run them through the official WireGuard tunnel library, optionally route WireGuard DNS through DNSCrypt, and include/exclude individual apps.

Maintained by **Ulaş Çavuşoğlu** ([@ulas2205](https://github.com/ulas2205)).

Original project: https://github.com/Gedsh/InviZible — all credit for the original Tor/DNSCrypt/I2P work goes to Gedsh and the upstream contributors. This fork is developed independently and is not affiliated with the upstream project.

Licensed under the **GNU General Public License v3** (see `LICENSE`).

## Thank you

A big thank you to **@Gedsh** — the original author of InviZible — for years of open-source work on Tor, DNSCrypt and I2P privacy on Android. This fork, and its new WireGuard support, exists only because that work was shared freely. Thank you, Gedsh!

## Android application for online privacy and security

*Preserves privacy, prevents tracking, and provides access to restricted and hidden online content*

**InviZible Pro** combines the strengths of **Tor**, **DNSCrypt**, and **Purple I2P** to provide a comprehensive solution for online privacy, security, and anonymity.

### Tor
* Hides user's identity and location
* Defends against traffic analysis and censorship
* Protects online activities from surveillance
* Routes traffic through multiple servers
* Provides access to "onion" websites
* Open-source

### DNSCrypt
* Secures DNS traffic with encryption
* Verifies DNS server legitimacy using cryptographic keys
* Shields against DNS-based attacks like spoofing
* Guards against eavesdropping and DNS query logging
* Can block ads *
* Can protect against dangerous and malicious sites *
* Can block "adult" sites *
* Open-source

**Depending on the selected dnscrypt server*
**(Not available in Google Play version!)**

### Purple I2P
* Provides anonymous communication network
* Conceals users' identities and activities
* Defends against surveillance
* Ensures secure data transmission
* Distributed and self-organizing network
* Provides access to "i2p" websites (eepsites)
* Open-source

To start using **InviZible Pro**, all you need is an Android phone.
Just run all three modules and enjoy safe and comfortable internet surfing. However,
if you want to get full control over the application and your internet connection - no problem!
There is access to a large number of both simple and professional settings.
You can flexibly configure **InviZible Pro** itself, as well as its modules - **DNSCrypt**,
**Tor** and **Purple I2P**, to satisfy the most non-standard requirements.

**InviZible Pro** is an all-in-one application. After installation, you can remove all of your VPN applications and ad blockers.
 In most cases, **InviZible Pro** works better, is more stable, and faster than free VPNs.
 It does not contain any ads, bloatware and does not spy upon its users.
 
### Why InviZible Pro is better than other similar applications:
* Privacy Protection: Guards your online activities.
* Anonymous Browsing: Conceals your identity.
* Secure DNS Encryption: Protects your DNS queries.
* Anonymity Network Integration: Utilizes Tor, DNSCrypt, and Purple I2P.
* Firewall: Safeguards against unauthorized access.
* Access to Restricted Content: Unblocks blocked websites.
* Anti-Tracking Measures: Prevents tracking of your online behavior.
* Hidden Network Access: Connects to "onion" and "i2p" websites.
* Open-Source: Transparent and community-driven.
* User-Friendly Design: Simple and intuitive interface.

## Compatibility

**InviZible Pro** can be used both with a rooted or non-rooted device.

Please visit the [upstream wiki](https://github.com/Gedsh/InviZible/wiki) to find out how to use the original app.

Depending on the rooting method and device specifics, an application may be incompatible with some android phones.


## Support

For this fork (WireGuard support and releases), contact the maintainer:

- **Maintainer:** Ulaş Çavuşoğlu — [@ulas2205](https://github.com/ulas2205)
- **Issues / questions / feature requests:** [GitHub Issues for this repository](https://github.com/ulas2205/InviZible-WG/issues)

### Upstream project (original InviZible Pro, not this fork)

- Official site: [invizible.net](https://invizible.net)
- Telegram channel: [InviZiblePro](https://t.me/InviZiblePro)
- Telegram group: [InviZiblePro_Group](https://t.me/InviZiblePro_Group)
- Matrix group: [Matrix](https://matrix.to/#/#invizible-pro-en:matrix.org)
- For Russian-speaking users: Telegram [InviZiblePro](https://t.me/InviZibleProRus) / [group](https://t.me/InviZibleProRus_Group) / [Matrix](https://matrix.to/#/#invizible-pro-ru:matrix.org)

Upstream support covers the latest **InviZible Pro** only, and does not cover
unrelated topics or building/developing upstream yourself.

## Contributing

#### Building
To clone a project, use the command:
```bash
git clone --recursive https://github.com/Gedsh/InviZible
```

To build **InviZible Pro** please use **Android Studio**.

If you see something like this:
_Illegal character in opaque part at index 2: C:\KStore\keystore.properties_

Please comment lines of the settings.gradle file in the project root, as shown below:

```bash
include ':tordnscrypt', ':filepicker'
project(':filepicker').projectDir = new File('android-filepicker/filepicker')
//Please comment line below if you are not the project owner
//project(':tordnscrypt').buildFileName = 'owner.gradle'
```

It is expected that you can solve build problems yourself, so there is no support for building. 
If you cannot build yourself, there are prebuilt versions of **InviZible Pro** available [here](https://github.com/Gedsh/InviZible/releases/latest).

#### Translating

[Translate InviZible on Hosted Weblate](https://hosted.weblate.org/engage/invizible/).

[![Translation status](https://hosted.weblate.org/widgets/invizible/-/multi-auto.svg)](https://hosted.weblate.org/engage/invizible/?utm_source=widget)

## Attribution

InviZible Pro uses:

* [DNSCrypt](https://github.com/jedisct1/dnscrypt-proxy)
* [Tor](https://www.torproject.org/)
* [Purple I2P](https://github.com/PurpleI2P/i2pd)
* [Chainfire/libsuperuser](https://github.com/Chainfire/libsuperuser)
* [jaredrummler/AndroidShell](https://github.com/jaredrummler/AndroidShell)
* [NetGuard](https://github.com/M66B/NetGuard)
* [Angads25/android-filepicker](https://github.com/Angads25/android-filepicker)
* [meefik/busybox](https://github.com/meefik/busybox)

This product is produced independently from the **Tor®**, **DNSCrypt**, **Purple I2P** software 
and carries no guarantee from The Above Projects about quality, suitability or anything else.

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

## License

[GNU General Public License version 3](https://www.gnu.org/licenses/gpl-3.0.txt)

Copyright (c) 2019-2026 Garmatin Oleksandr invizible.soft@gmail.com

WireGuard fork modifications Copyright (c) Ulaş Çavuşoğlu (https://github.com/ulas2205)

All rights reserved

This file is part of **InviZible Pro**.

**InviZible Pro** is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your discretion) any later version.

**InviZible Pro** is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.

You should have received a copy of the GNU General Public License along with **InviZible Pro**. If not, see [http://www.gnu.org/licenses/](https://www.gnu.org/licenses/)


