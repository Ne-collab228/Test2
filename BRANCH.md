# О ветке

| Поле | Значение |
|---|---|
| Ветка | `ai` |
| Репозиторий | `ne-collab228/test2` |
| Проект | Gemma 4 на CPU и **GPT, обученный с нуля на русском** (папки [`gemma-server/`](gemma-server/), [`gpt-train-ru/`](gpt-train-ru/)) |
| За что отвечает | Добавляет к чат-серверу из `server` проект `gpt-train-ru`: char-level GPT (~10.8M параметров), обучение на CPU, готовая модель и результаты |
| Статус | Завершена (результаты обучения закоммичены) |

## Связанные ветки

Цепочка веток: `server` → `ai` → `ai-bottg` → `ai_stats_server`.

* `server` — предок: из него взят `gemma-server/` без изменений.
* `ai-bottg` — отдельное продолжение: берёт `gpt-train-ru/` (без `results/`) и добавляет Telegram-бота.
* `ai_stats_server` — вершина цепочки, в неё влиты `ai` и `ai-bottg`.

Что добавляет `ai` к `server`: папку `gpt-train-ru/` (код обучения и генерации) и готовые результаты в `gpt-train-ru/results/`.

## Что делает каждый файл

### Корень репозитория
| Файл | Назначение |
|---|---|
| `BRANCH.md` | Этот файл: описание ветки и карта файлов проекта. |
| `.gitignore` | Как в `server`, плюс исключает из git артефакты обучения GPT в `gpt-train-ru/`: `data/`, `*.pt`, `*.png`, `*.csv`, `samples.txt`, `meta.json`, `train_status.json` (готовые результаты в `results/` при этом лежат в git). |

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
