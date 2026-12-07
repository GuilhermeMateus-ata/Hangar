from __future__ import annotations

import sqlite3
import tempfile
import unittest
from pathlib import Path


DATABASE_DIR = Path(__file__).resolve().parents[1]
MIGRATIONS = sorted((DATABASE_DIR / "migrations").glob("*.sql"))
SEED = (DATABASE_DIR / "seeds" / "demo.sql").read_text(encoding="utf-8")


class HangarDatabaseTests(unittest.TestCase):
    def setUp(self) -> None:
        self.temp_dir = tempfile.TemporaryDirectory()
        self.db_path = Path(self.temp_dir.name) / "hangar_test.db"
        self.connection = sqlite3.connect(self.db_path)
        self.connection.execute("PRAGMA foreign_keys = ON")
        for migration in MIGRATIONS:
            self.connection.executescript(migration.read_text(encoding="utf-8"))
        self.connection.executescript(SEED)

    def tearDown(self) -> None:
        self.connection.close()
        self.temp_dir.cleanup()

    def scalar(self, sql: str, parameters: tuple[object, ...] = ()) -> object:
        return self.connection.execute(sql, parameters).fetchone()[0]

    def test_integridade_e_migracao(self) -> None:
        self.assertEqual("ok", self.scalar("PRAGMA integrity_check"))
        self.assertEqual([], self.connection.execute("PRAGMA foreign_key_check").fetchall())
        self.assertEqual(3, self.scalar("SELECT max(versao) FROM schema_migrations"))

    def test_matricula_da_aeronave_e_unica(self) -> None:
        with self.assertRaises(sqlite3.IntegrityError):
            self.connection.execute(
                """
                INSERT INTO aeronave (
                    hangar_id, matricula, modelo, fabricante, manual_uri,
                    ano_fabricacao, tipo_motor, tipo_combustivel,
                    limite_horas_motor, criado_por_usuario_id
                )
                SELECT hangar_id, matricula, modelo, fabricante, manual_uri,
                       ano_fabricacao, tipo_motor, tipo_combustivel,
                       limite_horas_motor, criado_por_usuario_id
                  FROM aeronave WHERE matricula = 'PT-TCC'
                """
            )

    def test_agendamento_sobreposto_e_bloqueado(self) -> None:
        aeronave_id = self.scalar("SELECT id FROM aeronave WHERE matricula = 'PT-TCC'")
        piloto_id = self.scalar("SELECT usuario_id FROM piloto WHERE licenca_piloto = 'ANAC-PIL-DEMO-001'")
        with self.assertRaisesRegex(sqlite3.IntegrityError, "Horario indisponivel"):
            self.connection.execute(
                """
                INSERT INTO agendamento
                    (aeronave_id, piloto_id, data_hora_inicio, data_hora_fim)
                VALUES (?, ?, '2026-10-01 11:00:00', '2026-10-01 13:00:00')
                """,
                (aeronave_id, piloto_id),
            )

    def test_piloto_nao_pode_reservar_duas_aeronaves_no_mesmo_horario(self) -> None:
        other = self.copy_aircraft(hours=0)
        pilot = self.scalar("SELECT usuario_id FROM piloto")
        insert = """
            INSERT INTO agendamento (aeronave_id, piloto_id, data_hora_inicio, data_hora_fim)
            VALUES (?, ?, ?, ?)
        """
        with self.assertRaisesRegex(sqlite3.IntegrityError, "Piloto indisponivel"):
            self.connection.execute(insert, (other, pilot, "2026-10-01 11:00", "2026-10-01 13:00"))
        self.connection.execute(insert, (other, pilot, "2026-10-01 12:00", "2026-10-01 13:00"))
        with self.assertRaisesRegex(sqlite3.IntegrityError, "Piloto indisponivel"):
            self.connection.execute(
                "UPDATE agendamento SET data_hora_inicio = '2026-10-01 11:00' WHERE aeronave_id = ?",
                (other,),
            )

    def copy_aircraft(self, hours: int) -> int:
        cursor = self.connection.execute(
            """
            INSERT INTO aeronave (
                hangar_id, matricula, modelo, fabricante, manual_uri,
                ano_fabricacao, tipo_motor, tipo_combustivel, horas_motor,
                limite_horas_motor, criado_por_usuario_id
            )
            SELECT hangar_id, 'PT-TST', modelo, fabricante, manual_uri,
                   ano_fabricacao, tipo_motor, tipo_combustivel, ?,
                   limite_horas_motor, criado_por_usuario_id
              FROM aeronave WHERE matricula = 'PT-TCC'
            """,
            (hours,),
        )
        return cursor.lastrowid

    def test_exige_habilitacao_somente_quando_definida(self) -> None:
        aircraft = self.scalar("SELECT id FROM aeronave")
        pilot = self.scalar("SELECT usuario_id FROM piloto")
        insert = """
            INSERT INTO agendamento (aeronave_id, piloto_id, data_hora_inicio, data_hora_fim)
            VALUES (?, ?, '2026-10-02 10:00', '2026-10-02 11:00')
        """
        for code in ("MLTE", "MNTE"):
            self.connection.execute(
                "UPDATE aeronave SET habilitacao_exigida_id = "
                "(SELECT id FROM tipo_habilitacao_aeronave WHERE codigo = ?) WHERE id = ?",
                (code, aircraft),
            )
            if code == "MLTE":
                with self.assertRaisesRegex(sqlite3.IntegrityError, "Piloto sem habilitacao"):
                    self.connection.execute(insert, (aircraft, pilot))
            else:
                self.connection.execute(insert, (aircraft, pilot))

    def test_cadastro_com_horas_no_limite_gera_tres_alertas(self) -> None:
        aircraft = self.copy_aircraft(hours=1000)
        alerts = self.connection.execute(
            "SELECT nivel FROM alerta_horas_voo WHERE aeronave_id = ? ORDER BY id", (aircraft,)
        ).fetchall()
        self.assertEqual([("AMARELO",), ("LARANJA",), ("VERMELHO",)], alerts)

    def test_manutencao_exige_status_em_manutencao(self) -> None:
        aeronave_id = self.scalar("SELECT id FROM aeronave WHERE matricula = 'PT-TCC'")
        mecanico_id = self.scalar("SELECT usuario_id FROM mecanico WHERE crea_anac = 'ANAC-MEC-DEMO-001'")
        with self.assertRaisesRegex(sqlite3.IntegrityError, "Apenas aeronaves em manutencao"):
            self.connection.execute(
                """
                INSERT INTO manutencao (
                    aeronave_id, mecanico_id, registrada_por_usuario_id,
                    tipo_manutencao, data_manutencao, possivel_falha
                ) VALUES (?, ?, ?, 'PREVENTIVA', date('now'), 'Inspecao programada')
                """,
                (aeronave_id, mecanico_id, mecanico_id),
            )

    def test_alteracao_de_status_habilita_manutencao(self) -> None:
        aeronave_id = self.scalar("SELECT id FROM aeronave WHERE matricula = 'PT-TCC'")
        mecanico_id = self.scalar("SELECT usuario_id FROM mecanico WHERE crea_anac = 'ANAC-MEC-DEMO-001'")
        self.connection.execute(
            """
            INSERT INTO status_aeronave_historico (
                aeronave_id, status_anterior, status_novo, motivo,
                tipo_manutencao, mecanico_id, alterado_por_usuario_id
            ) VALUES (?, 'ATIVA', 'EM_MANUTENCAO', 'Check programado',
                      'PREVENTIVA', ?, ?)
            """,
            (aeronave_id, mecanico_id, mecanico_id),
        )
        self.assertEqual(
            "EM_MANUTENCAO",
            self.scalar("SELECT status FROM aeronave WHERE id = ?", (aeronave_id,)),
        )
        self.connection.execute(
            """
            INSERT INTO manutencao (
                aeronave_id, mecanico_id, registrada_por_usuario_id,
                tipo_manutencao, data_manutencao, possivel_falha
            ) VALUES (?, ?, ?, 'PREVENTIVA', date('now'), 'Check programado')
            """,
            (aeronave_id, mecanico_id, mecanico_id),
        )
        self.assertEqual(1, self.scalar("SELECT count(*) FROM manutencao"))

    def test_voo_atualiza_horas_e_gera_alerta_amarelo(self) -> None:
        aeronave_id = self.scalar("SELECT id FROM aeronave WHERE matricula = 'PT-TCC'")
        piloto_id = self.scalar("SELECT usuario_id FROM piloto WHERE licenca_piloto = 'ANAC-PIL-DEMO-001'")
        self.connection.execute(
            """
            INSERT INTO registro_voo (
                aeronave_id, piloto_id, data_hora_inicio, data_hora_fim,
                horas_motor_adicionadas, status
            ) VALUES (?, ?, '2026-09-10 10:00:00', '2026-09-10 12:00:00', 15, 'CONCLUIDO')
            """,
            (aeronave_id, piloto_id),
        )
        self.assertEqual(905, self.scalar("SELECT horas_motor FROM aeronave WHERE id = ?", (aeronave_id,)))
        self.assertEqual(
            "AMARELO",
            self.scalar("SELECT nivel FROM alerta_horas_voo WHERE aeronave_id = ?", (aeronave_id,)),
        )
        with self.assertRaisesRegex(sqlite3.IntegrityError, "Registro de voo concluido"):
            self.connection.execute("UPDATE registro_voo SET status = 'CANCELADO'")
        self.assertEqual(905, self.scalar("SELECT horas_motor FROM aeronave WHERE id = ?", (aeronave_id,)))


if __name__ == "__main__":
    unittest.main(verbosity=2)
