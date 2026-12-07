package de.dlyt.yanndroid.dualwallpaper.ui.dialog;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.TransitionDrawable;
import android.transition.TransitionManager;
import android.view.animation.DecelerateInterpolator;
import android.graphics.Color;
import android.graphics.Point;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatImageView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import de.dlyt.yanndroid.dualwallpaper.R;
import de.dlyt.yanndroid.dualwallpaper.ui.CenterCard;
import de.dlyt.yanndroid.dualwallpaper.utils.BitmapUtil;

public class GradientPickerDialog {

    public interface Callback {
        /** 2 or 3 colours, top to bottom. */
        void onDone(int[] colors);
    }

    private static final String PREFS = "gradients";
    private static final String KEY_SAVED = "saved";
    private static final String KEY_COUNT = "count";
    private static final int MAX_SAVED = 200;
    public static final int EXPORT_CODE = 6001;
    public static final int IMPORT_CODE = 6002;
    private static final String FILE_HEADER = "# DualWallpaper gradients v1";

    /** The dialog on screen, so an import can refresh its Saved row. */
    private static GradientPickerDialog sOpen;

    private final Context mContext;
    private final Callback mCallback;
    private final AlertDialog mDialog;
    private final SharedPreferences mPrefs;
    private final Random mRandom = new Random();

    /** Built-in gradients, lighter first, then deeper. Top colour first. */
    private static final String[] PRESET_NAMES = {
            "Sorbet", "Matcha", "Arctic", "Blush", "Coral reef", "Sunrise", "Cotton candy", "Seafoam",
            "Lime pop", "Mango", "Ultraviolet",
            "Aqua splash", "Forest", "Midnight", "Cherry cola", "Lagoon", "Nebula", "Golden hour", "Moonlight"
    };
    private static final List<int[]> PRESETS = Arrays.asList(
            new int[]{0xFFFF9A9E, 0xFFFAD0C4},
            new int[]{0xFFDCE35B, 0xFF45B649},
            new int[]{0xFFE0EAFC, 0xFFA9C5FF},
            new int[]{0xFFEECDA3, 0xFFEF629F},
            new int[]{0xFFFF7E5F, 0xFFFEB47B, 0xFF86E3CE},
            new int[]{0xFFFF5F6D, 0xFFFFC371, 0xFFFFF1A8},
            new int[]{0xFFFBC2EB, 0xFFE6DEFF, 0xFFA6C1EE},
            new int[]{0xFFE0FFF4, 0xFF9BE7D8, 0xFF4FB3BF},
            new int[]{0xFFE1EB4F, 0xFFD9FF64},
            new int[]{0xFFF2FF6F, 0xFFFFB17D},
            new int[]{0xFF1A1A1A, 0xFF4300A8},
            new int[]{0xFF13547A, 0xFF80D0C7},
            new int[]{0xFF0B3D2E, 0xFF6BBF59},
            new int[]{0xFF000428, 0xFF004E92},
            new int[]{0xFF2B0A12, 0xFFC0392B},
            new int[]{0xFF43CEA2, 0xFF185A9D, 0xFF0B2A4A},
            new int[]{0xFF0F0C29, 0xFF6A3093, 0xFFF06292},
            new int[]{0xFFFFE259, 0xFFFF7043, 0xFF5D1A3A},
            new int[]{0xFF0F2027, 0xFF203A43, 0xFF2C5364}
    );

    private final ImageView mPreviewImage;
    private final AppCompatImageView mStartPick;
    private final AppCompatImageView mMiddlePick;
    private final AppCompatImageView mEndPick;
    private final LinearLayout mSavedRow;
    private final TextView mSavedEmpty;
    private final TextView mTextHint;

    private int mStartColor;
    private int mMiddleColor;
    private int mEndColor;
    private boolean mThree;
    private RadioGroup mCount;

    public GradientPickerDialog(Context context, Callback callback) {
        this.mContext = context;
        this.mCallback = callback;
        mPrefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        mThree = mPrefs.getInt(KEY_COUNT, 3) == 3;
        randomColors();

        LinearLayout content = (LinearLayout) LayoutInflater.from(this.mContext).inflate(R.layout.dialog_gradient_picker, (ViewGroup) null);
        mPreviewImage = content.findViewById(R.id.gradient_preview);
        mStartPick = content.findViewById(R.id.gradient_start_pick);
        mMiddlePick = content.findViewById(R.id.gradient_middle_pick);
        mEndPick = content.findViewById(R.id.gradient_end_pick);
        mSavedRow = content.findViewById(R.id.gradient_saved_row);
        mSavedEmpty = content.findViewById(R.id.gradient_saved_empty);
        mTextHint = content.findViewById(R.id.gradient_text_hint);
        fillThumbs(content.findViewById(R.id.gradient_presets_row), PRESETS, PRESET_NAMES);

        mStartPick.setOnClickListener(v -> new ColorPickerDialog(mContext, color -> {
            mStartColor = color;
            updatePreview();
        }, mStartColor).show());
        mMiddlePick.setOnClickListener(v -> new ColorPickerDialog(mContext, color -> {
            mMiddleColor = color;
            updatePreview();
        }, mMiddleColor).show());
        mEndPick.setOnClickListener(v -> new ColorPickerDialog(mContext, color -> {
            mEndColor = color;
            updatePreview();
        }, mEndColor).show());
        content.findViewById(R.id.gradient_random).setOnClickListener(v -> {
            randomColors();
            updatePreview();
        });

        mCount = content.findViewById(R.id.gradient_count);
        mCount.check(mThree ? R.id.gradient_three : R.id.gradient_two);
        mCount.setOnCheckedChangeListener((group, id) -> {
            mThree = id == R.id.gradient_three;
            mPrefs.edit().putInt(KEY_COUNT, mThree ? 3 : 2).apply();
            updatePreview();
        });

        content.findViewById(R.id.gradient_save).setOnClickListener(v -> saveCurrent());
        content.findViewById(R.id.gradient_more).setOnClickListener(this::showMoreMenu);
        fillSaved();

        this.mDialog = new AlertDialog.Builder(mContext)
                .setTitle(R.string.dialog_gradient_color)
                .setView(content)
                .setNegativeButton(dev.oneuiproject.oneui.design.R.string.oui_common_cancel, null)
                .setPositiveButton(dev.oneuiproject.oneui.design.R.string.oui_common_done, (dialog, which) -> mCallback.onDone(currentColors()))
                .create();
    }

    /** Root of the gradient dialog on screen, for center cards; null if none is open. */
    public static ViewGroup openRoot() {
        if (sOpen == null || !sOpen.mDialog.isShowing() || sOpen.mDialog.getWindow() == null) return null;
        return (ViewGroup) sOpen.mDialog.getWindow().getDecorView();
    }

    public void show() {
        sOpen = this;
        mDialog.setOnDismissListener(d -> {
            if (sOpen == this) sOpen = null;
        });
        mDialog.show();
        updatePreview();
    }

    private int[] currentColors() {
        return mThree ? new int[]{mStartColor, mMiddleColor, mEndColor} : new int[]{mStartColor, mEndColor};
    }

    /** Half the time fully random colours, half the time colours that sit near each other on the wheel. */
    private void randomColors() {
        if (mRandom.nextBoolean()) {
            mStartColor = fullyRandom();
            mMiddleColor = fullyRandom();
            mEndColor = fullyRandom();
        } else {
            float hue = mRandom.nextFloat() * 360f;
            float step = (25 + mRandom.nextInt(45)) * (mRandom.nextBoolean() ? 1 : -1);
            mStartColor = matching(hue);
            mMiddleColor = matching(hue + step);
            mEndColor = matching(hue + step * 2);
        }
    }

    private int fullyRandom() {
        return Color.rgb(mRandom.nextInt(256), mRandom.nextInt(256), mRandom.nextInt(256));
    }

    private int matching(float hue) {
        float h = ((hue % 360f) + 360f) % 360f;
        return Color.HSVToColor(new float[]{h, 0.45f + mRandom.nextFloat() * 0.45f, 0.35f + mRandom.nextFloat() * 0.6f});
    }

    private void updatePreview() {
        int wanted = mThree ? View.VISIBLE : View.GONE;
        if (mMiddlePick.getVisibility() != wanted) {
            TransitionManager.beginDelayedTransition((ViewGroup) mMiddlePick.getParent());
            mMiddlePick.setVisibility(wanted);
        }
        int[] colors = currentColors();
        mTextHint.setText(supportsDarkText(colors) ? R.string.gradient_hint_black : R.string.gradient_hint_white);
        new Thread(() -> {
            Bitmap preview = BitmapUtil.gradientColors(new Point(300, 500), colors);
            mPreviewImage.post(() -> {
                crossfade(mPreviewImage, preview);
                mStartPick.setImageDrawable(getPickIcon(mStartColor));
                mMiddlePick.setImageDrawable(getPickIcon(mMiddleColor));
                mEndPick.setImageDrawable(getPickIcon(mEndColor));
            });
        }).start();
    }

    /** Fades from the current image to the new one. */
    public static void crossfade(ImageView view, Bitmap bitmap) {
        Drawable old = view.getDrawable();
        Drawable fresh = new BitmapDrawable(view.getResources(), bitmap);
        if (old == null || old.getIntrinsicWidth() <= 0) {
            view.setImageDrawable(fresh);
            view.setAlpha(0f);
            view.animate().alpha(1f).setDuration(220).start();
            return;
        }
        if (old instanceof TransitionDrawable) old = ((TransitionDrawable) old).getDrawable(1);
        TransitionDrawable t = new TransitionDrawable(new Drawable[]{old, fresh});
        t.setCrossFadeEnabled(true);
        view.setImageDrawable(t);
        t.startTransition(220);
    }

    private GradientDrawable getPickIcon(int color) {
        GradientDrawable drawable = (GradientDrawable) mContext.getDrawable(dev.oneuiproject.oneui.design.R.drawable.oui_preference_color_picker_preview).mutate();
        drawable.setColor(color);
        return drawable;
    }

    // ---- saved combinations: "c1,c2[,c3];c1,c2[,c3];..." newest first

    private List<int[]> loadSaved() {
        return loadSaved(mPrefs);
    }

    private static List<int[]> loadSaved(SharedPreferences prefs) {
        List<int[]> list = new ArrayList<>();
        String raw = prefs.getString(KEY_SAVED, "");
        if (raw.isEmpty()) return list;
        for (String entry : raw.split(";")) {
            String[] parts = entry.split(",");
            if (parts.length < 2) continue;
            try {
                int[] colors = new int[parts.length];
                for (int i = 0; i < parts.length; i++) colors[i] = Integer.parseInt(parts[i]);
                list.add(colors);
            } catch (NumberFormatException ignored) {
            }
        }
        return list;
    }

    private void storeSaved(List<int[]> list) {
        storeSaved(mPrefs, list);
    }

    private static void storeSaved(SharedPreferences prefs, List<int[]> list) {
        StringBuilder sb = new StringBuilder();
        for (int[] colors : list) {
            if (sb.length() > 0) sb.append(';');
            for (int i = 0; i < colors.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(colors[i]);
            }
        }
        prefs.edit().putString(KEY_SAVED, sb.toString()).apply();
    }

    private static String join(int[] colors) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < colors.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(colors[i]);
        }
        return sb.toString();
    }

    private static int[] split(String raw) {
        if (raw == null || raw.isEmpty()) return null;
        String[] parts = raw.split(",");
        if (parts.length < 2) return null;
        try {
            int[] colors = new int[parts.length];
            for (int i = 0; i < parts.length; i++) colors[i] = Integer.parseInt(parts[i]);
            return colors;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ---- export / import (a plain text file the user keeps, e.g. across reinstalls)

    private void showMoreMenu(View anchor) {
        if (!(mContext instanceof Activity)) return;
        Activity activity = (Activity) mContext;
        androidx.appcompat.widget.PopupMenu menu = new androidx.appcompat.widget.PopupMenu(mContext, anchor);
        menu.getMenu().add(0, 1, 0, R.string.gradient_export);
        menu.getMenu().add(0, 2, 1, R.string.gradient_import);
        menu.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TITLE, "dualwallpaper-gradients.txt");
                activity.startActivityForResult(i, EXPORT_CODE);
            } else {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("*/*");
                activity.startActivityForResult(i, IMPORT_CODE);
            }
            return true;
        });
        menu.show();
    }

    /** Writes all saved gradients, one per line as #RRGGBB,#RRGGBB[,#RRGGBB]. Returns how many. */
    public static int exportTo(Context context, Uri uri) throws IOException {
        List<int[]> list = loadSaved(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE));
        StringBuilder sb = new StringBuilder(FILE_HEADER).append('\n');
        for (int[] colors : list) {
            for (int i = 0; i < colors.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(String.format(Locale.ROOT, "#%06X", colors[i] & 0xFFFFFF));
            }
            sb.append('\n');
        }
        try (OutputStream out = context.getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException("no stream");
            out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
        }
        return list.size();
    }

    /** Adds the gradients from an exported file. Returns {added, alreadySaved}. */
    public static int[] importFrom(Context context, Uri uri) throws IOException {
        List<int[]> found = new ArrayList<>();
        try (InputStream in = context.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("no stream");
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("# ")) continue;
                String[] parts = line.split(",");
                if (parts.length < 2 || parts.length > 3) continue;
                try {
                    int[] colors = new int[parts.length];
                    for (int i = 0; i < parts.length; i++) colors[i] = Color.parseColor(parts[i].trim()) | 0xFF000000;
                    found.add(colors);
                } catch (IllegalArgumentException ignored) {
                }
            }
        }
        if (found.isEmpty()) throw new IOException("no gradients");
        Collections.reverse(found); // addSaved puts each at the front, so keep the file's order
        int added = 0;
        for (int[] colors : found) if (addSaved(context, colors)) added++;
        if (sOpen != null) sOpen.fillSaved();
        return new int[]{added, found.size() - added};
    }

    /** Adds a combination to Saved. Returns false if it was already there. */
    public static boolean addSaved(Context context, int[] colors) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        List<int[]> list = loadSaved(prefs);
        for (int[] c : list) if (Arrays.equals(c, colors)) return false;
        list.add(0, colors);
        while (list.size() > MAX_SAVED) list.remove(list.size() - 1);
        storeSaved(prefs, list);
        return true;
    }

    // ---- which colours a wallpaper slot was made from

    /** Called when a gradient is applied to a slot. */
    public static void rememberSlot(Context context, String slot, int[] colors) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("slot_" + slot, join(colors)).apply();
    }

    /** Called when anything else replaces or deletes the slot. */
    public static void forgetSlot(Context context, String slot) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("slot_" + slot).apply();
    }

    /**
     * The gradient colours of a slot, or null if it isn't a gradient. Uses the recorded colours, or for
     * gradients made before they were recorded, reads them back from the image.
     */
    public static int[] slotColors(Context context, String slot, String path) {
        int[] known = split(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("slot_" + slot, null));
        return known != null ? known : sampleGradient(path);
    }

    private static int[] sampleGradient(String path) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 8;
        Bitmap b = BitmapFactory.decodeFile(path, o);
        if (b == null || b.getWidth() < 4 || b.getHeight() < 4) return null;
        int w = b.getWidth(), h = b.getHeight();
        // A top-to-bottom gradient has the same colour across every row.
        int[] rows = {0, h / 4, h / 2, h * 3 / 4, h - 1};
        for (int y : rows) {
            int c = b.getPixel(w / 2, y);
            if (diff(c, b.getPixel(w / 10, y)) > 12 || diff(c, b.getPixel(w * 9 / 10, y)) > 12) return null;
        }
        int top = b.getPixel(w / 2, 0), mid = b.getPixel(w / 2, h / 2), bottom = b.getPixel(w / 2, h - 1);
        if (diff(top, bottom) < 24 && diff(top, mid) < 24) return null; // plain colour
        int avg = Color.rgb((Color.red(top) + Color.red(bottom)) / 2, (Color.green(top) + Color.green(bottom)) / 2, (Color.blue(top) + Color.blue(bottom)) / 2);
        if (diff(mid, avg) <= 18) return new int[]{top | 0xFF000000, bottom | 0xFF000000};
        return new int[]{top | 0xFF000000, mid | 0xFF000000, bottom | 0xFF000000};
    }

    private static int diff(int a, int b) {
        return Math.max(Math.abs(Color.red(a) - Color.red(b)), Math.max(Math.abs(Color.green(a) - Color.green(b)), Math.abs(Color.blue(a) - Color.blue(b))));
    }

    private void saveCurrent() {
        if (!addSaved(mContext, currentColors())) {
            CenterCard.show(mContext, CenterCard.ICON_INFO, mContext.getString(R.string.gradient_already_saved));
            return;
        }
        fillSaved();
        View first = mSavedRow.getChildAt(0);
        if (first != null) {
            first.setAlpha(0f);
            first.setScaleX(0.6f);
            first.setScaleY(0.6f);
            first.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
        CenterCard.show(mContext, 0, currentColors(), mContext.getString(R.string.gradient_saved_toast), null);
    }

    private void fillSaved() {
        mSavedRow.removeAllViews();
        List<int[]> list = loadSaved();
        mSavedEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        fillThumbs(mSavedRow, list, null);
    }

    /** names != null: built-in presets (named, not deletable); null: saved ones (long press deletes). */
    private void fillThumbs(LinearLayout row, List<int[]> list, String[] names) {
        boolean deletable = names == null;
        row.removeAllViews();
        float density = mContext.getResources().getDisplayMetrics().density;
        for (int idx = 0; idx < list.size(); idx++) {
            int[] colors = list.get(idx);
            final int position = idx;
            View thumb = new View(mContext);
            GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors);
            bg.setCornerRadius(8 * density);
            thumb.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (36 * density), (int) (60 * density));
            lp.setMarginEnd((int) (8 * density));
            thumb.setLayoutParams(lp);
            if (names != null) {
                thumb.setContentDescription(names[position]);
                thumb.setOnClickListener(v -> {
                    load(colors);
                    CenterCard.show(mContext, 0, colors, names[position],
                            mContext.getString(R.string.gradient_preset_position, position + 1, list.size()));
                });
            } else {
                thumb.setOnClickListener(v -> load(colors));
            }
            if (deletable) thumb.setOnLongClickListener(v -> {
                List<int[]> current = loadSaved();
                for (int i = 0; i < current.size(); i++) {
                    if (Arrays.equals(current.get(i), colors)) {
                        current.remove(i);
                        break;
                    }
                }
                storeSaved(current);
                fillSaved();
                CenterCard.show(mContext, CenterCard.ICON_DELETE, mContext.getString(R.string.gradient_deleted_toast));
                return true;
            });
            row.addView(thumb);
        }
    }

    // ---- Android's dark text test (WallpaperColors): mean brightness over 70% and under 5% dark pixels

    public static boolean supportsDarkText(int[] colors) {
        int samples = 200, dark = 0;
        double sum = 0;
        for (int i = 0; i < samples; i++) {
            double t = (double) i / (samples - 1) * (colors.length - 1);
            int k = Math.min((int) t, colors.length - 2);
            double f = t - k;
            int a = colors[k], b = colors[k + 1];
            double l = luminance(mix(Color.red(a), Color.red(b), f), mix(Color.green(a), Color.green(b), f), mix(Color.blue(a), Color.blue(b), f));
            sum += l;
            if (l < 0.225) dark++; // contrast with black under 5.5:1
        }
        return sum / samples > 0.70 && dark < samples * 0.05;
    }

    private static double mix(int a, int b, double f) {
        return a + (b - a) * f;
    }

    private static double luminance(double r, double g, double b) {
        return 0.2126 * linear(r) + 0.7152 * linear(g) + 0.0722 * linear(b);
    }

    private static double linear(double c) {
        c /= 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private void load(int[] colors) {
        mStartColor = colors[0];
        mEndColor = colors[colors.length - 1];
        boolean three = colors.length >= 3;
        if (three) mMiddleColor = colors[1];
        if (three != mThree) {
            // the radio listener sets mThree and refreshes the preview
            mCount.check(three ? R.id.gradient_three : R.id.gradient_two);
            return;
        }
        updatePreview();
    }
}
