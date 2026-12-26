"""FastAPI-приложение: REST API для оценки ответов и проверки карточек."""

from __future__ import annotations

import logging
import time
from contextlib import asynccontextmanager

from fastapi import FastAPI, HTTPException, Request
from fastapi.middleware.cors import CORSMiddleware

from . import __version__
from .config import Settings, configure_logging, load_settings
from .evaluators import Evaluator, FridaEvaluator, HeuristicEvaluator
from .metrics import Metrics
from .schemas import (
    CardQualityRequest,
    CardQualityResponse,
    EvaluateRequest,
    EvaluateResponse,
    HealthResponse,
    MetricsResponse,
)

logger = logging.getLogger(__name__)


def build_evaluator(settings: Settings) -> tuple[Evaluator, str | None]:
    """Создаёт оценщик по настройкам; при необходимости включает fallback."""

    if settings.evaluator == "heuristic":
        return HeuristicEvaluator(max_state_chars=settings.max_state_chars), None

    try:
        evaluator = FridaEvaluator(
            model_id=settings.model_id,
            backend=settings.frida_backend,
            threads=settings.frida_threads,
            state_max=settings.frida_state_max,
            max_state_chars=settings.max_state_chars,
        )
        logger.info("FRIDA-Decisions V1 загружена: %s (%s)", settings.model_id, settings.frida_backend)
        return evaluator, None
    except Exception as exc:  # noqa: BLE001 - fallback должен пережить любую ошибку загрузки
        if not settings.allow_fallback:
            raise
        logger.warning("FRIDA недоступна, используется эвристика: %s", exc)
        return HeuristicEvaluator(max_state_chars=settings.max_state_chars), str(exc)


def create_app(
    settings: Settings | None = None,
    evaluator: Evaluator | None = None,
) -> FastAPI:
    """Фабрика приложения (удобна для тестов с подменой оценщика)."""

    current_settings = settings or load_settings()
    configure_logging(current_settings.log_level)

    app = FastAPI(
        title="Magnum Opus AI Server",
        version=__version__,
        description=(
            "Сервер оценки свободного ответа по материалу на базе FRIDA-Decisions V1. "
            "Возвращает оценку 0..10, уверенность и распределение по уровням шкалы."
        ),
    )
    app.add_middleware(
        CORSMiddleware,
        allow_origins=["*"],
        allow_credentials=False,
        allow_methods=["*"],
        allow_headers=["*"],
    )

    app.state.settings = current_settings
    app.state.evaluator = evaluator
    app.state.fallback_reason = None
    app.state.metrics = Metrics()

    @asynccontextmanager
    async def lifespan(application: FastAPI):
        if application.state.evaluator is None:
            loaded, reason = build_evaluator(current_settings)
            application.state.evaluator = loaded
            application.state.fallback_reason = reason
        yield

    app.router.lifespan_context = lifespan

    @app.middleware("http")
    async def add_process_time_header(request: Request, call_next):
        started = time.perf_counter()
        response = await call_next(request)
        elapsed_ms = (time.perf_counter() - started) * 1000
        response.headers["X-Process-Time-Ms"] = f"{elapsed_ms:.2f}"
        return response

    @app.get("/", include_in_schema=False)
    def root() -> dict[str, str]:
        return {
            "name": "Magnum Opus AI Server",
            "version": __version__,
            "health": "/health",
            "docs": "/docs",
        }

    @app.get("/health", response_model=HealthResponse)
    def health(request: Request) -> HealthResponse:
        current = request.app.state.evaluator
        return HealthResponse(
            status="ok",
            evaluator=current.name,
            model=current.model,
            version=__version__,
            fallback_reason=request.app.state.fallback_reason,
        )

    @app.post("/api/v1/evaluate", response_model=EvaluateResponse, response_model_exclude_none=True)
    def evaluate(payload: EvaluateRequest, request: Request) -> EvaluateResponse:
        started = time.perf_counter()
        metrics: Metrics = request.app.state.metrics
        try:
            outcome = request.app.state.evaluator.evaluate(
                material_title=payload.material_title,
                material_content=payload.material_content,
                user_answer=payload.user_answer,
                max_score=payload.max_score,
                include_probabilities=payload.include_probabilities,
            )
        except Exception as exc:  # noqa: BLE001 - ошибка инференса не должна ронять сервер
            latency_ms = (time.perf_counter() - started) * 1000
            metrics.record("evaluate", latency_ms, error=True)
            logger.exception("Ошибка оценки ответа")
            raise HTTPException(status_code=500, detail="Не удалось оценить ответ") from exc

        latency_ms = (time.perf_counter() - started) * 1000
        metrics.record("evaluate", latency_ms)
        return EvaluateResponse(
            score=outcome.score,
            raw_score=outcome.raw_score,
            confidence=outcome.confidence,
            probabilities=outcome.probabilities,
            model=outcome.model,
            evaluator=outcome.evaluator,
            latency_ms=round(latency_ms, 3),
            truncated=outcome.truncated,
        )

    @app.post(
        "/api/v1/card-quality",
        response_model=CardQualityResponse,
        response_model_exclude_none=True,
    )
    def card_quality(payload: CardQualityRequest, request: Request) -> CardQualityResponse:
        started = time.perf_counter()
        metrics: Metrics = request.app.state.metrics
        try:
            outcome = request.app.state.evaluator.evaluate_card(
                title=payload.title,
                content=payload.content,
            )
        except Exception as exc:  # noqa: BLE001
            latency_ms = (time.perf_counter() - started) * 1000
            metrics.record("card_quality", latency_ms, error=True)
            logger.exception("Ошибка проверки карточки")
            raise HTTPException(status_code=500, detail="Не удалось проверить карточку") from exc

        latency_ms = (time.perf_counter() - started) * 1000
        metrics.record("card_quality", latency_ms)
        return CardQualityResponse(
            is_sufficient=outcome.is_sufficient,
            sufficiency_probability=outcome.sufficiency_probability,
            complexity_score=outcome.complexity_score,
            model=outcome.model,
            evaluator=outcome.evaluator,
            latency_ms=round(latency_ms, 3),
            truncated=outcome.truncated,
        )

    @app.get("/metrics", response_model=MetricsResponse)
    def metrics(request: Request) -> MetricsResponse:
        return MetricsResponse(**request.app.state.metrics.snapshot())

    return app


app = create_app()
