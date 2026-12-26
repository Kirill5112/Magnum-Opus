"""Оценка качества модели на размеченном датасете.

Считает MAE, RMSE, корреляции Пирсона и Спирмена, взвешенную каппу Коэна.
Датасет по умолчанию: server/dataset/evaluation_examples.jsonl.

Примеры:
    python scripts/quality_eval.py --url http://127.0.0.1:8000
    python scripts/quality_eval.py --offline --limit 20
"""

from __future__ import annotations

import argparse
import csv
import json
import math
import sys
from pathlib import Path

import httpx

SERVER_ROOT = Path(__file__).resolve().parents[1]
if str(SERVER_ROOT) not in sys.path:
    sys.path.insert(0, str(SERVER_ROOT))

DEFAULT_DATASET = SERVER_ROOT / "dataset" / "evaluation_examples.jsonl"


def load_dataset(path: Path, limit: int | None) -> list[dict]:
    examples: list[dict] = []
    with path.open("r", encoding="utf-8") as handle:
        for line_number, line in enumerate(handle, start=1):
            line = line.strip()
            if not line:
                continue
            try:
                examples.append(json.loads(line))
            except json.JSONDecodeError as exc:
                raise ValueError(f"Строка {line_number} в {path} не является JSON: {exc}") from exc
            if limit is not None and len(examples) >= limit:
                break
    return examples


def evaluate_http(url: str, example: dict, timeout: float) -> tuple[int, float]:
    payload = {
        "material_title": example.get("material_title", ""),
        "material_content": example["material_content"],
        "user_answer": example.get("user_answer", ""),
        "max_score": 10,
        "include_probabilities": False,
    }
    response = httpx.post(f"{url.rstrip('/')}/api/v1/evaluate", json=payload, timeout=timeout)
    response.raise_for_status()
    data = response.json()
    return int(data["score"]), float(data["raw_score"])


def evaluate_offline(example: dict, max_state_chars: int) -> tuple[int, float]:
    from app.evaluators import HeuristicEvaluator

    evaluator = HeuristicEvaluator(max_state_chars=max_state_chars)
    outcome = evaluator.evaluate(
        material_title=example.get("material_title", ""),
        material_content=example["material_content"],
        user_answer=example.get("user_answer", ""),
        max_score=10,
        include_probabilities=False,
    )
    return outcome.score, outcome.raw_score


def pearson(xs: list[float], ys: list[float]) -> float:
    if len(xs) < 2:
        return 0.0
    mean_x = sum(xs) / len(xs)
    mean_y = sum(ys) / len(ys)
    covariance = sum((x - mean_x) * (y - mean_y) for x, y in zip(xs, ys))
    variance_x = sum((x - mean_x) ** 2 for x in xs)
    variance_y = sum((y - mean_y) ** 2 for y in ys)
    if variance_x == 0 or variance_y == 0:
        return 0.0
    return covariance / math.sqrt(variance_x * variance_y)


def ranks(values: list[float]) -> list[float]:
    """Ранги со средним значением для одинаковых элементов."""

    order = sorted(range(len(values)), key=lambda i: values[i])
    result = [0.0] * len(values)
    i = 0
    while i < len(order):
        j = i
        while j + 1 < len(order) and values[order[j + 1]] == values[order[i]]:
            j += 1
        average_rank = (i + j) / 2.0 + 1.0
        for k in range(i, j + 1):
            result[order[k]] = average_rank
        i = j + 1
    return result


def spearman(xs: list[float], ys: list[float]) -> float:
    return pearson(ranks(xs), ranks(ys))


def weighted_kappa(references: list[int], predictions: list[int], levels: int = 11) -> float:
    """Взвешенная каппа Коэна для упорядоченной шкалы."""

    if not references:
        return 0.0
    matrix = [[0 for _ in range(levels)] for _ in range(levels)]
    for ref, pred in zip(references, predictions):
        matrix[ref][pred] += 1
    total = len(references)
    observed = 0.0
    expected = 0.0
    row_totals = [sum(matrix[i]) for i in range(levels)]
    col_totals = [sum(matrix[i][j] for i in range(levels)) for j in range(levels)]
    for i in range(levels):
        for j in range(levels):
            weight = ((i - j) ** 2) / ((levels - 1) ** 2)
            observed += weight * matrix[i][j] / total
            expected += weight * row_totals[i] * col_totals[j] / (total * total)
    if expected == 0:
        return 1.0
    return 1.0 - observed / expected


def print_report(rows: list[dict], metrics: dict[str, float]) -> None:
    print("\nПримеры:")
    print(f"{'ID':>4} {'Эталон':>8} {'Прогноз':>8} {'raw':>8} {'|Δ|':>6}  Комментарий")
    for row in rows:
        print(
            f"{row['id']:>4} {row['reference_score']:>8} {row['score']:>8} "
            f"{row['raw_score']:>8.2f} {row['abs_error']:>6.1f}  {row.get('comment', '')}"
        )
    print("\nМетрики:")
    for key, value in metrics.items():
        print(f"  {key}: {value:.4f}")


def main() -> int:
    parser = argparse.ArgumentParser(description="Оценка качества на размеченном датасете")
    parser.add_argument("--dataset", default=str(DEFAULT_DATASET))
    parser.add_argument("--url", default="http://127.0.0.1:8000")
    parser.add_argument("--offline", action="store_true", help="Считать локально, без HTTP")
    parser.add_argument("--max-state-chars", type=int, default=1800)
    parser.add_argument("--timeout", type=float, default=120.0)
    parser.add_argument("--limit", type=int, default=None)
    parser.add_argument("--output-json", default=None)
    parser.add_argument("--output-csv", default=None)
    args = parser.parse_args()

    examples = load_dataset(Path(args.dataset), args.limit)
    if not examples:
        print("Датасет пуст")
        return 1

    rows: list[dict] = []
    for example in examples:
        if args.offline:
            score, raw_score = evaluate_offline(example, args.max_state_chars)
        else:
            score, raw_score = evaluate_http(args.url, example, args.timeout)
        reference = int(example["reference_score"])
        rows.append(
            {
                "id": example.get("id", len(rows) + 1),
                "reference_score": reference,
                "score": score,
                "raw_score": raw_score,
                "abs_error": abs(score - reference),
                "comment": example.get("comment", ""),
            },
        )

    references = [row["reference_score"] for row in rows]
    predictions = [row["score"] for row in rows]
    raw_predictions = [row["raw_score"] for row in rows]
    metrics = {
        "mae": sum(row["abs_error"] for row in rows) / len(rows),
        "rmse": math.sqrt(sum((p - r) ** 2 for p, r in zip(predictions, references)) / len(rows)),
        "pearson": pearson(references, predictions),
        "spearman": spearman(references, predictions),
        "spearman_raw": spearman(references, raw_predictions),
        "weighted_kappa": weighted_kappa(references, predictions),
        "exact_matches": sum(1 for p, r in zip(predictions, references) if p == r),
    }
    print_report(rows, metrics)

    if args.output_json:
        output_path = Path(args.output_json)
        output_path.parent.mkdir(parents=True, exist_ok=True)
        output_path.write_text(
            json.dumps({"metrics": metrics, "rows": rows}, ensure_ascii=False, indent=2),
            encoding="utf-8",
        )
        print(f"JSON сохранён: {output_path}")
    if args.output_csv:
        output_path = Path(args.output_csv)
        output_path.parent.mkdir(parents=True, exist_ok=True)
        with output_path.open("w", newline="", encoding="utf-8") as handle:
            writer = csv.DictWriter(
                handle,
                fieldnames=["id", "reference_score", "score", "raw_score", "abs_error", "comment"],
            )
            writer.writeheader()
            writer.writerows(rows)
        print(f"CSV сохранён: {output_path}")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
