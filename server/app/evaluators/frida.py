"""Оценщик на базе FRIDA-Decisions V1 (T5-энкодер, 823M параметров).

Модель не генерирует текст: она за один проход оценивает заранее заданные
варианты ответа и возвращает вероятности. Для оценки свободного ответа
используется вопрос типа `score` со шкалой 0..max_score.
"""

from __future__ import annotations

import threading
from typing import Any

from .base import CardQualityOutcome, EvaluationOutcome, Evaluator
from ..text_utils import (
    build_card_state,
    build_evaluation_state,
    complexity_criteria,
    score_criteria,
    score_instructions,
)


class FridaEvaluator(Evaluator):
    """Обёртка над `frida_decisions.Judge` / `OnnxJudge`."""

    name = "frida"

    def __init__(
        self,
        model_id: str = "ai-forever/FRIDA-Decisions",
        backend: str = "onnx",
        threads: int = 4,
        state_max: int = 512,
        max_state_chars: int = 1800,
        judge: Any | None = None,
    ) -> None:
        self.model = model_id
        self._max_state_chars = max_state_chars
        # ONNX Runtime Session и PyTorch-модель безопаснее вызывать последовательно.
        self._lock = threading.Lock()

        if judge is not None:
            self._judge = judge
            return

        if backend == "onnx":
            from frida_decisions import OnnxJudge

            self._judge = OnnxJudge.from_pretrained(
                model_id,
                threads=threads,
                state_max=state_max,
            )
        elif backend == "torch":
            from frida_decisions import Judge

            self._judge = Judge.from_pretrained(model_id, state_max=state_max)
        else:
            raise ValueError(f"Неизвестный бэкенд FRIDA: {backend!r}")

    def _call(self, request: dict[str, Any]) -> dict[str, Any]:
        with self._lock:
            return self._judge(request)

    @staticmethod
    def _usage_truncated(response: dict[str, Any]) -> bool:
        usage = response.get("usage")
        if isinstance(usage, dict):
            return bool(usage.get("state_truncated", False))
        return False

    def evaluate(
        self,
        *,
        material_title: str,
        material_content: str,
        user_answer: str,
        max_score: int,
        include_probabilities: bool,
    ) -> EvaluationOutcome:
        state, local_truncated = build_evaluation_state(
            material_title,
            material_content,
            user_answer,
            self._max_state_chars,
        )
        if not user_answer.strip():
            probabilities = (
                {str(level): (1.0 if level == 0 else 0.0) for level in range(max_score + 1)}
                if include_probabilities
                else None
            )
            return EvaluationOutcome(
                score=0,
                raw_score=0.0,
                confidence=1.0,
                probabilities=probabilities,
                model=self.model,
                evaluator=self.name,
                truncated=local_truncated,
            )

        request = {
            "state": state,
            "questions": {
                "match": {
                    "type": "score",
                    "instructions": score_instructions(max_score),
                    "criteria": score_criteria(max_score),
                },
            },
        }
        response = self._call(request)
        answer = response["answers"]["match"]
        raw_score = float(answer["score"])
        score = max(0, min(max_score, int(round(raw_score))))
        confidence_raw = answer.get("confidence")
        confidence = float(confidence_raw) if confidence_raw is not None else None
        probabilities = None
        if include_probabilities:
            raw_probabilities = answer.get("probabilities") or {}
            probabilities = {str(key): float(value) for key, value in raw_probabilities.items()}
        return EvaluationOutcome(
            score=score,
            raw_score=round(raw_score, 4),
            confidence=round(confidence, 4) if confidence is not None else None,
            probabilities=probabilities,
            model=self.model,
            evaluator=self.name,
            truncated=local_truncated or self._usage_truncated(response),
        )

    def evaluate_card(self, *, title: str, content: str) -> CardQualityOutcome:
        state, local_truncated = build_card_state(title, content, self._max_state_chars)
        request = {
            "state": state,
            "questions": {
                "sufficient": {
                    "type": "noul",
                    "instructions": (
                        "Достаточно ли содержимого материала, чтобы раскрыть заголовок "
                        "и дать полный ответ по теме?"
                    ),
                },
                "complexity": {
                    "type": "score",
                    "instructions": (
                        "Оцени сложность материала для запоминания по шкале от 0 до 5."
                    ),
                    "criteria": complexity_criteria(),
                },
            },
        }
        response = self._call(request)
        sufficiency = float(response["answers"]["sufficient"]["noul"])
        complexity = float(response["answers"]["complexity"]["score"])
        return CardQualityOutcome(
            is_sufficient=sufficiency >= 0.5,
            sufficiency_probability=round(sufficiency, 4),
            complexity_score=round(complexity, 3),
            model=self.model,
            evaluator=self.name,
            truncated=local_truncated or self._usage_truncated(response),
        )
