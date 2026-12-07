package br.com.fatecaracatuba.hangar.data;

import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;

final class Access {
    private Access() {}

    static boolean hasProfile(SQLiteDatabase db, long id, String profile) {
        return DatabaseUtils.longForQuery(db,
                "SELECT count(*) FROM usuario WHERE id = ? AND ativo = 1 AND perfil = ?",
                new String[]{String.valueOf(id), profile}) == 1;
    }

    static boolean isMaster(SQLiteDatabase db, long id) {
        return hasProfile(db, id, "ADMINISTRADOR") && DatabaseUtils.longForQuery(db,
                "SELECT count(*) FROM administrador WHERE usuario_id = ? AND administrador_master = 1",
                new String[]{String.valueOf(id)}) == 1;
    }

    static boolean canManageMaintenance(SQLiteDatabase db, long id) {
        return hasProfile(db, id, "ADMINISTRADOR") || hasProfile(db, id, "MECANICO");
    }
}
