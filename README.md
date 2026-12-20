<div align="center">

<img src="docs/readme/nexus.png" width="116" alt="">

# NEXUS.net

**VPN-клиент для Android на базе Xray Core**

<a href="https://github.com/huqore/nexus.net/releases/latest"><img src="docs/readme/download.svg" width="206" alt="Скачать APK для Android"></a>

[Сайт](https://nexusnet.click/) · [Telegram-бот](https://t.me/NEXUSnet_robot) · [Поддержка](https://t.me/NEXUS_net_support)

<br>

<img src="docs/readme/material-you.png" width="30%" alt="Material You — главный экран с фигурной кнопкой подключения">&nbsp;&nbsp;<img src="docs/readme/liquid-glass.png" width="30%" alt="Liquid Glass — стеклянная кнопка и панель со статистикой">&nbsp;&nbsp;<img src="docs/readme/fluent.png" width="30%" alt="Fluent — главный экран с круглой кнопкой и карточками">

<sub>Material You &nbsp; · &nbsp; Liquid Glass &nbsp; · &nbsp; Fluent</sub>

</div>

## Как подключиться

1. Скачайте файл `.apk` со [страницы загрузки](https://github.com/huqore/nexus.net/releases/latest) и установите его на телефон или планшет.
2. Выберите «Войти через Telegram» или «Войти через сайт». При активной подписке список серверов загрузится автоматически.
3. Выберите сервер или оставьте «Автовыбор». Нажмите кнопку подключения и подтвердите запрос Android на создание VPN-соединения.

Обновления можно устанавливать прямо в приложении. [История изменений](https://github.com/huqore/nexus.net/releases)

## Возможности

- **Выбор сервера.** Сравните пинг во вкладках «Все», «AI» и «Игры». Чтобы измерить задержку для одного сервера, зажмите его в списке.
- **VPN для отдельных приложений.** Выберите, какие приложения будут работать через VPN, а какие подключатся напрямую.
- **Управление с рабочего стола.** Включайте VPN и меняйте сервер через виджет. Для быстрого подключения есть плитка в шторке Android.
- **Компоновка экрана.** В компактном режиме кнопка подключения находится под списком серверов. На широком экране список и кнопка подключения расположены рядом.
- **Оформление.** Выберите Material You, Liquid Glass или Fluent. Включите тему «Обои», чтобы цвета подстроились под фон телефона, или поставьте в приложении своё фото.
- **Котокролы.** В разделе «Мемасики» можно собрать коллекцию скинов и выбрать, кто будет бегать по экрану.

## Поддержка

Если что-то не работает, откройте «Настройки» → «О приложении» → «Сообщить о проблеме» или напишите [в поддержку](https://t.me/NEXUS_net_support).

<details>
<summary><b>Сборка из исходников</b></summary>

Требования к JDK и Android SDK указаны в [настройках сборки](app/build.gradle.kts). Укажите путь к SDK в `local.properties` по [образцу](local.properties.example).

```sh
./gradlew assembleDebug
```

В Windows выполните `gradlew.bat assembleDebug`. Если `app/libs/libv2ray.aar` отсутствует, Gradle скачает библиотеку при первой сборке.

</details>

## Лицензия

© NEXUS.net. **Все права на собственный код приложения защищены (All Rights Reserved).** Исходники опубликованы для ознакомления. Условия использования приведены в [LICENSE](LICENSE). У [сторонних компонентов](THIRD-PARTY.md) свои лицензии.
