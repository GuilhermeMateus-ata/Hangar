package br.com.fatecaracatuba.hangar.ui;

import android.app.Activity;
import android.content.Intent;
import android.database.sqlite.SQLiteException;

import java.util.UUID;

import br.com.fatecaracatuba.hangar.data.DatabaseHelper;
import br.com.fatecaracatuba.hangar.data.UserRepository;
import br.com.fatecaracatuba.hangar.model.LoginResult;

final class SessionNavigation {
    private static final String EXTRA_SESSION = "session";
    private static String session;
    private static LoginResult account;
    private static boolean awaitingMfa;

    private SessionNavigation() {}

    static void start(Activity source, LoginResult authenticated) {
        account = authenticated;
        awaitingMfa = authenticated.isMfaRequired();
        session = UUID.randomUUID().toString();
        if (awaitingMfa) {
            source.startActivity(new Intent(source, MfaActivity.class).putExtra(EXTRA_SESSION, session));
        } else {
            openDashboard(source);
        }
    }

    static void completeMfa(Activity source) {
        if (!isValid(source, true)) {
            returnToLogin(source);
            return;
        }
        awaitingMfa = false;
        openDashboard(source);
    }

    private static void openDashboard(Activity source) {
        source.startActivity(new Intent(source, DashboardActivity.class)
                .putExtra(EXTRA_SESSION, session)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    static Intent to(Activity source, Class<? extends Activity> destination) {
        return new Intent(source, destination)
                .putExtra(EXTRA_SESSION, source.getIntent().getStringExtra(EXTRA_SESSION));
    }

    static boolean isValid(Activity source, boolean pendingMfa) {
        if (!matches(source) || awaitingMfa != pendingMfa) return false;
        try {
            DatabaseHelper helper = DatabaseHelper.getInstance(source);
            return new UserRepository(helper).isSessionCurrent(account.getUserId(), account.getTokenVersion());
        } catch (SQLiteException exception) {
            return false;
        }
    }

    static void returnToLogin(Activity source) {
        if (matches(source)) {
            session = null;
            account = null;
            awaitingMfa = false;
        }
        source.startActivity(new Intent(source, LoginActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        source.finish();
    }

    static long userId(Activity activity) {
        return matches(activity) ? account.getUserId() : -1;
    }

    static String profile(Activity activity) {
        return matches(activity) ? account.getProfile() : "";
    }

    static String name(Activity activity) {
        return matches(activity) ? account.getName() : "";
    }

    private static boolean matches(Activity activity) {
        return session != null && session.equals(activity.getIntent().getStringExtra(EXTRA_SESSION));
    }
}
