/*
 * Copyright (C) 2023  Iddo Hoeve
 *
 * Squore is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.doubleyellow.scoreboard.util;

import android.content.Context;
import android.content.res.ColorStateList;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.EditText;
import android.graphics.drawable.Drawable;

import androidx.annotation.AttrRes;
import androidx.core.view.MenuItemCompat;
import androidx.annotation.DrawableRes;
import androidx.appcompat.content.res.AppCompatResources;

import com.doubleyellow.android.util.ColorUtil;
import com.doubleyellow.android.view.ViewUtil;
import com.doubleyellow.scoreboard.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Helper methods for GUI elements that are created from code, to give them the same Material Design 3 look
 * as the ones specified in layout files.
 */
public class MaterialUtil {
    protected static final String TAG = "SB." + MaterialUtil.class.getSimpleName();

    private MaterialUtil() {}

    /** Get the value of one of the Material color roles of the current theme, e.g. com.google.android.material.R.attr.colorSurface */
    public static int getColor(Context context, @AttrRes int iAttr) {
        return MaterialColors.getColor(context, iAttr, MaterialUtil.class.getSimpleName());
    }

    public static int dp2px(Context context, int iDp) {
        return Math.round(iDp * context.getResources().getDisplayMetrics().density);
    }

    //----------------------------------------------------
    // Buttons
    //----------------------------------------------------

    /** Give a button a specific (e.g. user selected) color while keeping its shape */
    public static void setButtonColor(Button button, int iColor) {
        if ( button instanceof MaterialButton ) {
            button.setBackgroundTintList(ColorStateList.valueOf(iColor));
        } else {
            ColorUtil.setBackground(button, iColor);
        }
        button.setTextColor(ColorUtil.getBlackOrWhiteFor(iColor));
    }

    //----------------------------------------------------
    // Text fields
    //----------------------------------------------------

    /**
     * Create the outlined container for a text field.
     * Use getContext() of the returned object to create the EditText: that ensures it gets the correct padding.
     */
    public static TextInputLayout createTextInputLayout(Context context, CharSequence sLabel) {
        TextInputLayout til = new TextInputLayout(context, null, com.google.android.material.R.attr.textInputOutlinedDenseStyle);
        if ( sLabel != null ) {
            til.setHint(sLabel.toString().trim());
        }
        return til;
    }

    /** Presents (or with null: removes) a message below a text field */
    public static void setFieldMessage(EditText txt, CharSequence sMessage) {
        ViewParent parent = txt.getParent();
        while ( parent instanceof View ) {
            if ( parent instanceof TextInputLayout ) {
                TextInputLayout til = (TextInputLayout) parent;
                til.setError(sMessage);
                til.setErrorEnabled(sMessage != null);
                return;
            }
            parent = parent.getParent();
        }
        txt.setHint(sMessage);
    }

    /** For small (numeric) fields that are too small to have their own label */
    public static void styleSmallField(EditText txt) {
        Context context = txt.getContext();
        txt.setBackgroundResource(R.drawable.m3_input_background);
        txt.setTextColor(getColor(context, com.google.android.material.R.attr.colorOnSurface));
        txt.setMinWidth(dp2px(context, 56));
        int iPadding = dp2px(context, 12);
        txt.setPadding(iPadding, iPadding, iPadding, iPadding);
    }

    //----------------------------------------------------
    // Dialogs
    //----------------------------------------------------

    /** Custom content of a dialog should line up with the title and message of the dialog */
    public static void setDialogContentPadding(View view) {
        Context context = view.getContext();
        if ( ViewUtil.isWearable(context) ) { return; }
        int iHorizontal = dp2px(context, 24);
        int iTop        = dp2px(context, 8);
        view.setPadding( Math.max(iHorizontal, view.getPaddingLeft ()), Math.max(iTop, view.getPaddingTop())
                       , Math.max(iHorizontal, view.getPaddingRight()), view.getPaddingBottom());
        if ( view instanceof ViewGroup ) {
            ((ViewGroup) view).setClipToPadding(false);
        }
    }

    //----------------------------------------------------
    // Icons and menu
    //----------------------------------------------------

    /** Most icons are white images, and not visible on a light background: give them a color of the theme. Returns null if there is no such icon */
    public static Drawable getTintedIcon(Context context, @DrawableRes int iIconId, @AttrRes int iColorAttr) {
        Drawable drawable = (iIconId == 0) ? null : AppCompatResources.getDrawable(context, iIconId);
        return tint(context, drawable, iColorAttr);
    }
    public static Drawable tint(Context context, Drawable drawable, @AttrRes int iColorAttr) {
        if ( drawable == null ) { return null; }
        drawable = drawable.mutate(); // do not influence other usages of the same image
        drawable.setTint(getColor(context, iColorAttr));
        return drawable;
    }

    /** Most icons are white images: ensure they are visible on a light action bar as well */
    public static int tintMenuIcons(Context context, Menu menu) {
        if ( menu == null ) { return 0; }

        ColorStateList csl = null;
        try {
            csl = ColorStateList.valueOf(getColor(context, com.google.android.material.R.attr.colorOnSurfaceVariant));
        } catch (Exception e) {
            Log.w(TAG, "com.google.android.material.R.attr.colorOnSurfaceVariant not found"); // should not happen anymore once fully migrated
            return 0;
        }

        int iReturn = 0;
        for (int i = 0; i < menu.size(); i++) {
            MenuItem item = menu.getItem(i);
            MenuItemCompat.setIconTintList(item, csl);
            iReturn++;
            if ( item.hasSubMenu() ) {
                iReturn += tintMenuIcons(context, item.getSubMenu());
            }
        }
        return iReturn;
    }
}
