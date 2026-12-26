"""Нагрузочное тестирование API оценки ответов.

Пример:
    python scripts/benchmark.py --url http://127.0.0.1:8000/api/v1/evaluate \
        --requests 200 --concurrency 8 --output results/benchmark.csv
"""

from __future__ import annotations

import argparse
import asyncio
import csv
import statistics
import time
from pathlib import Path

import httpx

DEFAULT_MATERIAL_TITLE = "TCP"
DEFAULT_MATERIAL_CONTENT = (
    "TCP — протокол транспортного уровня модели OSI. Он устанавливает логическое "
    "соединение между узлами, контролирует порядок пакетов, подтверждает доставку, "
    "повторно передаёт потерянные сегменты и управляет потоком, чтобы быстрый "
    "отправитель не перегружал медленного получателя."
)
DEFAULT_USER_ANSWER = (
    "TCP отвечает за надёжную доставку: устанавливает соединение, подтверждает "
    "получение, повторяет потерянные пакеты и следит за порядком."
)


def percentile(sorted_values: list[float], percentile: float) -> float:
    if not sorted_values:
        return 0.0
    if len(sorted_values) == 1:
        return sorted_values[0]
    rank = (percentile / 100.0) * (len(sorted_values) - 1)
    lower = int(rank)
    upper = min(lower + 1, len(sorted_values) - 1)
    fraction = rank - lower
    return sorted_values[lower] * (1.0 - fraction) + sorted_values[upper] * fraction


async def send_request(
    client: httpx.AsyncClient,
    semaphore: asyncio.Semaphore,
    url: str,
    payload: dict,
    index: int,
) -> tuple[int, float, int, str]:
    async with semaphore:
        started = time.perf_counter()
        try:
            response = await client.post(url, json=payload)
            latency_ms = (time.perf_counter() - started) * 1000
            return index, latency_ms, response.status_code, ""
        except Exception as exc:  # noqa: BLE001
            latency_ms = (time.perf_counter() - started) * 1000
            return index, latency_ms, 0, str(exc)


async def run_benchmark(args: argparse.Namespace) -> int:
    payload = {
        "material_title": args.title,
        "material_content": args.content,
        "user_answer": args.answer,
        "max_score": args.max_score,
        "include_probabilities": not args.no_probabilities,
    }
    semaphore = asyncio.Semaphore(args.concurrency)
    timeout = httpx.Timeout(args.timeout, connect=args.timeout)

    async with httpx.AsyncClient(timeout=timeout) as client:
        # Прогрев: первые запросы могут быть медленнее из-за кэшей и потоков.
        warmup = min(args.warmup, args.requests)
        if warmup > 0:
            await asyncio.gather(
                *(
                    send_request(client, semaphore, args.url, payload, -1 - i)
                    for i in range(warmup)
                )
            )

        started_at = time.perf_counter()
        results = await asyncio.gather(
            *(
                send_request(client, semaphore, args.url, payload, i)
                for i in range(args.requests)
            )
        )
        elapsed = time.perf_counter() - started_at

    successful = [r for r in results if r[2] == 200]
    latencies = sorted(r[1] for r in successful)
    failed = [r for r in results if r[2] != 200]

    print(f"URL: {args.url}")
    print(f"Запросов: {args.requests}, параллельно: {args.concurrency}, успешно: {len(successful)}")
    print(f"Время всего: {elapsed:.2f} с, RPS: {len(successful) / elapsed:.2f}")
    if latencies:
        print(f"Задержка, мс: avg={statistics.mean(latencies):.1f} "
              f"p50={percentile(latencies, 50):.1f} "
              f"p95={percentile(latencies, 95):.1f} "
              f"p99={percentile(latencies, 99):.1f} "
              f"max={latencies[-1]:.1f}")
    if failed:
        print(f"Ошибок: {len(failed)}")
        for index, _, status, error in failed[:5]:
            print(f"  #{index}: status={status} {error}")

    if args.output:
        output_path = Path(args.output)
        output_path.parent.mkdir(parents=True, exist_ok=True)
        with output_path.open("w", newline="", encoding="utf-8") as handle:
            writer = csv.writer(handle)
            writer.writerow(["index", "latency_ms", "status", "error"])
            writer.writerows(results)
        print(f"Результаты сохранены: {output_path}")

    return 0 if not failed else 1


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Нагрузочный тест /api/v1/evaluate")
    parser.add_argument("--url", default="http://127.0.0.1:8000/api/v1/evaluate")
    parser.add_argument("--requests", type=int, default=100)
    parser.add_argument("--concurrency", type=int, default=8)
    parser.add_argument("--warmup", type=int, default=5)
    parser.add_argument("--timeout", type=float, default=60.0)
    parser.add_argument("--max-score", type=int, default=10)
    parser.add_argument("--title", default=DEFAULT_MATERIAL_TITLE)
    parser.add_argument("--content", default=DEFAULT_MATERIAL_CONTENT)
    parser.add_argument("--answer", default=DEFAULT_USER_ANSWER)
    parser.add_argument("--no-probabilities", action="store_true")
    parser.add_argument("--output", default=None, help="CSV с результатами запросов")
    return parser.parse_args()


if __name__ == "__main__":
    raise SystemExit(asyncio.run(run_benchmark(parse_args())))
