# Релиз Di2048

## Как сделать релиз

### 1. Обновить версию

Отредактируй `build.gradle` (корень проекта), строка `version` в блоке `allprojects`:

```groovy
allprojects {
    version = '1.x.y'   // ← обнови здесь
    ...
}
```

- **Minor** (новые фичи): `1.7.0` → `1.8.0`
- **Patch** (исправления): `1.7.0` → `1.7.1`

### 2. Закоммитить изменение версии

```bash
git add build.gradle
git commit -m "chore: bump version to 1.x.y"
```

### 3. Вмержить feature-ветку в master

```bash
git checkout master
git merge feature/имя-ветки --no-ff -m "Merge branch 'feature/имя-ветки' — v1.x.y"
```

Флаг `--no-ff` сохраняет историю мёржа.

### 4. Создать тег

```bash
git tag -a v1.x.y -m "v1.x.y — краткое описание"
```

### 5. Запушить в origin

```bash
git push origin master --tags
```

### 6. Собрать APK

```bash
./gradlew :android:assembleRelease
```

APK будет в `android/build/outputs/apk/release/`.

### 7. Загрузить в стор

Загрузи APK в RuStore / Google Play через консоль разработчика.

## Список релизов

| Версия | Дата       | Описание                                                        |
|--------|------------|-----------------------------------------------------------------|
| 1.7.1  | 2026-07-06 | Smart review prompt, ADB debug receiver, new-record trigger, custom review dialog |
