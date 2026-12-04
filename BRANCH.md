# О ветке

| Поле | Значение |
|---|---|
| Ветка | `ai-bottg` |
| Репозиторий | `ne-collab228/test2` |
| Проект | Gemma 4 на CPU, обучение GPT и **Telegram-бот на Gemma 4** (папки [`gemma-server/`](gemma-server/), [`gpt-train-ru/`](gpt-train-ru/), [`gemma-telegram-bot/`](gemma-telegram-bot/), [`ops/`](ops/)) |
| За что отвечает | Добавляет Telegram-бота с локальной Gemma 4 (прямой эфир, «Стоп», фото, код с копированием, раздумья) и сторожа `ops/watchdog.sh` |
| Статус | Завершена |

## Связанные ветки

Цепочка веток: `server` → `ai` → `ai-bottg` → `ai_stats_server`.

* `server` — предок: `gemma-server/`.
* `ai` — родственная ветка: тот же `gpt-train-ru/`, но с готовыми `results/`; здесь их нет.
* `ai_stats_server` — вершина цепочки, в неё влиты `ai-bottg` и `ai`.

Что добавляет `ai-bottg`: `gemma-telegram-bot/` (бот) и `ops/watchdog.sh`; `.gitignore` дополнен секретами бота.

## Что делает каждый файл

### Корень репозитория
| Файл | Назначение |
|---|---|
| `BRANCH.md` | Этот файл: описание ветки и карта файлов проекта. |
| `.gitignore` | Как в `ai` (модели, `venv/`, логи, артефакты обучения GPT), плюс исключает секреты и состояние бота: `bot_token.txt`, `chat_settings.json`, `gemma_state.txt`. |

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
| `README.md` | Описание проекта: GPT на русском, обучаемый с нуля на CPU; запуск, параметры обучения (переменные окружения), стадии loss. |
| `build_corpus.py` | Собирает русский корпус из случайных статей ru.wikipedia (чистый текст) в `data/russian.txt`. |
| `train.py` | Обучает маленький char-level GPT (в стиле nanoGPT) на CPU; пишет `loss_log.csv`, `samples.txt`, чекпоинт `ckpt.pt` и `meta.json`; есть режим `--bench` для замера скорости. |
| `plot.py` | Строит график обучения `loss.png` из `loss_log.csv`. |
| `generate.py` | Генерирует текст из чекпоинта `ckpt.pt` с `temperature` и `top-k`. |

### `gemma-telegram-bot/` — Telegram-бот на Gemma 4
| Файл | Назначение |
|---|---|
| `README.md` | Описание бота: возможности (прямой эфир, кнопка «Стоп», фото, код с копированием, раздумья), команды, установка. |
| `telegram_bot.py` | Сам бот (long-polling): локальная Gemma 4 E4B через `llama-cpp-python`, зрение через mmproj, генерация в отдельном потоке, живое обновление сообщения, настройки пользователей в `chat_settings.json`. Токен берётся из `bot_token.txt` или `TG_TOKEN`. |
| `download_models.sh` | Скачивает в `models/` текстовую модель Gemma 4 E4B и визуальный проектор `mmproj-F16.gguf` (нужен для фото). |
| `requirements.txt` | Зависимость Python: `llama-cpp-python`. |
| `bot_token.txt.example` | Образец файла с токеном от BotFather (вместо него положить настоящий `bot_token.txt`, он в git не попадает). |

### `ops/`
| Файл | Назначение |
|---|---|
| `watchdog.sh` | Сторож: раз в `INTERVAL` секунд проверяет, что боты (`telegram_bot.py`, `control_bot.py`) живы, и перезапускает упавших через python из `venv`; режим `--once` — одна проверка. Пропускает бота, которого нет в ветке. |
