"""Pydantic-схемы запросов и ответов API."""

from __future__ import annotations

from pydantic import BaseModel, Field, field_validator


class EvaluateRequest(BaseModel):
    """Запрос на оценку свободного ответа пользователя."""

    material_title: str = Field(default="", max_length=500, description="Заголовок материала")
    material_content: str = Field(min_length=1, max_length=20_000, description="Эталонный текст материала")
    user_answer: str = Field(default="", max_length=20_000, description="Ответ пользователя")
    max_score: int = Field(default=10, ge=2, le=10, description="Верхняя граница шкалы (0..max_score)")
    include_probabilities: bool = Field(default=True, description="Возвращать распределение по уровням")

    @field_validator("material_content")
    @classmethod
    def material_content_not_blank(cls, value: str) -> str:
        if not value.strip():
            raise ValueError("Содержимое материала не должно быть пустым")
        return value


class EvaluateResponse(BaseModel):
    """Результат оценки ответа."""

    score: int = Field(description="Оценка по шкале 0..max_score")
    raw_score: float = Field(description="Ожидаемый уровень по распределению модели")
    confidence: float | None = Field(default=None, description="Уверенность модели (0..1)")
    probabilities: dict[str, float] | None = Field(
        default=None,
        description="Распределение вероятностей по уровням шкалы",
    )
    model: str = Field(description="Идентификатор модели или baseline")
    evaluator: str = Field(description="Фактически использованный оценщик: frida или heuristic")
    latency_ms: float = Field(description="Время обработки запроса, мс")
    truncated: bool = Field(default=False, description="Был ли текст обрезан под контекст модели")


class CardQualityRequest(BaseModel):
    """Запрос на проверку качества и сложности карточки."""

    title: str = Field(min_length=1, max_length=500, description="Заголовок материала")
    content: str = Field(min_length=1, max_length=20_000, description="Текст материала")

    @field_validator("title", "content")
    @classmethod
    def not_blank(cls, value: str) -> str:
        if not value.strip():
            raise ValueError("Поле не должно быть пустым")
        return value


class CardQualityResponse(BaseModel):
    """Результат проверки карточки."""

    is_sufficient: bool = Field(description="Достаточно ли содержимого для раскрытия заголовка")
    sufficiency_probability: float = Field(description="Вероятность достаточности (0..1)")
    complexity_score: float = Field(description="Оценка сложности (0..5)")
    model: str = Field(description="Идентификатор модели или baseline")
    evaluator: str = Field(description="Фактически использованный оценщик: frida или heuristic")
    latency_ms: float = Field(description="Время обработки запроса, мс")
    truncated: bool = Field(default=False, description="Был ли текст обрезан под контекст модели")


class HealthResponse(BaseModel):
    """Состояние сервера."""

    status: str
    evaluator: str
    model: str
    version: str
    fallback_reason: str | None = None


class MetricsResponse(BaseModel):
    """Снимок метрик производительности."""

    total_requests: int
    evaluate_requests: int
    card_quality_requests: int
    errors: int
    avg_latency_ms: float
    p50_latency_ms: float
    p95_latency_ms: float
    p99_latency_ms: float
    max_latency_ms: float
