# Релиз Di2048

## Как сделать релиз

### 1. Обновить версию

В `android/build.gradle` (раздел `defaultConfig`):

```groovy
versionCode 42          // ← увеличить на 1
versionName "1.7.1"     // ← semantic versioning
```

- **versionCode** — целое число, монотонно растёт. RuStore и Google Play не дают загрузить APK с тем же versionCode, что уже опубликован.
- **versionName** — показывается пользователям:
  - **Minor** (новые фичи): `1.7.0` → `1.8.0`
  - **Patch** (исправления): `1.7.0` → `1.7.1`

### 2. Закоммитить изменение версии

```bash
git add android/build.gradle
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

---

## 6. Сборка подписанного APK для RuStore

### 6.1. Проверить keystore

```bash
# Проверить, что keystore существует и валиден:
keytool -list -keystore ~/keystores/di2048.keystore -storepass ВАШ_ПАРОЛЬ

# Проверить, что android/keystore.properties существует и заполнен:
cat android/keystore.properties
# Должно быть:
# storeFile=../keystores/di2048.keystore
# storePassword=...
# keyAlias=di2048
# keyPassword=...
```

Если keystore.properties нет — см. `android/keystore.properties.example` для инструкций.

### 6.2. Собрать release APK

```bash
./gradlew clean :android:assembleRelease
```

**Результат:** `android/build/outputs/apk/release/android-release.apk`

### 6.3. Проверить подпись

```bash
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --verbose \
    android/build/outputs/apk/release/android-release.apk
```

Должно быть:
```
Verifies
Verified using v1 scheme (JAR signing): true
Verified using v2 scheme (APK Signature Scheme v2): true
```

### 6.4. Установить на устройство для финального теста

```bash
adb install -r android/build/outputs/apk/release/android-release.apk
```

Проверить:
- Запускается без крэша
- Баннер Yandex показывает рекламу
- Rewarded видео запускается
- Звук вкл/выкл
- Settings меню работает
- Share работает (с скриншотом)

### 6.5. Загрузить в RuStore

1. Открыть https://console.rustore.ru/
2. Выбрать приложение «2048 Цифры»
3. Нажать «Обновить»
4. Загрузить `android-release.apk`
5. Заполнить/обновить:
   - Описание (есть в `Materials/ASO_materials.md`)
   - Скриншоты (5+ PNG 1080×1920 в `Materials/screens/`)
   - Иконка 512×512 (`Materials/icon512_new.png`)
   - Промо 1080×607 (`Materials/Promo_1080x607_new.png`)
   - Политика конфиденциальности (URL на GitHub Pages)
6. Отправить на модерацию (обычно 1-3 дня)

---

## 7. Сборка подписанного AAB для Google Play

### 7.1. Собрать release AAB

```bash
./gradlew clean :android:bundleRelease
```

**Результат:** `android/build/outputs/bundle/release/android-release.aab`

### 7.2. Проверить AAB

```bash
# Проверить содержимое:
unzip -l android/build/outputs/bundle/release/android-release.aab | head -20

# Должны быть:
# - base/manifest/AndroidManifest.xml
# - base/dex/  (classes.dex, classes2.dex)
# - base/lib/  (arm64-v8a, armeabi-v7a, x86, x86_64)
# - base/res/  (resources)
# - base/assets/  (data/skins/, i18n/, data/sound/)
```

### 7.3. Загрузить в Google Play

1. Открыть https://play.google.com/console/
2. Выбрать приложение
3. Production → Create new release
4. Загрузить `android-release.aab`
5. Заполнить:
   - Release notes (краткое описание изменений)
   - Скриншоты (если изменились)
   - Data Safety Form (если изменился сбор данных)
6. Review release → Start rollout

### 7.4. Важно: 16KB page size

Google Play требует поддержку 16KB page sizes (с 1 ноября 2025).
libGDX 1.13.0+ скомпилирована с 16KB alignment. Проверить:

```bash
# Распаковать AAB, найти .so файлы, проверить alignment:
unzip -p android-release.aab base/lib/arm64-v8a/libgdx.so > /tmp/libgdx.so
readelf -lW /tmp/libgdx.so | grep LOAD
# Должно быть: Align = 0x4000 (16KB)
```

---

## 8. После публикации

### 8.1. Запросить отзывы

Через smart review prompt (уже встроен) — лояльные игроки получат диалог автоматически.

Дополнительно: попросить 5-10 знакомых установить и оставить отзыв.

### 8.2. Мониторинг

- **RuStore Console** — просмотры / установки / CR (через 7 дней)
- **Google Play Console** — Crashes / ANRs / Vitals (ежедневно первую неделю)
- **Yandex Advertising Network** — показы / eCPM / доход
- **MyTracker** — события `ReviewPromptShown`, `ReviewPromptAccepted`, `ShareClicked` и др.

---

## Список релизов

| Версия | Дата       | Описание                                                        |
|--------|------------|-----------------------------------------------------------------|
| 1.7.1  | 2026-07-06 | Smart review prompt, ADB debug receiver, new-record trigger, custom review dialog |
| 1.7.0  | 2026-06-20 | P0-P1: модернизация, удаление биллинга/AdMob, Yandex Ads 8.1, undo/del2s, UI redesign |
