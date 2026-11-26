package com.nextai.camera.ui.common;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import com.nextai.camera.CupertinoUi;

/**
 * Shared edge-to-edge WindowInsets helper so full-screen dialogs sit cleanly
 * between system status bar, display cutout, and navigation bar on Android 15/16.
 */
public final class DialogInsetsHelper {

    private DialogInsetsHelper() {}

    public static void applySystemBarInsets(final Activity act, final Dialog dlg, final View root,
                                            final int barColor, final boolean lightBars) {
        final Window window = dlg.getWindow();
        configureWindowBars(window, barColor, lightBars);

        final int baseLeft = root.getPaddingLeft();
        final int baseTop = root.getPaddingTop();
        final int baseRight = root.getPaddingRight();
        final int baseBottom = root.getPaddingBottom();

        if (window != null && Build.VERSION.SDK_INT >= 20) {
            window.getDecorView().setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    int[] tb = extractVerticalInsets(insets);
                    root.setPadding(baseLeft, baseTop + tb[0], baseRight, baseBottom + tb[1]);
                    return insets;
                }
            });
        }

        root.post(new Runnable() {
            @Override
            public void run() {
                applyFallbackInsets(act, window, root, baseLeft, baseTop, baseRight, baseBottom);
            }
        });
    }

    private static void configureWindowBars(Window window, int barColor, boolean lightBars) {
        if (window == null) return;
        window.setBackgroundDrawable(new ColorDrawable(barColor));
        window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION
                | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        if (Build.VERSION.SDK_INT >= 23) {
            window.setStatusBarColor(barColor);
            window.setNavigationBarColor(barColor);
            int flags = lightBars ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0;
            if (Build.VERSION.SDK_INT >= 26 && lightBars) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            window.getDecorView().setSystemUiVisibility(flags);
        }
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private static int[] extractVerticalInsets(WindowInsets insets) {
        if (Build.VERSION.SDK_INT >= 30) {
            Insets sb = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            return new int[]{sb.top, sb.bottom};
        }
        return new int[]{insets.getSystemWindowInsetTop(), insets.getSystemWindowInsetBottom()};
    }

    private static void applyFallbackInsets(Activity act, Window window, View root,
                                            int baseLeft, int baseTop, int baseRight, int baseBottom) {
        if (window != null && Build.VERSION.SDK_INT >= 23) {
            WindowInsets rootInsets = window.getDecorView().getRootWindowInsets();
            if (rootInsets != null) {
                int[] tb = extractVerticalInsets(rootInsets);
                if (tb[0] > 0 || tb[1] > 0) {
                    root.setPadding(baseLeft, baseTop + tb[0], baseRight, baseBottom + tb[1]);
                    return;
                }
            }
        }
        int[] loc = new int[2];
        root.getLocationOnScreen(loc);
        int statusBarHeight = resolveStatusBarHeight(act);
        int extraTop = (loc[1] < statusBarHeight) ? (statusBarHeight - loc[1]) : 0;
        int screenH = act.getResources().getDisplayMetrics().heightPixels;
        int extraBottom = (root.getHeight() >= screenH - CupertinoUi.dp(act, 4f))
                ? CupertinoUi.dp(act, 24f) : 0;
        if (extraTop > 0 || extraBottom > 0) {
            root.setPadding(baseLeft, baseTop + extraTop, baseRight, baseBottom + extraBottom);
        }
    }

    private static int resolveStatusBarHeight(Activity act) {
        int resId = act.getResources().getIdentifier("status_bar_height", "dimen", "android");
        int height = resId > 0 ? act.getResources().getDimensionPixelSize(resId) : 0;
        return height > 0 ? height : CupertinoUi.dp(act, 28f);
    }
}
