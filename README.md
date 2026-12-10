# PhotoFrame

Нативное Android-приложение PhotoFrame с показом фотографий, фоновыми эффектами Ambient/Blur, интернет-радио и воспроизведением музыки.

## Исходная версия

В репозитории сохранён исходный архив `PhotoFrame43RB.zip` (версия 43, fixed2). Архив является контрольной исходной копией и не должен изменяться или удаляться при дальнейшей разработке.

Распакованный исходный проект хранится в каталоге `pf43/`. Workflow GitHub Actions извлекает архив в этот каталог и фиксирует исходники отдельным коммитом.

## Сборка

- Язык: Java
- Gradle: проект рассчитан на сборку Gradle 8.7
- JDK: 17
- compileSdk: 34
- targetSdk: 34
- minSdk: 14 (Android 4.0)

В Windows из корня распакованного проекта `pf43`:

```bat
C:\Gradle\gradle-8.7\bin\gradle.bat assembleDebug
```

APK после успешной сборки: `pf43\app\build\outputs\apk\debug\app-debug.apk`.

## Совместимость

Основной приоритет — корректная работа на Android 4.x (API 14–19), без использования API, появившихся в более новых версиях, без проверки доступности и альтернативной реализации.

## Ближайшие задачи разработки

Актуальный список и порядок работ находятся в [agent.md](agent.md).


Radio playlist export uses the Android system save picker where available, with a legacy-storage fallback on older Android versions.
