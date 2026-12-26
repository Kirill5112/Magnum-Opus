"""Общие текстовые утилиты: токенизация, формирование state и критериев оценки."""

from __future__ import annotations

import math
import re
from collections import Counter
from typing import Iterable

TOKEN_RE = re.compile(r"[a-zа-я0-9]+", re.IGNORECASE)

# Небольшой список служебных слов: он не претендует на полноту и нужен
# только для устойчивости эвристического baseline.
STOP_WORDS = frozenset(
    """
    и в во не что он на я с со как а то все она так его но да ты к у же вы за бы по
    только ее мне было вот от меня еще нет о из ему теперь когда даже ну вдруг ли если
    уже или ни быть был него до вас нибудь опять уж вам ведь там потом себя ничего ей
    может они тут где есть надо ней для мы тебя их чем была сам чтоб без будто чего раз
    тоже себе под будет ж тогда кто этот того потому этого какой совсем ним здесь этом
    один почти мой тем чтобы нее сейчас были куда зачем всех никогда можно при наконец
    два об другой хоть после над больше тот через эти нас про всего них какая много
    разве три эту моя впрочем хорошо свою этой перед иногда лучше чуть том нельзя такой
    им более всегда конечно всю между это
    the a an and or of to in is are was were be been it this that for on with as by at
    from
    """.split(),
)

SCORE_DESCRIPTIONS_10 = [
    "0 - не помнит ничего по теме",
    "1 - помнит отдельные слова, но не суть",
    "2 - называет единичные факты, основное содержание не раскрыто",
    "3 - помнит некоторые факты, но допускает грубые ошибки и пропуски",
    "4 - воспроизводит часть материала с существенными пропусками",
    "5 - передаёт основную идею, но упускает важные детали",
    "6 - излагает большую часть материала с небольшими ошибками",
    "7 - достаточно полный ответ с отдельными неточностями",
    "8 - полный ответ, верно переданы ключевые факты, мелкие детали упущены",
    "9 - почти полный и точный ответ, незначительные пропуски",
    "10 - полностью и точно воспроизводит содержание материала",
]

COMPLEXITY_CRITERIA_6 = [
    "0 - очень простой: одно короткое определение или факт",
    "1 - простой: несколько базовых фактов без связей",
    "2 - средний: несколько связанных понятий и примеров",
    "3 - выше среднего: развёрнутое объяснение с деталями",
    "4 - сложный: много взаимосвязанных понятий и условий",
    "5 - очень сложный: насыщенный текст с большим числом деталей и связей",
]


def normalize_text(text: str) -> str:
    """Приводит текст к нижнему регистру и заменяет «ё» на «е»."""

    return text.lower().replace("ё", "е")


def tokenize(text: str) -> list[str]:
    """Выделяет значимые токены (без коротких слов и стоп-слов)."""

    return [
        token
        for token in TOKEN_RE.findall(normalize_text(text))
        if len(token) > 2 and token not in STOP_WORDS
    ]


def term_frequencies(tokens: Iterable[str]) -> Counter[str]:
    return Counter(tokens)


def cosine_similarity(left: Counter[str], right: Counter[str]) -> float:
    """Косинусное сходство двух мешков слов."""

    if not left or not right:
        return 0.0
    dot = sum(value * right.get(token, 0) for token, value in left.items())
    norm_left = math.sqrt(sum(value * value for value in left.values()))
    norm_right = math.sqrt(sum(value * value for value in right.values()))
    if norm_left == 0.0 or norm_right == 0.0:
        return 0.0
    return dot / (norm_left * norm_right)


def coverage(material_tokens: list[str], answer_tokens: list[str]) -> float:
    """Доля уникальных токенов материала, встретившихся в ответе."""

    material_set = set(material_tokens)
    if not material_set:
        return 0.0
    return len(material_set & set(answer_tokens)) / len(material_set)


def truncate_evaluation_parts(
    title: str,
    content: str,
    answer: str,
    max_chars: int,
) -> tuple[str, str, str, bool]:
    """Обрезает части запроса так, чтобы state уложился в [max_chars].

    Ответ пользователя имеет приоритет: он обрезается только в крайнем случае.
    """

    title = title.strip()
    content = content.strip()
    answer = answer.strip()
    header = f"Заголовок: {title}\n" if title else ""
    content_label = "Материал: "
    answer_label = "\nОтвет пользователя: "
    full_length = len(header) + len(content_label) + len(content) + len(answer_label) + len(answer)
    if full_length <= max_chars:
        return title, content, answer, False

    answer_budget = max(200, int(max_chars * 0.4))
    if len(answer) > answer_budget:
        answer = answer[:answer_budget].rstrip() + "…"

    fixed = len(header) + len(content_label) + len(answer_label) + len(answer)
    content_budget = max(0, max_chars - fixed - 1)
    if len(content) > content_budget:
        content = content[:content_budget].rstrip() + "…"

    # Если даже после этого строка длиннее лимита (например, очень длинный
    # заголовок), обрезаем её целиком.
    state = f"{header}{content_label}{content}{answer_label}{answer}"
    if len(state) > max_chars:
        state = state[:max_chars]
        # Повторно выделяем части из усечённой строки не нужно: важен сам факт.
        return title, content, answer, True
    return title, content, answer, True


def format_evaluation_state(title: str, content: str, answer: str) -> str:
    header = f"Заголовок: {title}\n" if title else ""
    return f"{header}Материал: {content}\nОтвет пользователя: {answer}"


def build_evaluation_state(
    title: str,
    content: str,
    answer: str,
    max_chars: int,
) -> tuple[str, bool]:
    """Формирует state для FRIDA и флаг обрезки."""

    title, content, answer, truncated = truncate_evaluation_parts(title, content, answer, max_chars)
    return format_evaluation_state(title, content, answer), truncated


def build_card_state(title: str, content: str, max_chars: int) -> tuple[str, bool]:
    """Формирует state для проверки качества карточки."""

    title = title.strip()
    content = content.strip()
    header = f"Заголовок: {title}\n"
    full = f"{header}Материал: {content}"
    if len(full) <= max_chars:
        return full, False
    budget = max(0, max_chars - len(header) - len("Материал: ") - 1)
    return f"{header}Материал: {content[:budget].rstrip()}…", True


def score_criteria(max_score: int) -> list[str]:
    """Описания уровней шкалы 0..max_score для вопроса типа `score`."""

    if max_score == 10:
        return list(SCORE_DESCRIPTIONS_10)
    descriptions: list[str] = []
    for level in range(max_score + 1):
        share = level / max_score
        if share == 0:
            text = "не помнит ничего по теме"
        elif share < 0.2:
            text = "помнит отдельные слова, но не суть"
        elif share < 0.4:
            text = "называет единичные факты, основное содержание не раскрыто"
        elif share < 0.6:
            text = "передаёт часть материала с существенными пропусками"
        elif share < 0.8:
            text = "излагает большую часть материала с небольшими неточностями"
        elif share < 1.0:
            text = "почти полный и точный ответ, незначительные пропуски"
        else:
            text = "полностью и точно воспроизводит содержание материала"
        descriptions.append(f"{level} - {text}")
    return descriptions


def score_instructions(max_score: int) -> str:
    return (
        "Оцени, насколько ответ пользователя соответствует эталонному материалу. "
        "Учитывай полноту, точность и отсутствие фактических ошибок. "
        f"Выбери один уровень по шкале от 0 до {max_score}."
    )


def complexity_criteria() -> list[str]:
    return list(COMPLEXITY_CRITERIA_6)


def probability_distribution(raw_score: float, max_score: int, sigma: float = 1.5) -> dict[str, float]:
    """Сглаженное распределение вероятностей вокруг ожидаемого уровня."""

    weights = {
        level: math.exp(-abs(level - raw_score) / sigma)
        for level in range(max_score + 1)
    }
    total = sum(weights.values())
    if total == 0.0:
        return {str(level): (1.0 if level == 0 else 0.0) for level in range(max_score + 1)}
    return {str(level): round(weight / total, 6) for level, weight in weights.items()}
