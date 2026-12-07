from __future__ import annotations

import sqlite3
import unittest
import re
from pathlib import Path


DATABASE_DIR = Path(__file__).resolve().parents[1]


def split_like_android(script: str) -> list[str]:
    statements: list[str] = []
    current: list[str] = []
    single_quote = False
    double_quote = False
    line_comment = False
    trigger = False
    index = 0

    while index < len(script):
        character = script[index]
        next_character = script[index + 1] if index + 1 < len(script) else "\0"
        if line_comment:
            if character == "\n":
                line_comment = False
                current.append(character)
            index += 1
            continue
        if not single_quote and not double_quote and character == "-" and next_character == "-":
            line_comment = True
            index += 2
            continue
        if character == "'" and not double_quote:
            current.append(character)
            if single_quote and next_character == "'":
                current.append(next_character)
                index += 2
                continue
            single_quote = not single_quote
            index += 1
            continue
        if character == '"' and not single_quote:
            double_quote = not double_quote
            current.append(character)
            index += 1
            continue
        if not single_quote and not double_quote and character == ";":
            upper = "".join(current).strip().upper()
            if not trigger and upper.startswith("CREATE TRIGGER"):
                trigger = True
            tokens = re.findall(r"\b(?:BEGIN|CASE|END)\b", upper)
            trigger_depth = sum(1 if token in ("BEGIN", "CASE") else -1 for token in tokens)
            if not trigger or trigger_depth == 0:
                if upper:
                    statements.append("".join(current).strip())
                current = []
                trigger = False
            else:
                current.append(character)
            index += 1
            continue
        current.append(character)
        index += 1

    remainder = "".join(current).strip()
    if remainder:
        statements.append(remainder)
    return statements


class AndroidAssetLoadingTests(unittest.TestCase):
    def test_android_loader_cria_schema_e_dados_demo(self) -> None:
        connection = sqlite3.connect(":memory:")
        connection.execute("PRAGMA foreign_keys = ON")
        try:
            for script_path in (
                *sorted((DATABASE_DIR / "migrations").glob("*.sql")),
                DATABASE_DIR / "seeds" / "demo.sql",
            ):
                for statement in split_like_android(script_path.read_text(encoding="utf-8")):
                    normalized = statement.strip().upper()
                    if (
                        not normalized
                        or normalized.startswith("PRAGMA ")
                        or normalized.startswith("BEGIN ")
                        or normalized == "BEGIN"
                        or normalized == "COMMIT"
                    ):
                        continue
                    connection.execute(statement)
            self.assertEqual("ok", connection.execute("PRAGMA integrity_check").fetchone()[0])
            self.assertEqual(3, connection.execute("SELECT count(*) FROM usuario").fetchone()[0])
            self.assertEqual(1, connection.execute("SELECT count(*) FROM aeronave").fetchone()[0])
        finally:
            connection.close()


if __name__ == "__main__":
    unittest.main(verbosity=2)
