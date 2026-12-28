# MegaPlayer

Личный Android-плеер владельца (Galis228): YouTube Music + видео с телефона. Форк
[Metrolist](https://github.com/MetrolistGroup/Metrolist), GPL-3.0. Не публикуется в Google Play.
Отвечать по-русски. Не начинать работу без явной команды владельца: сначала план.

`AGENTS.md` и `docs/` пришли из Metrolist. Карта кода и описание сборки там верны, но правила для
авторов PR и список «Rejected features» к этому форку не относятся.

## Что своё

- `androidApp/src/main/kotlin/com/megaplayer/android/video/`
  - `VideoLibraryActivity` — список видео, папки, поиск, «Продолжить просмотр», отдельная иконка «Видео»
  - `VideoPlayerActivity` — плеер на Media3: жесты, дорожки, субтитры, таймер сна, PiP, блокировка
  - `VideoPlaybackService`, `VideoPlayerHolder` — общий ExoPlayer и звук в фоне
  - `VideoStore` — MediaStore, позиции просмотра, настройки
- `AppUpdateManager.kt` — обновления берутся из релизов `Galis228/MegaPlayer`, файл `MegaPlayer.apk`
- `applicationId` = `com.galis228.megaplayer`; пакет кода `com.megaplayer.android`
- Тексты видеоплеера написаны прямо в Kotlin по-русски

## Название и связь с Metrolist

- Код, ресурсы и тексты переименованы в MegaPlayer скриптом `scripts/rebrand.py`. Список `PROTECTED` в нём
  объясняет, что намеренно оставлено: авторские права (GPL), внешние библиотеки, ключи сохранённых данных,
  протоколы и ссылки «Слушать вместе». Не переименовывать это вручную.
- Чтобы взять обновление Metrolist: выписать его версию отдельно, прогнать на ней `scripts/rebrand.py`, затем
  переносить изменения

## Сборка

- `./scripts/deps.sh` ставит JDK 25 и Android SDK; нужны submodules
- Отладка: `./gradlew :androidApp:assembleStandardDebug` (пакет с суффиксом `.debug`, не обновляется релизами)
- На машине с 8 ГБ памяти добавлять `--no-parallel --max-workers=1`, иначе сборка падает по памяти

## Релиз

Push в `main` запускает `.github/workflows/release.yml`: версия `1.0.<номер запуска>`, versionCode
`1000 + номер`, подпись, релиз с `MegaPlayer.apk`. Правки только в `.md` и `docs/` релиз не запускают.
Секреты Actions: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD` (alias `megaplayer`). Ключ не коммитить и не
менять: с другим ключом обновления не установятся поверх старой версии.

## Не проверено

Видеоплеер собран, но на реальном телефоне ещё не запускался.

## Идеи

Идеи для следующих версий записывать в `IDEAS.md`.
