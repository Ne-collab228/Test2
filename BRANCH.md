# О ветке

| Поле | Значение |
|---|---|
| Ветка | `raspisanie-app` |
| Репозиторий | `ne-collab228/test2` |
| Проект | **Перемена (Raspisanie)** — Android-приложение «Расписание уроков» с виджетом (Java, без зависимостей) |
| За что отвечает | Исходники, восстановленные из APK, и сборка без Gradle (`raspisanie/build.sh`) |
| Статус | Восстановлено из APK декомпилятором jadx; APK собирается (`D8_JAR=r8.jar raspisanie/build.sh`), на устройстве ещё не проверен |

## Что делает каждый файл

### Корень
| Файл | Назначение |
|---|---|
| `BRANCH.md` | Этот файл: описание ветки и карта файлов. |

### `raspisanie/`
| Файл | Назначение |
|---|---|
| `README.md` | Описание приложения, статус восстановления, структура классов. |
| `build.sh` | Сборка APK без Gradle: aapt2, javac, d8, zipalign, apksigner. Нужен Android SDK 34. |
| `settings.gradle`, `build.gradle`, `app/build.gradle` | Gradle-проект (AGP 8.5.2) для сборки в Android Studio или на компьютере. |
| `.gitignore` | Исключает `build/`, `.gradle/`, `local.properties`, ключи и APK. |

### `raspisanie/app/src/main/`
| Файл | Назначение |
|---|---|
| `AndroidManifest.xml` | Пакет `com.schedulewidget`, активности, виджет, разрешения (будильники, уведомления, «Не беспокоить»). |
| `java/com/schedulewidget/MainActivity.java` | Главный экран: дни, уроки, каникулы, предпросмотр виджета, уведомления. |
| `java/com/schedulewidget/TimesActivity.java` | Редактор времени звонков. |
| `java/com/schedulewidget/Schedule.java` | Модель и хранение расписания (SharedPreferences, JSON). |
| `java/com/schedulewidget/ScheduleWidget.java` | Виджет, обновление по будильнику `com.schedulewidget.TICK`. |
| `java/com/schedulewidget/Notifier.java` | Напоминания, баннер обеда, режим «Не беспокоить». |
| `java/com/schedulewidget/WStyle.java` | Темы и стиль виджета. |
| `java/com/schedulewidget/Ui.java` | Хелперы интерфейса, тёмная/светлая тема. |
| `res/layout/widget.xml` | Разметка виджета. |
| `res/xml/widget_info.xml` | Параметры виджета (размеры, обновление). |
| `res/drawable/bg_*.xml` | Градиентные фоны тем виджета (night, sunset, fire, violet, ocean, forest, head). |
| `res/drawable/bar.xml` | Полоса прогресса виджета. |
| `res/drawable/ic_launcher.xml`, `ic_notify.xml` | Иконка приложения и иконка уведомления. |
