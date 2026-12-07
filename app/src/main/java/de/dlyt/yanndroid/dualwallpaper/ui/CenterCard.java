package de.dlyt.yanndroid.dualwallpaper.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import de.dlyt.yanndroid.dualwallpaper.R;
import de.dlyt.yanndroid.dualwallpaper.ui.dialog.GradientPickerDialog;

/**
 * Short status message as one dark card in the middle of the screen (the Lemuroid Plus center card),
 * instead of Android's toast pill. Shown over an open gradient dialog if there is one. A new card
 * replaces the current one, so they never stack. Plain views, no window or handler kept around.
 */
public final class CenterCard {
    public static final int ICON_CHECK = R.drawable.ic_card_check;
    public static final int ICON_INFO = R.drawable.ic_card_info;
    public static final int ICON_DELETE = R.drawable.ic_card_delete;
    public static final int ICON_ERROR = R.drawable.ic_card_error;

    private static final int SHOW_MS = 1200;

    private CenterCard() {
    }

    public static void show(Context context, int icon, CharSequence title) {
        show(context, icon, null, title, null);
    }

    public static void show(Context context, int icon, int[] swatch, CharSequence title, CharSequence subtitle) {
        ViewGroup root = GradientPickerDialog.openRoot();
        if (root == null && context instanceof Activity) {
            root = (ViewGroup) ((Activity) context).getWindow().getDecorView();
        }
        if (root == null) return;
        Context c = root.getContext();

        View old = (View) root.getTag(R.id.center_card);
        if (old != null) {
            old.animate().cancel();
            root.removeView(old);
        }

        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(c, 22), dp(c, 16), dp(c, 22), dp(c, 16));
        card.setMinimumWidth(dp(c, 140));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xC7000000); // 78% black
        bg.setCornerRadius(dp(c, 20));
        card.setBackground(bg);
        card.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);

        if (swatch != null) {
            View sw = new View(c);
            GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, swatch);
            g.setCornerRadius(dp(c, 4));
            sw.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 18), dp(c, 30));
            lp.bottomMargin = dp(c, 8);
            card.addView(sw, lp);
        } else if (icon != 0) {
            ImageView iv = new ImageView(c);
            iv.setImageResource(icon);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 28), dp(c, 28));
            lp.bottomMargin = dp(c, 8);
            card.addView(iv, lp);
        }

        TextView t = new TextView(c);
        t.setText(title);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        t.setGravity(Gravity.CENTER);
        card.addView(t);
        if (subtitle != null) {
            TextView s = new TextView(c);
            s.setText(subtitle);
            s.setTextColor(0xFFBBBBBB);
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            s.setGravity(Gravity.CENTER);
            card.addView(s);
        }

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.leftMargin = lp.rightMargin = dp(c, 32);
        root.addView(card, lp);
        root.setTag(R.id.center_card, card);

        final ViewGroup host = root;
        card.setAlpha(0f);
        card.setScaleX(0.92f);
        card.setScaleY(0.92f);
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(() -> card.animate().alpha(0f).setStartDelay(SHOW_MS).setDuration(220)
                        .withEndAction(() -> {
                            host.removeView(card);
                            if (host.getTag(R.id.center_card) == card) host.setTag(R.id.center_card, null);
                        }).start())
                .start();
    }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
}
