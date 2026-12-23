<div align="center">

<a href="https://github.com/huqore/nexus.net/releases/latest"><img src="docs/readme/hero.webp" width="100%" alt="NEXUS.net — VPN-клиент для Android: главный экран стиля NEXUS и компоновка «Орбита» с планетой серверов"></a>

<br>

<a href="https://github.com/huqore/nexus.net/releases/latest"><img src="docs/readme/download.webp" width="240" alt="Скачать APK для Android"></a>

[Сайт](https://nexusnet.click/) · [Telegram-бот](https://t.me/NEXUSnet_robot) · [Поддержка](https://t.me/NEXUS_net_support) · [История версий](https://github.com/huqore/nexus.net/releases)

</div>

## Стиль NEXUS

Кнопка подключения — живая капля в плетёном кольце, за ней волна или пульсирующая сетка. В компоновке «Орбита» вместо неё планета с серверами: нажмите на страну, чтобы выбрать сервер, или на спутник, и он найдёт самый быстрый.

## Живые темы

<img src="docs/readme/themes.webp" width="100%" alt="Планета «Орбиты» в шести темах: Rain, Meteor, Prism, Meadow, Maple и Ash">

Дождь, метеоры, осколки стекла, пух, кленовые листья и пепел. Всего тем шестнадцать, а в своей можно выбрать цвета и то, что падает на фоне. Тема «Обои» берёт цвета с экрана телефона.

## Ещё три стиля

<img src="docs/readme/styles.webp" width="100%" alt="Material You, Liquid Glass и Fluent">

Material You, Liquid Glass и Fluent. У каждого свои формы, анимации и фон.

## Возможности

- **Автовыбор.** Сравнивает пинг серверов и подключается к самому быстрому. На мобильном интернете начинает с серверов для обхода белых списков.
- **VPN для отдельных приложений.** Выберите, что идёт через VPN, а что напрямую. Российские приложения можно пустить мимо VPN одним переключателем.
- **Виджет и плитка в шторке.** Подключайтесь и меняйте сервер, не открывая приложение.
- **Планшеты и Meta Quest.** На широком экране подключение и серверы стоят рядом.
- **Котокролы.** Соберите коллекцию скинов, и котокролы будут бегать прямо по экрану.

## Как подключиться

1. Скачайте APK со [страницы загрузки](https://github.com/huqore/nexus.net/releases/latest) и установите его.
2. Войдите через Telegram или сайт. При активной подписке серверы загрузятся сами.
3. Нажмите на каплю и разрешите Android создать VPN-соединение.

Новые версии ставятся прямо из приложения, данные и настройки сохраняются.

Если что-то не работает, откройте «Настройки» → «Сообщить о проблеме» или напишите [в поддержку](https://t.me/NEXUS_net_support).

<details>
<summary><b>Сборка из исходников</b></summary>

<br>

Требования к JDK и Android SDK указаны в [настройках сборки](app/build.gradle.kts). Укажите путь к SDK в `local.properties` по [образцу](local.properties.example).

```sh
./gradlew assembleDebug
```

В Windows выполните `gradlew.bat assembleDebug`. Если `app/libs/libv2ray.aar` отсутствует, Gradle скачает библиотеку при первой сборке.

</details>

## Лицензия

© NEXUS.net. **Все права на собственный код приложения защищены (All Rights Reserved).** Исходники опубликованы для ознакомления. Условия использования приведены в [LICENSE](LICENSE). У [сторонних компонентов](THIRD-PARTY.md) свои лицензии.
