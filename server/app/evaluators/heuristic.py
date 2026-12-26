"""Эвристический baseline: косинус TF и покрытие токенов материала.

Нужен как fallback при недоступности FRIDA и как базовая линия для сравнения
качества в вычислительных экспериментах.
"""

from __future__ import annotations

from .base import CardQualityOutcome, EvaluationOutcome, Evaluator
from ..text_utils import (
    build_evaluation_state,
    cosine_similarity,
    coverage,
    probability_distribution,
    term_frequencies,
    tokenize,
    truncate_evaluation_parts,
)


class HeuristicEvaluator(Evaluator):
    """Детерминированная оценка без нейросети."""

    name = "heuristic"
    model = "heuristic-tfidf"

    def __init__(self, max_state_chars: int = 1800) -> None:
        self._max_state_chars = max_state_chars

    def evaluate(
        self,
        *,
        material_title: str,
        material_content: str,
        user_answer: str,
        max_score: int,
        include_probabilities: bool,
    ) -> EvaluationOutcome:
        title, content, answer, truncated = truncate_evaluation_parts(
            material_title,
            material_content,
            user_answer,
            self._max_state_chars,
        )
        # Строим state, чтобы гарантировать ту же логику обрезки, что и у FRIDA.
        _state, _ = build_evaluation_state(title, content, answer, self._max_state_chars)

        if not answer:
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
                truncated=truncated,
            )

        material_tokens = tokenize(f"{title} {content}")
        answer_tokens = tokenize(answer)
        if not material_tokens or not answer_tokens:
            similarity = 0.0
        else:
            cosine = cosine_similarity(
                term_frequencies(material_tokens),
                term_frequencies(answer_tokens),
            )
            covered = coverage(material_tokens, answer_tokens)
            similarity = 0.5 * cosine + 0.5 * covered
            # Короткий ответ не может считаться полным, даже если попал в ключевые слова.
            length_ratio = min(1.0, len(answer_tokens) / max(1.0, len(material_tokens) * 0.25))
            similarity *= 0.7 + 0.3 * length_ratio
            similarity = max(0.0, min(1.0, similarity))

        raw_score = similarity * max_score
        score = max(0, min(max_score, int(round(raw_score))))
        confidence = round(0.5 + 0.5 * similarity, 4)
        probabilities = (
            probability_distribution(raw_score, max_score)
            if include_probabilities
            else None
        )
        return EvaluationOutcome(
            score=score,
            raw_score=round(raw_score, 4),
            confidence=confidence,
            probabilities=probabilities,
            model=self.model,
            evaluator=self.name,
            truncated=truncated,
        )

    def evaluate_card(self, *, title: str, content: str) -> CardQualityOutcome:
        title, content, _, truncated = truncate_evaluation_parts(
            title,
            content,
            "",
            self._max_state_chars,
        )
        title_tokens = tokenize(title)
        content_tokens = tokenize(content)
        if title_tokens:
            overlap = len(set(title_tokens) & set(content_tokens)) / len(set(title_tokens))
        else:
            overlap = 0.5
        length_score = min(1.0, len(content_tokens) / 25.0)
        sufficiency = max(0.0, min(1.0, 0.6 * length_score + 0.4 * overlap))

        word_count = len(content_tokens)
        unique_ratio = len(set(content_tokens)) / max(1, word_count)
        average_length = sum(len(token) for token in content_tokens) / max(1, word_count)
        complexity = 0.5 + word_count / 40.0 + (average_length - 4.0) * 0.3 + unique_ratio * 0.5
        complexity = max(0.0, min(5.0, complexity))

        return CardQualityOutcome(
            is_sufficient=sufficiency >= 0.5,
            sufficiency_probability=round(sufficiency, 4),
            complexity_score=round(complexity, 3),
            model=self.model,
            evaluator=self.name,
            truncated=truncated,
        )
