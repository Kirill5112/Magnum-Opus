from app.evaluators import FridaEvaluator


class FakeJudge:
    def __init__(self, response):
        self.response = response
        self.requests = []

    def __call__(self, request):
        self.requests.append(request)
        return self.response


def make_evaluation_response(score=7.4, confidence=0.82, state_truncated=False):
    return {
        "answers": {
            "match": {
                "type": "score",
                "score": score,
                "confidence": confidence,
                "probabilities": {
                    "0": 0.0,
                    "1": 0.0,
                    "2": 0.0,
                    "3": 0.01,
                    "4": 0.02,
                    "5": 0.05,
                    "6": 0.1,
                    "7": 0.3,
                    "8": 0.4,
                    "9": 0.1,
                    "10": 0.02,
                },
            },
        },
        "usage": {"state_truncated": state_truncated},
    }


def test_evaluate_parses_score_and_probabilities():
    judge = FakeJudge(make_evaluation_response())
    evaluator = FridaEvaluator(judge=judge)

    outcome = evaluator.evaluate(
        material_title="TCP",
        material_content="TCP обеспечивает надёжную доставку данных.",
        user_answer="TCP надёжно доставляет данные.",
        max_score=10,
        include_probabilities=True,
    )

    assert outcome.score == 7
    assert outcome.raw_score == 7.4
    assert outcome.confidence == 0.82
    assert outcome.evaluator == "frida"
    assert outcome.model == "ai-forever/FRIDA-Decisions"
    assert outcome.probabilities is not None
    assert len(outcome.probabilities) == 11
    assert outcome.truncated is False

    request = judge.requests[0]
    assert request["questions"]["match"]["type"] == "score"
    assert len(request["questions"]["match"]["criteria"]) == 11
    assert "TCP" in request["state"]
    assert "Ответ пользователя" in request["state"]


def test_evaluate_empty_answer_does_not_call_judge():
    judge = FakeJudge(make_evaluation_response())
    evaluator = FridaEvaluator(judge=judge)

    outcome = evaluator.evaluate(
        material_title="TCP",
        material_content="TCP обеспечивает надёжную доставку данных.",
        user_answer="   ",
        max_score=10,
        include_probabilities=True,
    )

    assert outcome.score == 0
    assert outcome.probabilities["0"] == 1.0
    assert judge.requests == []


def test_evaluate_uses_usage_truncation_flag():
    judge = FakeJudge(make_evaluation_response(state_truncated=True))
    evaluator = FridaEvaluator(judge=judge)

    outcome = evaluator.evaluate(
        material_title="TCP",
        material_content="Материал",
        user_answer="Ответ",
        max_score=10,
        include_probabilities=False,
    )

    assert outcome.truncated is True
    assert outcome.probabilities is None


def test_evaluate_truncates_local_state():
    judge = FakeJudge(make_evaluation_response())
    evaluator = FridaEvaluator(judge=judge, max_state_chars=80)

    outcome = evaluator.evaluate(
        material_title="TCP",
        material_content="Очень длинный материал " * 20,
        user_answer="Короткий ответ",
        max_score=10,
        include_probabilities=False,
    )

    assert outcome.truncated is True
    assert len(judge.requests[0]["state"]) <= 80


def test_evaluate_card_parses_noul_and_score():
    response = {
        "answers": {
            "sufficient": {"type": "noul", "noul": 0.81},
            "complexity": {"type": "score", "score": 2.6},
        },
        "usage": {"state_truncated": False},
    }
    judge = FakeJudge(response)
    evaluator = FridaEvaluator(judge=judge)

    outcome = evaluator.evaluate_card(title="TCP", content="TCP — протокол.")

    assert outcome.is_sufficient is True
    assert outcome.sufficiency_probability == 0.81
    assert outcome.complexity_score == 2.6
    assert judge.requests[0]["questions"]["sufficient"]["type"] == "noul"
    assert judge.requests[0]["questions"]["complexity"]["type"] == "score"
