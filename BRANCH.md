# О ветке

| Поле | Значение |
|---|---|
| Ветка | `ai_stats_server` |
| Репозиторий | `ne-collab228/test2` |
| Проект | Сводная ветка: Gemma 4 чат, GPT с нуля, Telegram-бот на Gemma и **Telegram-пульт сервера** (все папки проекта) |
| За что отвечает | Вершина цепочки: объединяет `ai` и `ai-bottg` и добавляет бота-пульт `server-control-bot/` (статистика сервера, терминал, мини-браузер) и общий README |
| Статус | Актуальная, содержит всё |

## Связанные ветки

Цепочка веток: `server` → `ai` → `ai-bottg` → `ai_stats_server`.

* `server` — самая ранняя: только `gemma-server/`.
* `ai` — добавляет `gpt-train-ru/` с готовыми результатами (влита сюда коммитом «Merge ai»).
* `ai-bottg` — добавляет `gemma-telegram-bot/` и `ops/` (влита сюда коммитом «Merge ai-bottg»).
* `ai_stats_server` — добавляет `server-control-bot/` и корневой `README.md`.

## Что делает каждый файл

### Корень репозитория
| Файл | Назначение |
|---|---|
| `BRANCH.md` | Этот файл: описание ветки и карта файлов проекта. |
| `README.md` | Обзор репозитория: таблица проектов и веток, цепочка веток, быстрый старт, где брать модели и токены. |
| `.gitignore` | Модели `*.gguf`, `venv/`, логи, артефакты обучения GPT, секреты и состояние обоих ботов (`bot_token.txt`, `control_bot_token.txt`, `control_secret.txt`, `control_owner.txt`, `chat_settings.json`, `gemma_state.txt`), скриншоты пульта. |

### `gemma-server/` — локальный чат с Gemma 4 E4B
| Файл | Назначение |
|---|---|
| `README.md` | Описание: запуск модели Gemma 4 E4B (GGUF) на CPU через `llama-cpp-python`, режим раздумий, требования, установка, скорость (около 4–5 ток/с). |
| `server.py` | FastAPI-сервер: загружает GGUF-модель (`N_CTX`, `N_THREADS` из окружения), отдаёт веб-интерфейс и потоковый API `/api/chat` с разделением раздумий и ответа. |
| `index.html` | Тёмный веб-чат: потоковый вывод токенов, сворачиваемый блок раздумий, счётчик ток/с. |
| `chat_cli.py` | Консольный клиент к серверу (`localhost:8080`): хранит историю в `history.json`, печатает раздумья и ответ раздельно; флаги `--nothink`, `--reset`. |
| `download_model.sh` | Скачивает квант модели (по умолчанию `Q4_K_M`, ~4.7 ГБ) с Hugging Face в `models/`. |
| `requirements.txt` | Зависимость Python: `llama-cpp-python[server]`. |

### `gpt-train-ru/` — GPT с нуля на русском (char-level, CPU)
| Файл | Назначение |
|---|---|
| `README.md` | Описание проекта: GPT на русском, обучаемый с нуля на CPU; запуск, параметры обучения (переменные окружения), стадии loss и готовых результатах. |
| `build_corpus.py` | Собирает русский корпус из случайных статей ru.wikipedia (чистый текст) в `data/russian.txt`. |
| `train.py` | Обучает маленький char-level GPT (в стиле nanoGPT) на CPU; пишет `loss_log.csv`, `samples.txt`, чекпоинт `ckpt.pt` и `meta.json`; есть режим `--bench` для замера скорости. |
| `plot.py` | Строит график обучения `loss.png` из `loss_log.csv`. |
| `generate.py` | Генерирует текст из чекпоинта `ckpt.pt` с `temperature` и `top-k`; папку с моделью можно задать через `RUN_DIR`. |
| `results/ckpt.pt` | Готовый обученный чекпоинт модели (10.8M параметров). |
| `results/meta.json` | Параметры модели (6 слоёв, embd 384, контекст 128) и словарь из 87 символов. |
| `results/loss_log.csv`, `results/loss.png` | Лог обучения (шаг, train, val, время) и график loss. |
| `results/samples.txt` | Примеры сгенерированного текста по ходу обучения. |
| `results/train_status.json` | Итог прогона: 1260 шагов, лучший val loss 1.728. |

### `gemma-telegram-bot/` — Telegram-бот на Gemma 4
| Файл | Назначение |
|---|---|
| `README.md` | Описание бота: возможности (прямой эфир, кнопка «Стоп», фото, код с копированием, раздумья), команды, установка. |
| `telegram_bot.py` | Сам бот (long-polling): локальная Gemma 4 E4B через `llama-cpp-python`, зрение через mmproj, генерация в отдельном потоке, живое обновление сообщения, настройки пользователей в `chat_settings.json`. Токен берётся из `bot_token.txt` или `TG_TOKEN`. |
| `download_models.sh` | Скачивает в `models/` текстовую модель Gemma 4 E4B и визуальный проектор `mmproj-F16.gguf` (нужен для фото). |
| `requirements.txt` | Зависимость Python: `llama-cpp-python`. |
| `bot_token.txt.example` | Образец файла с токеном от BotFather (вместо него положить настоящий `bot_token.txt`, он в git не попадает). |

### `server-control-bot/` — Telegram-пульт сервера
| Файл | Назначение |
|---|---|
| `README.md` | Описание: команды мониторинга (`/stats`, `/ps`, `/sh` и др.) и мини-браузер с двухуровневой сеткой-прицелом (8×8, затем 5×5). |
| `control_bot.py` | Сам бот: мониторинг CPU/памяти/диска/сети, запуск команд и просмотр логов, скриншоты и мини-браузер на Playwright/Chromium; доступ только авторизованному владельцу (`/auth <секрет>`). Токен — в `control_bot_token.txt` или `CTL_TOKEN`. |
| `requirements.txt` | Зависимости Python: `playwright`, `Pillow`. |
| `control_bot_token.txt.example` | Образец файла с токеном бота от BotFather. |

### `ops/`
| Файл | Назначение |
|---|---|
| `watchdog.sh` | Сторож: раз в `INTERVAL` секунд проверяет, что боты (`telegram_bot.py`, `control_bot.py`) живы, и перезапускает упавших через python из `venv`; режим `--once` — одна проверка. Пропускает бота, которого нет в ветке. |
