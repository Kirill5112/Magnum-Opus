"""Базовый интерфейс оценщика."""

from __future__ import annotations

from abc import ABC, abstractmethod
from dataclasses import dataclass


@dataclass(frozen=True)
class EvaluationOutcome:
    """Результат оценки ответа без привязки к HTTP."""

    score: int
    raw_score: float
    confidence: float | None
    probabilities: dict[str, float] | None
    model: str
    evaluator: str
    truncated: bool


@dataclass(frozen=True)
class CardQualityOutcome:
    """Результат проверки качества карточки."""

    is_sufficient: bool
    sufficiency_probability: float
    complexity_score: float
    model: str
    evaluator: str
    truncated: bool


class Evaluator(ABC):
    """Общий контракт оценщика."""

    name: str
    model: str

    @abstractmethod
    def evaluate(
        self,
        *,
        material_title: str,
        material_content: str,
        user_answer: str,
        max_score: int,
        include_probabilities: bool,
    ) -> EvaluationOutcome:
        """Оценивает свободный ответ пользователя по шкале 0..max_score."""

    @abstractmethod
    def evaluate_card(self, *, title: str, content: str) -> CardQualityOutcome:
        """Проверяет достаточность и сложность карточки."""
