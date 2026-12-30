<div align="center">

<img src="assets/readme/banner.svg" width="100%" alt="Значок MegaPlayer между звуковой волной и кадрами видео">

# MegaPlayer

**Музыка, YouTube и ваши видео. Одно приложение вместо трёх**

[![Последняя версия](https://img.shields.io/github/v/release/Galis228/MegaPlayer?style=flat-square&label=%D0%B2%D0%B5%D1%80%D1%81%D0%B8%D1%8F&labelColor=121314&color=FF8A65)](https://github.com/Galis228/MegaPlayer/releases/latest)
[![Android 7.0 и новее](https://img.shields.io/badge/Android-7.0%2B-4DD0C1?style=flat-square&labelColor=121314)](#установка)
[![Лицензия GPL-3.0](https://img.shields.io/badge/%D0%BB%D0%B8%D1%86%D0%B5%D0%BD%D0%B7%D0%B8%D1%8F-GPL--3.0-B7C4FF?style=flat-square&labelColor=121314)](LICENSE)

### [Скачать MegaPlayer.apk](https://github.com/Galis228/MegaPlayer/releases/latest)

</div>

<img src="docs/menus.webp" width="100%" alt="Пять телефонов с меню MegaPlayer: аккаунт, эквалайзер, плеер, таймер сна и скорость видео, каждый в своём цвете">

<p align="center"><sub>Так выглядят меню. Песня и канал придуманы для примера.</sub></p>

Обычно музыка живёт в одном приложении, ролики в другом, а видео из галереи в третьем. Здесь всё это рядом:
музыка, YouTube и Shorts переключаются вкладками наверху, а видео с телефона открываются из меню аккаунта.

Привычное из YouTube и YouTube Music осталось на своих местах, поэтому расписывать его не будем.
Ниже только то, чего в них нет или что там просят купить с Premium.

## <img src="assets/readme/online-video.svg" width="32" align="top" alt=""> Смотреть спокойнее

Ведущий начал рассказывать про спонсора? Плеер сам перескочит дальше. Места с рекламой отмечают зрители
в SponsorBlock, а вы решаете, что пропускать: рекламу, заставки, просьбы поставить лайк.

Экран можно погасить, и ролик продолжит звучать. Можно свернуть его в маленькое окно или скачать в дорогу,
целиком или только звук. Подписка для этого не нужна.

## <img src="assets/readme/music.svg" width="32" align="top" alt=""> Слушать по-своему

Музыка тоже играет в фоне и скачивается без подписки. А ещё можно:

- **настроить звук**: эквалайзер встроен в плеер, есть готовые пресеты и свои профили
- **включить «Микс»**, и песни плейлиста будут перетекать одна в другую, как у диджея
- **поменять темп и высоту**, если песню хочется быстрее, медленнее или в другой тональности
- **поправить текст песни**, если в нём ошибка или строчки спешат
- **забрать свои плейлисты** из Spotify, Apple Music, Deezer, TIDAL и Amazon Music

## <img src="assets/readme/phone-video.svg" width="32" align="top" alt=""> Открыть видео с телефона

Фильмы и ролики из памяти телефона открываются здесь же и помнят, где вы остановились. Яркость и громкость
меняются движением пальца, озвучку и субтитры можно выбрать, а субтитры ещё и подключить своим файлом.

## <img src="assets/readme/look.svg" width="32" align="top" alt=""> Сделать своим

Приложение берёт цвета с ваших обоев. Не нравится, выберите свой цвет или чистый чёрный фон. Меняются и шрифт,
и значок, и вид плеера, и то, насколько живо всё двигается. Даже жесты можно настроить под свою руку.

## Установка

1. Скачайте `MegaPlayer.apk` из [последнего релиза](https://github.com/Galis228/MegaPlayer/releases/latest).
2. Откройте файл на телефоне. Android может спросить, можно ли ставить приложения из этого источника, разрешите.
3. Готово. О новых версиях приложение сообщит само.

Нужен Android 7.0 или новее, а цвета с обоев работают с Android 12. В Google Play приложения нет, только здесь.

## Собрать самому

Подойдёт Linux или macOS. Скрипт `deps.sh` ставит JDK 25 и Android SDK.

```bash
git clone --recurse-submodules https://github.com/Galis228/MegaPlayer.git
cd MegaPlayer
./scripts/deps.sh
./gradlew :androidApp:assembleStandardDebug
```

Готовый файл появится в `androidApp/build/outputs/apk/standard/debug/`. Если на компьютере 8 ГБ памяти, добавьте
`--no-parallel --max-workers=1`. Подробности в [docs/development.md](docs/development.md).

<details>
<summary>Как выходят релизы</summary>

Каждый push в `main`, кроме правок документации, собирает подписанный APK и публикует релиз. Нужны секреты Actions
`KEYSTORE_BASE64` и `KEYSTORE_PASSWORD`.

</details>

## Лицензия

MegaPlayer — изменённая версия [Metrolist](https://github.com/MetrolistGroup/Metrolist), изменена 28.12.2026,
распространяется по лицензии [GPL-3.0](LICENSE).

Проект не связан с YouTube и Google.
