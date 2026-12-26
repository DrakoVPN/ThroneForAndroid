<div align="center">

<img src=".github/images/logo.png" width="128" alt="Логотип Throne">

# Throne for Android

**Android-клиент прокси на основе [sing-box](https://github.com/SagerNet/sing-box)**

[![Release](https://img.shields.io/github/v/release/throneproj/ThroneForAndroid?style=flat-square&label=release&color=2F80ED)](https://github.com/throneproj/ThroneForAndroid/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/throneproj/ThroneForAndroid/total?style=flat-square&logo=github&label=downloads)](https://github.com/throneproj/ThroneForAndroid/releases)
[![Stars](https://img.shields.io/github/stars/throneproj/ThroneForAndroid?style=flat-square&logo=github&label=stars)](https://github.com/throneproj/ThroneForAndroid/stargazers)
[![License](https://img.shields.io/github/license/throneproj/ThroneForAndroid?style=flat-square&color=6E7781)](LICENSE)
[![Telegram](https://img.shields.io/badge/Telegram-@ThroneProj-26A5E4?style=flat-square&logo=telegram&logoColor=white)](https://t.me/ThroneProj)
[![Sponsor](https://img.shields.io/badge/Sponsor-Throne-EA4AAA?style=flat-square&logo=githubsponsors&logoColor=white)](#поддержка-throne)

</div>

Throne for Android управляет профилями прокси и подписками, маршрутизирует трафик с помощью профилей маршрутизации на основе правил и работает как VPN или как сервис только с прокси. Он использует ядро и модель данных десктопного [Throne](https://github.com/throneproj/Throne), поэтому профили, share-ссылки, профили маршрутизации и резервные копии `.thrbackup` свободно переносятся между ними. Инструкции и руководства — в [документации](https://throneproj.github.io).

## Возможности форка

Этот форк добавляет:

- **Безопасные дефолты**. Стандартный routing profile - «Bypass Russia», SOCKS inbound отключён. Routing профиль подписки теперь используется по умолчанию.
- **Улучшения в UI**. Теперь выглядит более похожим на NekoBox. Улучшена карточка подписки.
- **Вкладка «Антивирус»** со сканированием установленных приложений по встроенному списку (`app/src/main/assets/blacklist_apps.json`), сгруппированному по разработчикам. Категории: **Максимальная опасность** (мессенджер MAX), **Красный** (сервисы из белого списка), **Жёлтый** (прочие нежелательные) и **Зелёный** (под вопросом). Приложения можно удалять по одному или пакетно, а список — обновлять с GitHub или пересобирать со страниц разработчиков RuStore командой `python3 tools/fetch_rustore.py`.
- **Автоматические исключения для приложений:** пакеты из чёрного списка всегда исключаются из VPN. Если режим Apps VPN выключен, приложение переключается в режим исключений и добавляет их; в режиме «только выбранные» они убираются из выбранных приложений.
- **Предупреждение при запуске:** при открытии приложения из лаунчера показывается предупреждение, если установлены MAX или Яндекс Браузер.
- **Обновлённые значения по умолчанию и защита:** MTU 1500, geo-данные XTLS по умолчанию, автообновление подписок каждые 1440 минут, поддержка комментариев в списке проксируемых приложений и подтверждение перед отключением защиты исключённых приложений.

<p align="center">
  <img width="300" alt="Главный экран Throne for Android" src=".github/images/screenshot.png" />
</p>

## Установка

APK для arm64-v8a, armeabi-v7a и x86_64 доступны в [GitHub Releases](https://github.com/throneproj/ThroneForAndroid/releases) вместе с файлом `SHA256SUMS` для проверки. Throne работает на Android 7.0 (API 24) и новее, включая Android TV.

### Обновление с 1.x
Начиная с v2.0.0 релизы подписаны новым ключом, поэтому Android не установит их поверх версии 1.x (конфликт подписей). Сначала удалите старый релиз, затем заново импортируйте подписки и профили: старые локальные конфигурации не переносятся.

## Поддерживаемые протоколы

- SOCKS
- HTTP(S)
- Shadowsocks
- Trojan
- VMess
- VLESS
- TUIC
- Hysteria
- Hysteria2
- AnyTLS
- Mieru
- Snell
- TrustTunnel
- ShadowTLS
- Wireguard
- AmneziaWG
- MASQUE
- SSH
- DNSTT / VayDNS
- MasterDNS
- Xray VLESS (XHTTP/XDrive)
- Custom Outbound (Sing-box и Xray)
- Custom Config (Sing-box и Xray)
- Цепочки исходящих подключений

Некоторые протоколы апстрима (NaïveProxy, OpenVPN/OpenConnect, IKEv2, SSTP) намеренно скрыты в этой сборке для уменьшения размера APK.

## Форматы подписок

Поддерживаются различные форматы, включая share-ссылки, разные JSON-представления конфигов Sing-box и формат ссылок v2rayN, а также ограниченная поддержка форматов Shadowsocks и Clash.

Также поддерживаются диплинки; подробнее — в [документации](https://throneproj.github.io/advanced/deeplinks/).

## Поддержка Throne

Если Throne вам полезен, вы можете поддержать его разработку через [GitHub Sponsors](https://github.com/sponsors/Mahdi-zarei) или пожертвованием криптовалюты на один из адресов:

| Монета | Сеть | Адрес |
|:--|:--|:--|
| **USDT** · **TRX** | TRON (TRC20) | `THR2gbWMaTZh8ACk3VYAAyNRVffvdTRikj` |
| **USDT** · **USDC** | BNB Smart Chain (BEP20) · Ethereum (ERC20) | `0x7c2dF1867f5AaEE807a835fB3c55E4de4507888A` |
| **XMR** | Monero | `4AYwwN8qMQCSUb3XfwzfrLNPMHfDme6U7CmNtQY4idCF8GtHHLG68VA3iZK867ypuKFr8J7CjXiJ96eFUA2T6aLVRUbgY3A` |

## Благодарности

- [SagerNet/sing-box](https://github.com/SagerNet/sing-box)
- [XTLS/Xray-core](https://github.com/xtls/xray-core)
- [MatsuriDayo/NekoBoxForAndroid](https://github.com/MatsuriDayo/NekoBoxForAndroid)
- [SagerNet/SagerNet](https://github.com/SagerNet/SagerNet)
- [shadowsocks/shadowsocks-android](https://github.com/shadowsocks/shadowsocks-android)
