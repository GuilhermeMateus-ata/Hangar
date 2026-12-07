package br.com.fatecaracatuba.hangar.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Insets;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.EditText;

import br.com.fatecaracatuba.hangar.R;

abstract class HangarActivity extends Activity {
    @SuppressWarnings("deprecation")
    static void showInputDialog(AlertDialog dialog) {
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.show();
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            getWindow().setDecorFitsSystemWindows(false);
        }
    }

    @Override
    public void setContentView(int layoutResId) {
        super.setContentView(layoutResId);
        ViewGroup frame = findViewById(android.R.id.content);
        View screen = frame.getChildAt(0);
        int gap = getResources().getDimensionPixelSize(R.dimen.hangar_screen_top_gap);
        screen.setPaddingRelative(screen.getPaddingStart(), screen.getPaddingTop() + gap,
                screen.getPaddingEnd(), screen.getPaddingBottom());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) fitSystemInsets(frame);
    }

    @android.annotation.TargetApi(Build.VERSION_CODES.R)
    private void fitSystemInsets(View frame) {
        frame.setBackgroundColor(getColor(R.color.hangar_navy_dark));
        frame.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int keyboard = insets.getInsets(WindowInsets.Type.ime()).bottom;
            int bottom = Math.max(bars.bottom, keyboard);
            if (view.getPaddingLeft() != bars.left || view.getPaddingTop() != bars.top
                    || view.getPaddingRight() != bars.right || view.getPaddingBottom() != bottom) {
                view.setPadding(bars.left, bars.top, bars.right, bottom);
                if (keyboard > bars.bottom) revealInputBeforeDraw(view);
            }
            return insets;
        });
        frame.requestApplyInsets();
    }

    private void revealInputBeforeDraw(View frame) {
        frame.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                frame.getViewTreeObserver().removeOnPreDrawListener(this);
                View focused = getCurrentFocus();
                if (focused instanceof EditText) {
                    Rect area = new Rect();
                    focused.getFocusedRect(area);
                    focused.requestRectangleOnScreen(area, true);
                }
                return true;
            }
        });
    }
}
