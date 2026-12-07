package de.dlyt.yanndroid.dualwallpaper.ui.dialog;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.io.FileNotFoundException;

import de.dlyt.yanndroid.dualwallpaper.R;
import de.dlyt.yanndroid.dualwallpaper.ui.CenterCard;
import de.dlyt.yanndroid.dualwallpaper.ui.activity.MainActivity;
import de.dlyt.yanndroid.dualwallpaper.utils.BitmapUtil;
import de.dlyt.yanndroid.dualwallpaper.utils.DeviceUtil;
import de.dlyt.yanndroid.dualwallpaper.utils.WallpaperUtil;
import dev.oneuiproject.oneui.utils.DialogUtils;

public class WallpaperActionsDialog {

    public interface Callback {
        void onDone();

        void onDelete();
    }

    private final Context mContext;
    private final WallpaperUtil mWallpaperUtil;
    private final WallpaperUtil.WallpaperType mType;
    private final AlertDialog mDialog;
    private final Callback mCallback;

    public WallpaperActionsDialog(Context context, WallpaperUtil wallpaperUtil, WallpaperUtil.WallpaperType type, boolean deleteButton, Callback callback) {
        this.mContext = context;
        this.mWallpaperUtil = wallpaperUtil;
        this.mType = type;
        this.mCallback = callback;

        AlertDialog.Builder dialogBuilder = new AlertDialog.Builder(mContext)
                .setTitle(mContext.getString(R.string.dialog_type_name_separator,
                        type.home ? mContext.getString(R.string.home_screen) : mContext.getString(R.string.lock_screen),
                        type.light ? mContext.getString(R.string.theme_light) : mContext.getString(R.string.theme_dark)))
                .setNegativeButton(dev.oneuiproject.oneui.design.R.string.oui_common_cancel, null)
                .setItems(actionItems(), (dialog, which) -> {
                    // "Pick new image" and "Use current" were removed (owner 2026-12-07); items start at Plain color.
                    switch (which + 2) {
                        case 0:
                            actionPickNew();
                            break;
                        case 1:
                            actionUseCurrent();
                            break;
                        case 2:
                            actionPlainColor();
                            break;
                        case 3:
                            actionGradientColor();
                            break;
                        case 4:
                            actionSaveGradient();
                            break;
                    }
                });

        if (deleteButton) {
            dialogBuilder.setPositiveButton(R.string.dialog_delete, (dialog, which) -> mCallback.onDelete());
        }

        mDialog = dialogBuilder.create();
    }

    private int[] mSlotColors;

    private CharSequence[] actionItems() {
        mSlotColors = GradientPickerDialog.slotColors(mContext, mType.name(), mWallpaperUtil.getWallpaperTypePath(mType));
        CharSequence[] base = mContext.getResources().getTextArray(R.array.select_dialog_actions);
        if (mSlotColors == null) return base;
        CharSequence[] items = java.util.Arrays.copyOf(base, base.length + 1);
        items[base.length] = mContext.getString(R.string.dialog_save_gradient);
        return items;
    }

    private void actionSaveGradient() {
        if (mSlotColors == null) return;
        boolean added = GradientPickerDialog.addSaved(mContext, mSlotColors);
        if (added) CenterCard.show(mContext, 0, mSlotColors, mContext.getString(R.string.gradient_saved_toast), null);
        else CenterCard.show(mContext, CenterCard.ICON_INFO, mContext.getString(R.string.gradient_already_saved));
    }

    public void show() {
        mDialog.show();
        if (mDialog.getButton(DialogInterface.BUTTON_POSITIVE) != null) {
            DialogUtils.setDialogButtonTextColor(mDialog, AlertDialog.BUTTON_POSITIVE, mContext.getColor(dev.oneuiproject.oneui.design.R.color.oui_functional_red_color));
        }
    }

    private void actionUseCurrent() {
        mWallpaperUtil.saveFromCurrent(mType, new WallpaperUtil.SaveCallback() {
            @Override
            public void onSuccess(WallpaperUtil.WallpaperType type) {
                mCallback.onDone();
            }

            @Override
            public void onError(Exception e) {
                int errorMsg = R.string.error_saving_wallpaper;
                if (e instanceof SecurityException) {
                    DeviceUtil.requestStoragePermission((MainActivity) mContext);
                    errorMsg = R.string.error_storage_permission_not_granted;
                } else if (e instanceof FileNotFoundException) {
                    errorMsg = R.string.error_wallpaper_not_supported;
                }
                CenterCard.show(mContext, CenterCard.ICON_ERROR, mContext.getString(errorMsg));
            }
        });
    }

    private void actionPickNew() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        ((MainActivity) mContext).startActivityForResult(intent, MainActivity.PICKER_REQUEST_CODE + mType.index);
    }

    private void actionPlainColor() {
        int lastColor = Color.BLACK;
        Bitmap image = BitmapFactory.decodeFile(mWallpaperUtil.getWallpaperTypePath(mType));
        if (image != null) lastColor = image.getPixel(0, 0);

        new ColorPickerDialog(mContext, color -> mWallpaperUtil.saveFromBitmap(BitmapUtil.plainColor(DeviceUtil.getDisplaySize(mContext), color), mType, false, false, new WallpaperUtil.SaveCallback() {
            @Override
            public void onSuccess(WallpaperUtil.WallpaperType type) {
                mCallback.onDone();
            }

            @Override
            public void onError(Exception e) {
                CenterCard.show(mContext, CenterCard.ICON_ERROR, mContext.getString(R.string.error_saving_wallpaper));
            }
        }), lastColor).show();
    }

    private void actionGradientColor() {
        new GradientPickerDialog(mContext, colors -> mWallpaperUtil.saveFromBitmap(BitmapUtil.gradientColors(DeviceUtil.getDisplaySize(mContext), colors), mType, false, true, new WallpaperUtil.SaveCallback() {
            @Override
            public void onSuccess(WallpaperUtil.WallpaperType type) {
                GradientPickerDialog.rememberSlot(mContext, type.name(), colors);
                mCallback.onDone();
            }

            @Override
            public void onError(Exception e) {
                CenterCard.show(mContext, CenterCard.ICON_ERROR, mContext.getString(R.string.error_saving_wallpaper));
            }
        })).show();
    }
}
