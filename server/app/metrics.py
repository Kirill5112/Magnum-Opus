"""Простые потокобезопасные метрики для экспериментов по производительности."""

from __future__ import annotations

import threading
from collections import deque
from statistics import mean


class Metrics:
    """Счётчики запросов и скользящая выборка задержек."""

    def __init__(self, window: int = 2000) -> None:
        self._lock = threading.Lock()
        self._latencies: deque[float] = deque(maxlen=window)
        self.total_requests = 0
        self.evaluate_requests = 0
        self.card_quality_requests = 0
        self.errors = 0
        self._sum_latency_ms = 0.0
        self._max_latency_ms = 0.0

    def record(self, endpoint: str, latency_ms: float, *, error: bool = False) -> None:
        with self._lock:
            self.total_requests += 1
            if endpoint == "evaluate":
                self.evaluate_requests += 1
            elif endpoint == "card_quality":
                self.card_quality_requests += 1
            if error:
                self.errors += 1
            self._latencies.append(latency_ms)
            self._sum_latency_ms += latency_ms
            self._max_latency_ms = max(self._max_latency_ms, latency_ms)

    def snapshot(self) -> dict[str, float | int]:
        with self._lock:
            latencies = sorted(self._latencies)
            total = self.total_requests
            return {
                "total_requests": total,
                "evaluate_requests": self.evaluate_requests,
                "card_quality_requests": self.card_quality_requests,
                "errors": self.errors,
                "avg_latency_ms": round(self._sum_latency_ms / total, 3) if total else 0.0,
                "p50_latency_ms": round(_percentile(latencies, 50), 3),
                "p95_latency_ms": round(_percentile(latencies, 95), 3),
                "p99_latency_ms": round(_percentile(latencies, 99), 3),
                "max_latency_ms": round(self._max_latency_ms, 3),
            }


def _percentile(sorted_values: list[float], percentile: float) -> float:
    """Перцентиль по ближайшему рангу (без интерполяции)."""

    if not sorted_values:
        return 0.0
    if len(sorted_values) == 1:
        return sorted_values[0]
    rank = (percentile / 100.0) * (len(sorted_values) - 1)
    lower = int(rank)
    upper = min(lower + 1, len(sorted_values) - 1)
    fraction = rank - lower
    return sorted_values[lower] * (1.0 - fraction) + sorted_values[upper] * fraction


def mean_or_zero(values: list[float]) -> float:
    return round(mean(values), 3) if values else 0.0
