# Сторонние компоненты Android-клиента

Уведомление [NEXUS.net](LICENSE) относится только к собственному коду проекта. Для перечисленных ниже компонентов действуют условия их авторов.

## Сетевые библиотеки

- [AndroidLibXrayLite](https://github.com/2dust/AndroidLibXrayLite/tree/v26.10.29) (`libv2ray.aar`) распространяется по [GNU LGPL 3.0](docs/licenses/LGPL-3.0.txt) с учётом [GNU GPL 3.0](docs/licenses/GPL-3.0.txt). [Исходники и инструкция по сборке](https://github.com/2dust/AndroidLibXrayLite/tree/v26.10.29#build-instructions).
- [Xray-core](https://github.com/XTLS/Xray-core/tree/0afec66085a85191e9dd2a4a6646c7c9a94688d1) входит в AndroidLibXrayLite и распространяется по [Mozilla Public License 2.0](docs/licenses/MPL-2.0.txt). Ревизия указана в [go.mod](https://github.com/2dust/AndroidLibXrayLite/blob/v26.10.29/go.mod).
- [hev-socks5-tunnel](https://github.com/heiher/hev-socks5-tunnel), [hev-socks5-core](https://github.com/heiher/hev-socks5-core), [hev-task-system](https://github.com/heiher/hev-task-system) и [обёртка YAML](https://github.com/heiher/yaml) — [MIT, © 2022 hev](docs/licenses/hev.txt).
- [lwIP](https://github.com/heiher/lwip) — [лицензия и уведомление об авторских правах](docs/licenses/lwIP.txt).
- [LibYAML](https://github.com/yaml/libyaml) — [MIT, Ingy döt Net и Kirill Simonov](docs/licenses/LibYAML.txt).

### Сборка с изменённой AndroidLibXrayLite

Соберите совместимую библиотеку по инструкции выше и поместите её в `app/libs/libv2ray.aar`. Если в [настройках сборки](app/build.gradle.kts) задана контрольная сумма `xrayAarSha256`, укажите SHA-256 своего файла в локальной копии проекта. Затем выполните `./gradlew assembleDebug` или `gradlew.bat assembleDebug` в Windows. Полученный APK подписывается локальным отладочным ключом.

## Интерфейс и среда выполнения

[AndroidX и Jetpack Compose](https://github.com/androidx/androidx), [Kotlin](https://github.com/JetBrains/kotlin), [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines), [OkHttp и DNS over HTTPS](https://github.com/square/okhttp), [Haze](https://github.com/chrisbanes/haze) и [Gradle Wrapper](https://github.com/gradle/gradle) распространяются по [Apache License 2.0](docs/licenses/Apache-2.0.txt).

[Russo One](https://github.com/google/fonts/tree/main/ofl/russoone) (`russo_one.ttf`, модификация Gameloft) — [SIL Open Font License 1.1](docs/licenses/RussoOne.txt).

Список прямых зависимостей этой ветки приведён в [app/build.gradle.kts](app/build.gradle.kts). Для конкретной сборки используйте исходники из соответствующего [релиза](https://github.com/huqore/nexus.net/releases).
