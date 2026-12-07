package br.com.fatecaracatuba.hangar.data;

import android.content.Context;

import br.com.fatecaracatuba.hangar.BuildConfig;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DatabaseHelper extends SQLiteOpenHelper {
    public static final String DATABASE_NAME = "hangar_app.db";
    private static final int DATABASE_VERSION = 3;
    private static final String SCHEMA_ASSET = "001_initial_schema.sql";
    private static final String STATUS_GUARD_ASSET = "002_preservar_manutencao_aberta.sql";
    private static final String OPERATIONS_ASSET = "003_regras_operacionais.sql";
    private static final String DEMO_SEED_ASSET = "demo.sql";
    private static final String DEMO_LOGIN_ASSET = "demo_logins.sql";
    private static final Pattern TRIGGER_BLOCK_TOKEN = Pattern.compile("\\b(BEGIN|CASE|END)\\b");
    private static DatabaseHelper instance;

    private final Context context;

    public DatabaseHelper(Context context) {
        this(context, DATABASE_NAME);
    }

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) instance = new DatabaseHelper(context.getApplicationContext());
        return instance;
    }

    DatabaseHelper(Context context, String name) {
        super(context.getApplicationContext(), name, null, DATABASE_VERSION);
        this.context = context.getApplicationContext();
        setWriteAheadLoggingEnabled(true);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
        db.rawQuery("PRAGMA busy_timeout = 5000", null).close();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        executeAsset(db, SCHEMA_ASSET);
        executeAsset(db, STATUS_GUARD_ASSET);
        executeAsset(db, OPERATIONS_ASSET);
        if (BuildConfig.DEBUG) executeAsset(db, DEMO_SEED_ASSET);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 1 || newVersion > DATABASE_VERSION) {
            throw new IllegalStateException("Versão de banco sem migração: " + oldVersion + " → " + newVersion);
        }
        if (oldVersion < 2 && newVersion >= 2) executeAsset(db, STATUS_GUARD_ASSET);
        if (oldVersion < 3 && newVersion >= 3) executeAsset(db, OPERATIONS_ASSET);
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        if (BuildConfig.DEBUG && !db.isReadOnly()) {
            db.beginTransaction();
            try {
                executeAsset(db, DEMO_LOGIN_ASSET);
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
    }

    private void executeAsset(SQLiteDatabase db, String assetName) {
        try {
            String script = readAsset(assetName);
            for (String statement : splitSqlStatements(script)) {
                String normalized = statement.trim().toUpperCase(Locale.ROOT);
                if (normalized.isEmpty()
                        || normalized.startsWith("PRAGMA ")
                        || normalized.startsWith("BEGIN ")
                        || normalized.equals("BEGIN")
                        || normalized.equals("COMMIT")) {
                    continue;
                }
                db.execSQL(statement);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Nao foi possivel ler o SQL " + assetName, exception);
        }
    }

    private String readAsset(String assetName) throws IOException {
        StringBuilder content = new StringBuilder();
        try (InputStream stream = context.getAssets().open(assetName);
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                content.append(line).append('\n');
            }
        }
        return content.toString();
    }

    static List<String> splitSqlStatements(String script) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean singleQuote = false;
        boolean doubleQuote = false;
        boolean lineComment = false;
        boolean trigger = false;

        for (int index = 0; index < script.length(); index++) {
            char character = script.charAt(index);
            char next = index + 1 < script.length() ? script.charAt(index + 1) : '\0';

            if (lineComment) {
                if (character == '\n') {
                    lineComment = false;
                    current.append(character);
                }
                continue;
            }

            if (!singleQuote && !doubleQuote && character == '-' && next == '-') {
                lineComment = true;
                index++;
                continue;
            }

            if (character == '\'' && !doubleQuote) {
                current.append(character);
                if (singleQuote && next == '\'') {
                    current.append(next);
                    index++;
                } else {
                    singleQuote = !singleQuote;
                }
                continue;
            }

            if (character == '"' && !singleQuote) {
                doubleQuote = !doubleQuote;
                current.append(character);
                continue;
            }

            if (!singleQuote && !doubleQuote && character == ';') {
                String upper = current.toString().trim().toUpperCase(Locale.ROOT);
                if (!trigger && upper.startsWith("CREATE TRIGGER")) {
                    trigger = true;
                }
                if (!trigger || triggerBlockDepth(current.toString()) == 0) {
                    if (!upper.isEmpty()) {
                        statements.add(current.toString().trim());
                    }
                    current.setLength(0);
                    trigger = false;
                } else {
                    current.append(character);
                }
                continue;
            }

            current.append(character);
        }

        String remainder = current.toString().trim();
        if (!remainder.isEmpty()) {
            statements.add(remainder);
        }
        return statements;
    }

    private static int triggerBlockDepth(String sql) {
        int depth = 0;
        Matcher matcher = TRIGGER_BLOCK_TOKEN.matcher(sql.toUpperCase(Locale.ROOT));
        while (matcher.find()) {
            String token = matcher.group(1);
            if ("BEGIN".equals(token) || "CASE".equals(token)) {
                depth++;
            } else {
                depth--;
            }
        }
        return depth;
    }
}
