# Сервер оценки ответов Magnum Opus

REST-сервис для оценки свободного ответа пользователя по учебному материалу.
Основной оценщик - **FRIDA-Decisions V1** (`ai-forever/FRIDA-Decisions`, 823M
параметров, MIT): модель не генерирует текст, а за один проходencoder-а оценивает
заранее заданные варианты и возвращает вероятность каждого уровня шкалы.

Если модель недоступна (нет пакета, нет весов, ошибка загрузки), сервер
автоматически переключается на детерминированный **эвристический baseline**
(косинус TF + покрытие токенов). Это нужно и для устойчивости, и для сравнения
качества в вычислительных экспериментах.

## Эндпоинты

| Метод | Путь | Назначение |
|---|---|---|
| GET | `/health` | Состояние сервера и фактически используемый оценщик |
| POST | `/api/v1/evaluate` | Оценка свободного ответа по шкале 0..10 |
| POST | `/api/v1/card-quality` | Проверка достаточности и сложности карточки |
| GET | `/metrics` | Счётчики запросов и перцентили задержек |
| GET | `/docs` | Интерактивная документация OpenAPI |

## Запуск

Рекомендуется отдельное виртуальное окружение.

```powershell
cd server
python -m venv .venv
.venv\Scripts\Activate.ps1
pip install -r requirements.txt
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

Для Windows и CPU удобнее ONNX-бэкенд FRIDA (не требует PyTorch):

```powershell
pip install -r requirements-frida.txt
$env:EVALUATOR = "frida"
$env:FRIDA_BACKEND = "onnx"
uvicorn app.main:app --host 0.0.0.0 --port 8000
```

При первом запуске веса модели скачиваются с Hugging Face Hub. Для PyTorch-
бэкенда (GPU или CPU) используйте `requirements-frida-torch.txt` и
`$env:FRIDA_BACKEND = "torch"`.

> Примечание: frida-decisions 0.4.0 использует `tokenizer.no_truncation()`,
> удалённый в `tokenizers` 1.0, поэтому в `requirements-frida*.txt` зафиксировано
> `tokenizers>=0.20,<1.0`. Если после обновления pip модель не загружается с
> ошибкой `no_truncation`, выполните `pip install "tokenizers<1.0"`.

Режимы `EVALUATOR`:

- `auto` - пробовать FRIDA, при ошибке использовать эвристику (по умолчанию);
- `frida` - только FRIDA (при `ALLOW_FALLBACK=false` не запускаться без модели);
- `heuristic` - сразу эвристика, модель не загружается.

## Пример запроса

```json
POST /api/v1/evaluate
{
  "material_title": "TCP",
  "material_content": "TCP - протокол транспортного уровня...",
  "user_answer": "TCP обеспечивает надёжную доставку данных...",
  "max_score": 10,
  "include_probabilities": true
}
```

Ответ:

```json
{
  "score": 7,
  "raw_score": 7.38,
  "confidence": 0.82,
  "probabilities": {"0": 0.0, "...": 0.0, "10": 0.02},
  "model": "ai-forever/FRIDA-Decisions",
  "evaluator": "frida",
  "latency_ms": 842.1,
  "truncated": false
}
```

`score` - округлённый ожидаемый уровень, `raw_score` - дробное значение
распределения, `confidence` - уверенность модели, `truncated` - был ли текст
обрезан под контекст V1.

## Переменные окружения

Скопируйте `.env.example` в `.env` и отредактируйте при необходимости.

| Переменная | По умолчанию | Описание |
|---|---|---|
| `EVALUATOR` | `auto` | `auto`, `frida` или `heuristic` |
| `FRIDA_MODEL_ID` | `ai-forever/FRIDA-Decisions` | Модель на Hugging Face |
| `FRIDA_BACKEND` | `onnx` | `onnx` (CPU) или `torch` |
| `FRIDA_THREADS` | `4` | Потоки ONNX Runtime |
| `FRIDA_STATE_MAX` | `512` | Максимум токенов state (обученный диапазон V1) |
| `MAX_STATE_CHARS` | `1800` | Ограничение state в символах |
| `ALLOW_FALLBACK` | `true` | Разрешить эвристику при ошибке FRIDA |
| `LOG_LEVEL` | `INFO` | Уровень логов |

## Тесты и эксперименты

```powershell
# Юнит- и API-тесты (работают на эвристике, модель не нужна)
pytest tests

# Оценка качества на размеченном датасете через запущенный сервер
python scripts/quality_eval.py --url http://127.0.0.1:8000 --output-json results/quality.json

# Оценка baseline локально, без сервера
python scripts/quality_eval.py --offline --output-csv results/baseline.csv

# Нагрузочный тест API
python scripts/benchmark.py --url http://127.0.0.1:8000/api/v1/evaluate --requests 200 --concurrency 8 --output results/benchmark.csv
```

`dataset/evaluation_examples.jsonl` - размеченный датасет: 15 карточек с
эталонной оценкой 0..10. Его можно дополнять своими примерами; скрипт
`quality_eval.py` считает MAE, RMSE, корреляции Пирсона/Спирмена и взвешенную
каппу Коэна.

## Ограничения и приватность

- FRIDA-Decisions V1 обучена на текстах до 512 токенов; длинные материалы
  обрезаются (`truncated: true`). Для длинных карточек нужен FRIDA V2 или
  разбиение материала на фрагменты.
- Тексты материалов и ответов передаются на сервер. Для локального стенда
  используйте `127.0.0.1`/локальную сеть; в отчёте это ограничение нужно
  отметить.
- Сервер не хранит данные и не ведёт журнал с текстами запросов - только
  агрегированные метрики.
