"""Настройки сервера, читаемые из переменных окружения."""

from __future__ import annotations

import logging
import os
from dataclasses import dataclass

try:
    from dotenv import load_dotenv

    load_dotenv()
except ImportError:  # python-dotenv не обязателен
    pass


@dataclass(frozen=True)
class Settings:
    """Параметры запуска сервера."""

    evaluator: str = "auto"
    model_id: str = "ai-forever/FRIDA-Decisions"
    frida_backend: str = "onnx"
    frida_threads: int = 4
    frida_state_max: int = 512
    max_state_chars: int = 1800
    allow_fallback: bool = True
    log_level: str = "INFO"


def _env_bool(name: str, default: bool) -> bool:
    raw = os.getenv(name)
    if raw is None:
        return default
    return raw.strip().lower() in {"1", "true", "yes", "on"}


def _env_int(name: str, default: int) -> int:
    raw = os.getenv(name)
    if raw is None or not raw.strip():
        return default
    try:
        return int(raw)
    except ValueError as exc:
        raise ValueError(f"Переменная {name} должна быть целым числом, получено: {raw!r}") from exc


def load_settings() -> Settings:
    """Собирает [Settings] из переменных окружения."""

    evaluator = os.getenv("EVALUATOR", "auto").strip().lower()
    if evaluator not in {"auto", "frida", "heuristic"}:
        raise ValueError(
            "EVALUATOR должен быть одним из: auto, frida, heuristic; "
            f"получено: {evaluator!r}",
        )
    backend = os.getenv("FRIDA_BACKEND", "onnx").strip().lower()
    if backend not in {"onnx", "torch"}:
        raise ValueError(
            "FRIDA_BACKEND должен быть onnx или torch; "
            f"получено: {backend!r}",
        )
    settings = Settings(
        evaluator=evaluator,
        model_id=os.getenv("FRIDA_MODEL_ID", "ai-forever/FRIDA-Decisions").strip(),
        frida_backend=backend,
        frida_threads=_env_int("FRIDA_THREADS", 4),
        frida_state_max=_env_int("FRIDA_STATE_MAX", 512),
        max_state_chars=_env_int("MAX_STATE_CHARS", 1800),
        allow_fallback=_env_bool("ALLOW_FALLBACK", True),
        log_level=os.getenv("LOG_LEVEL", "INFO").strip().upper(),
    )
    return settings


def configure_logging(level: str) -> None:
    """Настраивает базовое логирование сервера."""

    logging.basicConfig(
        level=getattr(logging, level, logging.INFO),
        format="%(asctime)s %(levelname)s %(name)s: %(message)s",
    )
