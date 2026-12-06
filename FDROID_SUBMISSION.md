* [x] The app complies with the [inclusion criteria](https://f-droid.org/docs/Inclusion_Policy/?title=Inclusion_Policy).
* [x] The app is not already [listed](https://gitlab.com/search?scope=issues&group_id=28397) in the repo or issue tracker.
* [x] The app has not already [been requested](https://gitlab.com/search?scope=issues&project_id=2167965)
* [x] The upstream app source code repo contains the app metadata in a Fastlane folder structure (`fastlane/metadata/android/en-US/`).
* [ ] The original app author has been notified, and does not oppose the inclusion. (Fork of Gedsh/InviZible, credited in README; author not notified yet.)
* [ ] Optionally donated to support the maintenance of this app in F-Droid.

---------------------

#### APPLICATION ID: com.prt.inviziblewg

```yaml
Categories:
  - DNS & Hosts
  - Firewall
  - Internet
  - Security
  - VPN & Proxy

License: GPL-3.0-or-later

AuthorName: Ulaş Çavuşoğlu
AuthorEmail: ulascavusoglu@gmail.com

WebSite: https://github.com/ulas2205/InviZible-WG
SourceCode: https://github.com/ulas2205/InviZible-WG

IssueTracker: https://github.com/ulas2205/InviZible-WG/issues

Bitcoin: bc1qwldk2dzlvxc6xqyvtxqz6ade90srvlxkvxfazs

AutoName: InviZible WG

RepoType: git
Repo: https://github.com/ulas2205/InviZible-WG.git
```

A full build recipe (adapted from the upstream InviZible Pro F-Droid
recipe) is in the app repo:
https://github.com/ulas2205/InviZible-WG/blob/main/metadata/com.prt.inviziblewg.yml

Note: the WireGuard tunnel library is consumed as the Maven dependency
`com.wireguard.android:tunnel:1.0.20260102` (Apache-2.0). If F-Droid
policy requires building it from source, it can be added as an srclib.

Why do you want this app added to F-Droid:

InviZible WG is a fork of Gedsh's InviZible Pro (already in F-Droid under
`pan.alexander.tordnscrypt.stable`) with one substantial addition:
WireGuard support. Upstream InviZible combines Tor, DNSCrypt and Purple
I2P, but has no WireGuard client. This fork adds a WireGuard tab built
on the official WireGuard tunnel library: profile import (single .conf
or ZIP), start/stop, optional routing of WireGuard DNS through
DNSCrypt, and per-app include/exclude filtering. The fork uses its own
application id (`com.prt.inviziblewg`), name and signing key, credits
the original author, and is published under GPL-3.0.

Summary:

Tor, DNSCrypt, I2P and WireGuard privacy proxy

Description:

InviZible WG is a fork of Gedsh's InviZible Pro with added WireGuard
support. It combines Tor, DNSCrypt and Purple I2P with the official
WireGuard tunnel library: import WireGuard profiles (single .conf
file or ZIP), start and stop tunnels, optionally route WireGuard
DNS through DNSCrypt, and include or exclude individual apps.

The original InviZible work is by Gedsh and the upstream contributors
(https://github.com/Gedsh/InviZible). This fork is independent and
not affiliated with the upstream project.
