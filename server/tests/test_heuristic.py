from app.evaluators import HeuristicEvaluator
from app.text_utils import build_evaluation_state, truncate_evaluation_parts


MATERIAL = (
    "TCP — протокол транспортного уровня. Он устанавливает соединение, "
    "обеспечивает надёжную доставку данных и повторную передачу потерянных пакетов."
)


def test_full_answer_scores_high():
    evaluator = HeuristicEvaluator()
    outcome = evaluator.evaluate(
        material_title="TCP",
        material_content=MATERIAL,
        user_answer=MATERIAL,
        max_score=10,
        include_probabilities=True,
    )
    assert outcome.score == 10
    assert outcome.evaluator == "heuristic"
    assert outcome.probabilities is not None
    assert len(outcome.probabilities) == 11


def test_empty_answer_scores_zero():
    evaluator = HeuristicEvaluator()
    outcome = evaluator.evaluate(
        material_title="TCP",
        material_content=MATERIAL,
        user_answer="   ",
        max_score=10,
        include_probabilities=True,
    )
    assert outcome.score == 0
    assert outcome.raw_score == 0.0
    assert outcome.confidence == 1.0
    assert outcome.probabilities["0"] == 1.0


def test_partial_answer_is_between_zero_and_full():
    evaluator = HeuristicEvaluator()
    outcome = evaluator.evaluate(
        material_title="TCP",
        material_content=MATERIAL,
        user_answer="TCP обеспечивает доставку данных",
        max_score=10,
        include_probabilities=False,
    )
    assert 0 < outcome.score < 10
    assert outcome.probabilities is None


def test_irrelevant_answer_scores_zero():
    evaluator = HeuristicEvaluator()
    outcome = evaluator.evaluate(
        material_title="TCP",
        material_content=MATERIAL,
        user_answer="Кошка спит на диване",
        max_score=10,
        include_probabilities=False,
    )
    assert outcome.score == 0


def test_truncation_flag_is_set_for_long_text():
    evaluator = HeuristicEvaluator(max_state_chars=120)
    outcome = evaluator.evaluate(
        material_title="TCP",
        material_content=MATERIAL * 5,
        user_answer="TCP обеспечивает доставку данных",
        max_score=10,
        include_probabilities=False,
    )
    assert outcome.truncated is True


def test_truncation_preserves_answer():
    title, content, answer, truncated = truncate_evaluation_parts(
        "Заголовок",
        "материал " * 100,
        "важный ответ пользователя",
        max_chars=200,
    )
    assert truncated is True
    assert "важный ответ" in answer
    assert len(content) < 1000


def test_build_state_contains_labels():
    state, truncated = build_evaluation_state("TCP", "Материал", "Ответ", max_chars=1000)
    assert truncated is False
    assert "Заголовок: TCP" in state
    assert "Материал: Материал" in state
    assert "Ответ пользователя: Ответ" in state


def test_card_quality_heuristic():
    evaluator = HeuristicEvaluator()
    good = evaluator.evaluate_card(title="TCP", content=MATERIAL)
    assert good.is_sufficient is True
    assert 0.0 <= good.sufficiency_probability <= 1.0
    assert 0.0 <= good.complexity_score <= 5.0

    poor = evaluator.evaluate_card(title="TCP", content="TCP")
    assert poor.is_sufficient is False
