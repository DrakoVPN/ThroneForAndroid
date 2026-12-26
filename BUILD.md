# Сборка Arrow для Android

Команды ниже рассчитаны на Linux и Bash. Выполняйте их из корня репозитория, где лежат `gradlew` и `nb4a.properties`.

## Быстрая пересборка

Если ядро и ресурсы уже подготовлены, после изменений Kotlin или XML достаточно одной команды:

```bash
./gradlew :app:assembleOssDebug
```

Подписанные тестовым ключом APK появятся в `app/build/outputs/apk/oss/debug/`. Для большинства телефонов нужен `Arrow-<версия>-arm64-v8a-debug.apk`. Также собираются `armeabi-v7a` и `x86_64`.

## Первая сборка после клонирования

Gradle сам не собирает `ThroneCore.aar` и не загружает встроенные ресурсы. Они не хранятся в Git. Выполните следующие шаги **в одном сеансе Bash**. Для первой сборки нужен доступ к GitHub, Go-модулям и репозиториям Gradle.

### 1. Подготовить окружение

Нужны Git, curl, tar, Python 3, Go 1.27.5, JDK и Android SDK с Command-line Tools. Отдельно устанавливать Gradle не нужно. Ниже указаны пути и версии локальной сборки; замените пути на свои. В CI используются JDK 17 и NDK `28.2.13676358`.

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
export ANDROID_HOME="$HOME/.sdk"
export ANDROID_NDK_HOME="$ANDROID_HOME/ndk/29.0.14206865"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

javac -version
go version
sdkmanager --licenses
sdkmanager 'platform-tools' 'platforms;android-36' 'build-tools;35.0.1' 'ndk;29.0.14206865'
```

Если SDK и NDK уже установлены, команды `sdkmanager` можно пропустить.

### 2. Собрать ядро и схему sing-box

Используйте ревизию `THRONE_CORE_REF` из `nb4a.properties`: Android-клиент зависит от API именно этой версии. При изменении ревизии повторите этот раздел. Скрипт `buildScript/strip_core_tags.sh` убирает из тегов ядра вырезанные в форке протоколы (`openvpn`, `openconnect`, `ikev2`, `sstp`, `naive`).

```bash
set -eo pipefail
ROOT="$PWD"
REF=$(sed -n 's/^THRONE_CORE_REF=//p' nb4a.properties | tr -d '[:space:]')
test -n "$REF"
CORE_DIR=$(mktemp -d)

export GOBIN="$(go env GOPATH)/bin"
export PATH="$GOBIN:$PATH"
go install github.com/sagernet/gomobile/cmd/gomobile@v0.1.13 \
           github.com/sagernet/gomobile/cmd/gobind@v0.1.13

git init -q "$CORE_DIR"
git -C "$CORE_DIR" fetch --depth 1 https://github.com/throneproj/Throne.git "$REF"
git -C "$CORE_DIR" checkout --detach FETCH_HEAD
bash "$ROOT/buildScript/strip_core_tags.sh" "$CORE_DIR"
mkdir -p app/libs app/src/main/assets/schema
(
    cd "$CORE_DIR"
    DEST="$ROOT/app/libs" bash script/build_android.sh
    cd core
    source ../script/go_core.sh
    CGO_ENABLED=0 go run -trimpath -ldflags=-checklinkname=0 \
        -tags "$CORE_ANDROID_TAGS,with_purego" ./cmd/schemagen \
        -o "$ROOT/app/src/main/assets/schema/sing-box.json"
)
test -s app/libs/ThroneCore.aar
test -s app/src/main/assets/schema/sing-box.json
```

После успешной сборки временный каталог `$CORE_DIR` с исходниками ядра можно удалить. Готовые файлы остаются в `app/`.

### 3. Загрузить профили маршрутизации и правила

```bash
set -eo pipefail
ASSETS=app/src/main/assets
mkdir -p "$ASSETS/routeprofiles/profile"

curl -fsSL --retry 3 -o "$ASSETS/routeprofiles/srslist.h" \
    https://raw.githubusercontent.com/throneproj/routeprofiles/rule-set/srslist.h
curl -fsSL --retry 3 https://codeload.github.com/throneproj/routeprofiles/tar.gz/refs/heads/profile \
    | tar -xz --strip-components=1 -C "$ASSETS/routeprofiles/profile"
bash buildScript/fetch_rulesets.sh "$ASSETS/rule-sets" "$ASSETS/routeprofiles/srslist.h"
test -s "$ASSETS/routeprofiles/srslist.h"
```

Панель sing-box в эту сборку не входит и при сборке не загружается.

### 4. Собрать, проверить и установить APK

```bash
./gradlew :app:assembleOssDebug
APK_DIR=app/build/outputs/apk/oss/debug
for apk in "$APK_DIR"/Arrow-*-debug.apk; do
    "$ANDROID_HOME/build-tools/35.0.1/apksigner" verify --verbose "$apk"
done
```

Для установки через USB включите отладку на телефоне и подтвердите доступ к нему. Пример для ARM64:

```bash
adb devices
adb shell getprop ro.product.cpu.abi
adb install -r app/build/outputs/apk/oss/debug/Arrow-*-arm64-v8a-debug.apk
```

## Релизная сборка

```bash
./gradlew :app:assembleOssRelease
```

Результат: `app/build/outputs/apk/oss/release/`. Пакет релиза — `io.deathwing.arrow`, тестовой версии — `io.deathwing.arrow.debug`.

Без ключа релизные APK не подписаны. Для подписи Gradle читает из окружения `SIGNING_KEYSTORE_B64` (хранилище ключей в Base64), `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` и необязательный `SIGNING_KEY_PASSWORD` (по умолчанию пароль хранилища). Расчёт `UPDATE_SIGNER_SHA256` для встроенного обновления показан в [сценарии CI](.github/actions/android-build/action.yml).

## Если сборка остановилась

- `Unresolved reference 'throneproj'` или `Mobile` — проверьте `app/libs/ThroneCore.aar` и повторите шаг 2 с текущим `THRONE_CORE_REF`.
- `javac: executable file not found` — проверьте, что установлен полный JDK и `$JAVA_HOME/bin` входит в `PATH`.
- `No cached version ... available for offline mode` — запустите Gradle без `--offline`, чтобы он загрузил недостающие зависимости.
