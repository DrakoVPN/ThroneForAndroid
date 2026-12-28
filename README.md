<div align="center">

<img src=".github/images/logo.svg" width="128" alt="Логотип Arrow">

# Arrow for Android

**Android-клиент прокси на основе [sing-box](https://github.com/SagerNet/sing-box) (а также форк [Throne](https://github.com/throneproj/ThroneForAndroid))**

[![Release](https://img.shields.io/github/v/release/DrakoVPN/ThroneForAndroid?style=flat-square&label=release&color=2F80ED)](https://github.com/DrakoVPN/ThroneForAndroid/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/DrakoVPN/ThroneForAndroid/total?style=flat-square&logo=github&label=downloads)](https://github.com/DrakoVPN/ThroneForAndroid/releases)
[![Stars](https://img.shields.io/github/stars/DrakoVPN/ThroneForAndroid?style=flat-square&logo=github&label=stars)](https://github.com/DrakoVPN/ThroneForAndroid/stargazers)
[![License](https://img.shields.io/github/license/DrakoVPN/ThroneForAndroid?style=flat-square&color=6E7781)](LICENSE)

</div>

Arrow - улучшенный форк Throne для Android.

Arrow управляет профилями прокси и подписками, маршрутизирует трафик с помощью профилей маршрутизации на основе правил и работает как VPN или как сервис только с прокси. Он использует ядро и модель данных десктопного [Throne](https://github.com/throneproj/Throne), поэтому профили, share-ссылки, профили маршрутизации и резервные копии `.thrbackup` свободно переносятся между ними. Инструкции и руководства — в [документации](https://throneproj.github.io).

## Возможности форка

Этот форк добавляет:

- **Безопасные дефолты**.
  - Стандартный routing profile - «Bypass Russia»
  - SOCKS inbound отключён.
  - Routing профиль подписки теперь используется по умолчанию.
- **Улучшения в UI**.
  - Убраны скругления - теперь выглядит более похожим на NekoBox.
  - Улучшена карточка подписки.
- **Вкладка «Антивирус»**
  - Автоматически ищет РКН-слоп на телефоне и исключает его из VPN.
  - Одна вкладка с полным списком всех нежелательных приложений и кнопкой «Удалить»
  - Список зашит в apk, также может быть обновлён с GitHub.
  - `tools/fetch_rustore.py` скачивает полный список из RuStore
- **Предупреждение при запуске:** при открытии приложения показывается предупреждение, если установлены MAX или Яндекс Браузер.
- **Обновлённые значения по умолчанию:**
  - MTU 1500
  - Geo-данные XTLS по умолчанию
  - Автообновление подписок каждые 1440 минут
  - Улучшенный список проксируемых приложений («Автоматический выбор прокси приложений»): в старом списке зачем-то были Яндекс.Браузер и VK
  - Подтверждение перед отключением защиты исключённых приложений.

<p align="center">
  <img width="300" alt="Главный экран Arrow" src=".github/images/screenshot.png" />
</p>

## Установка

APK для arm64-v8a, armeabi-v7a и x86_64 доступны в [GitHub Releases](https://github.com/DrakoVPN/ThroneForAndroid/releases). Arrow работает на Android 7.0 (API 24) и новее, включая Android TV.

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

**NaïveProxy, OpenVPN/OpenConnect, IKEv2, SSTP** намеренно удалены для сокращения размера APK.

## Форматы подписок

Поддерживаются различные форматы, включая share-ссылки, разные JSON-представления конфигов Sing-box и формат ссылок v2rayN, а также ограниченная поддержка форматов Shadowsocks и Clash.

Также поддерживаются диплинки; подробнее — в [документации](https://throneproj.github.io/advanced/deeplinks/).

## Поддержка Arrow

Если Arrow вам полезен, вы можете поддержать разработчиков Throne - подробнее смотрите в [README](https://github.com/throneproj/ThroneForAndroid) оригинального проекта.

## Благодарности

- [SagerNet/sing-box](https://github.com/SagerNet/sing-box)
- [XTLS/Xray-core](https://github.com/xtls/xray-core)
- [MatsuriDayo/NekoBoxForAndroid](https://github.com/MatsuriDayo/NekoBoxForAndroid)
- [SagerNet/SagerNet](https://github.com/SagerNet/SagerNet)
- [shadowsocks/shadowsocks-android](https://github.com/shadowsocks/shadowsocks-android)
- [throneproj/ThroneForAndroid](https://github.com/throneproj/ThroneForAndroid)
