from fastapi.testclient import TestClient

from app.config import Settings
from app.evaluators import HeuristicEvaluator
from app.main import create_app


MATERIAL = (
    "TCP — протокол транспортного уровня. Он устанавливает соединение, "
    "обеспечивает надёжную доставку данных и повторную передачу потерянных пакетов."
)


def make_client() -> TestClient:
    app = create_app(
        settings=Settings(evaluator="heuristic", log_level="WARNING"),
        evaluator=HeuristicEvaluator(),
    )
    return TestClient(app)


def test_health_reports_heuristic():
    with make_client() as client:
        response = client.get("/health")
        assert response.status_code == 200
        data = response.json()
        assert data["status"] == "ok"
        assert data["evaluator"] == "heuristic"
        assert data["model"] == "heuristic-tfidf"


def test_evaluate_returns_score_and_probabilities():
    with make_client() as client:
        response = client.post(
            "/api/v1/evaluate",
            json={
                "material_title": "TCP",
                "material_content": MATERIAL,
                "user_answer": MATERIAL,
                "max_score": 10,
                "include_probabilities": True,
            },
        )
        assert response.status_code == 200
        data = response.json()
        assert data["score"] == 10
        assert data["evaluator"] == "heuristic"
        assert data["probabilities"]["10"] > 0.0
        assert data["latency_ms"] >= 0.0
        assert response.headers["X-Process-Time-Ms"]


def test_evaluate_empty_answer_returns_zero():
    with make_client() as client:
        response = client.post(
            "/api/v1/evaluate",
            json={
                "material_title": "TCP",
                "material_content": MATERIAL,
                "user_answer": "",
            },
        )
        assert response.status_code == 200
        data = response.json()
        assert data["score"] == 0
        assert data["raw_score"] == 0.0


def test_evaluate_rejects_blank_material():
    with make_client() as client:
        response = client.post(
            "/api/v1/evaluate",
            json={
                "material_title": "TCP",
                "material_content": "   ",
                "user_answer": "ответ",
            },
        )
        assert response.status_code == 422


def test_evaluate_rejects_invalid_scale():
    with make_client() as client:
        response = client.post(
            "/api/v1/evaluate",
            json={
                "material_title": "TCP",
                "material_content": MATERIAL,
                "user_answer": "ответ",
                "max_score": 1,
            },
        )
        assert response.status_code == 422


def test_card_quality_endpoint():
    with make_client() as client:
        response = client.post(
            "/api/v1/card-quality",
            json={"title": "TCP", "content": MATERIAL},
        )
        assert response.status_code == 200
        data = response.json()
        assert data["is_sufficient"] is True
        assert data["evaluator"] == "heuristic"
        assert 0.0 <= data["complexity_score"] <= 5.0


def test_metrics_accumulate_requests():
    with make_client() as client:
        client.post(
            "/api/v1/evaluate",
            json={
                "material_title": "TCP",
                "material_content": MATERIAL,
                "user_answer": "TCP обеспечивает доставку данных",
            },
        )
        client.post(
            "/api/v1/card-quality",
            json={"title": "TCP", "content": MATERIAL},
        )
        response = client.get("/metrics")
        assert response.status_code == 200
        data = response.json()
        assert data["total_requests"] == 2
        assert data["evaluate_requests"] == 1
        assert data["card_quality_requests"] == 1
        assert data["errors"] == 0
        assert data["p95_latency_ms"] >= 0.0
