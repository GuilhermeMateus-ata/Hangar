package br.com.fatecaracatuba.hangar.ui;

import android.os.Bundle;

abstract class SessionActivity extends HangarActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        checkSession();
    }

    @Override
    protected void onResume() {
        super.onResume();
        checkSession();
    }

    boolean requiresSession() {
        return true;
    }

    boolean requiresPendingMfa() {
        return false;
    }

    private void checkSession() {
        if (!isFinishing() && requiresSession() && !SessionNavigation.isValid(this, requiresPendingMfa())) {
            SessionNavigation.returnToLogin(this);
        }
    }
}
