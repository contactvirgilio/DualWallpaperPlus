package de.dlyt.yanndroid.dualwallpaper.ui.dialog;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import de.dlyt.yanndroid.dualwallpaper.R;
import de.dlyt.yanndroid.dualwallpaper.utils.BitmapUtil;

public class GradientPickerDialog {

    public interface Callback {
        /** 2 or 3 colours, top to bottom. */
        void onDone(int[] colors);
    }

    private static final String PREFS = "gradients";
    private static final String KEY_SAVED = "saved";
    private static final String KEY_COUNT = "count";
    private static final int MAX_SAVED = 40;

    private final Context mContext;
    private final Callback mCallback;
    private final AlertDialog mDialog;
    private final SharedPreferences mPrefs;
    private final Random mRandom = new Random();

    private final ImageView mPreviewImage;
    private final AppCompatImageView mStartPick;
    private final AppCompatImageView mMiddlePick;
    private final AppCompatImageView mEndPick;
    private final LinearLayout mSavedRow;
    private final TextView mSavedEmpty;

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
        fillSaved();

        this.mDialog = new AlertDialog.Builder(mContext)
                .setTitle(R.string.dialog_gradient_color)
                .setView(content)
                .setNegativeButton(dev.oneuiproject.oneui.design.R.string.oui_common_cancel, null)
                .setPositiveButton(dev.oneuiproject.oneui.design.R.string.oui_common_done, (dialog, which) -> mCallback.onDone(currentColors()))
                .create();
    }

    public void show() {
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
        mMiddlePick.setVisibility(mThree ? View.VISIBLE : View.GONE);
        int[] colors = currentColors();
        new Thread(() -> {
            Bitmap preview = BitmapUtil.gradientColors(new Point(300, 500), colors);
            mPreviewImage.post(() -> {
                mPreviewImage.setImageBitmap(preview);
                mStartPick.setImageDrawable(getPickIcon(mStartColor));
                mMiddlePick.setImageDrawable(getPickIcon(mMiddleColor));
                mEndPick.setImageDrawable(getPickIcon(mEndColor));
            });
        }).start();
    }

    private GradientDrawable getPickIcon(int color) {
        GradientDrawable drawable = (GradientDrawable) mContext.getDrawable(dev.oneuiproject.oneui.design.R.drawable.oui_preference_color_picker_preview).mutate();
        drawable.setColor(color);
        return drawable;
    }

    // ---- saved combinations: "c1,c2[,c3];c1,c2[,c3];..." newest first

    private List<int[]> loadSaved() {
        List<int[]> list = new ArrayList<>();
        String raw = mPrefs.getString(KEY_SAVED, "");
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
        StringBuilder sb = new StringBuilder();
        for (int[] colors : list) {
            if (sb.length() > 0) sb.append(';');
            for (int i = 0; i < colors.length; i++) {
                if (i > 0) sb.append(',');
                sb.append(colors[i]);
            }
        }
        mPrefs.edit().putString(KEY_SAVED, sb.toString()).apply();
    }

    private void saveCurrent() {
        int[] colors = currentColors();
        List<int[]> list = loadSaved();
        for (int[] c : list) {
            if (Arrays.equals(c, colors)) {
                Toast.makeText(mContext, R.string.gradient_already_saved, Toast.LENGTH_SHORT).show();
                return;
            }
        }
        list.add(0, colors);
        while (list.size() > MAX_SAVED) list.remove(list.size() - 1);
        storeSaved(list);
        fillSaved();
        Toast.makeText(mContext, R.string.gradient_saved_toast, Toast.LENGTH_SHORT).show();
    }

    private void fillSaved() {
        mSavedRow.removeAllViews();
        List<int[]> list = loadSaved();
        mSavedEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        float density = mContext.getResources().getDisplayMetrics().density;
        for (int[] colors : list) {
            View thumb = new View(mContext);
            GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors);
            bg.setCornerRadius(8 * density);
            thumb.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (36 * density), (int) (60 * density));
            lp.setMarginEnd((int) (8 * density));
            thumb.setLayoutParams(lp);
            thumb.setOnClickListener(v -> load(colors));
            thumb.setOnLongClickListener(v -> {
                List<int[]> current = loadSaved();
                for (int i = 0; i < current.size(); i++) {
                    if (Arrays.equals(current.get(i), colors)) {
                        current.remove(i);
                        break;
                    }
                }
                storeSaved(current);
                fillSaved();
                Toast.makeText(mContext, R.string.gradient_deleted_toast, Toast.LENGTH_SHORT).show();
                return true;
            });
            mSavedRow.addView(thumb);
        }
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
