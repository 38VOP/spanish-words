# Збірка APK

1. Підняти `APP_VERSION` в `index.html` (і версію в `<title>`), додати запис у `CHANGELOG.md`.
2. Workflow [`android.yml`](../.github/workflows/android.yml) збирає APK на кожен PR і злиття в `main`. Версію Android бере з `APP_VERSION`.
3. Результат лежить у Actions → запуск `android` → Artifacts: `Spanish-Words-vX.Y-unsigned.apk`.
4. APK підписується ключем поза GitHub: репо публічне, ключ у нього не потрапляє. Готовий файл називається `Spanish-Words-vX.Y.apk`.

## Підпис
Android ставить оновлення поверх старої апки лише тоді, коли підпис той самий. Ключ не губити й не замінювати: інакше апку доведеться видаляти разом із прогресом. Ключ і резервна копія ключа в репо не комітяться.
