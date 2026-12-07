from __future__ import annotations

import argparse
import sqlite3
from pathlib import Path


DATABASE_DIR = Path(__file__).resolve().parents[1]
MIGRATIONS = sorted((DATABASE_DIR / "migrations").glob("*.sql"))
SEED_PATH = DATABASE_DIR / "seeds" / "demo.sql"


def build_database(output: Path, with_demo_data: bool) -> None:
    if output.exists():
        raise FileExistsError(
            f"O arquivo ja existe: {output}. Escolha outro caminho ou remova-o conscientemente."
        )

    output.parent.mkdir(parents=True, exist_ok=True)
    connection = sqlite3.connect(output)
    try:
        connection.execute("PRAGMA foreign_keys = ON")
        for migration in MIGRATIONS:
            connection.executescript(migration.read_text(encoding="utf-8"))
        if with_demo_data:
            connection.executescript(SEED_PATH.read_text(encoding="utf-8"))

        integrity = connection.execute("PRAGMA integrity_check").fetchone()[0]
        foreign_key_errors = connection.execute("PRAGMA foreign_key_check").fetchall()
        if integrity != "ok" or foreign_key_errors:
            raise RuntimeError(
                f"Falha de integridade: integrity_check={integrity}, "
                f"foreign_key_check={foreign_key_errors}"
            )
        connection.commit()
    except Exception:
        connection.close()
        output.unlink(missing_ok=True)
        raise
    finally:
        if connection:
            connection.close()


def main() -> None:
    parser = argparse.ArgumentParser(description="Constroi o banco SQLite do projeto Hangar.")
    parser.add_argument("output", type=Path, help="Caminho do arquivo .db a criar")
    parser.add_argument(
        "--with-demo-data",
        action="store_true",
        help="Inclui hangar, usuarios e aeronave ficticios para demonstracao",
    )
    args = parser.parse_args()
    build_database(args.output.resolve(), args.with_demo_data)
    print(f"Banco criado e validado: {args.output.resolve()}")


if __name__ == "__main__":
    main()
