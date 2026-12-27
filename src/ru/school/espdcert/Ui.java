package ru.school.espdcert;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Небольшие помощники для программного интерфейса в стиле Material 3. */
final class Ui {

    static final int BG = 0xFFF3F5FA;
    static final int CARD = 0xFFFFFFFF;
    static final int INPUT_BG = 0xFFF8FAFC;
    static final int TEXT = 0xFF111827;
    static final int MUTED = 0xFF6B7280;
    static final int BORDER = 0xFFE5E7EB;
    static final int PRIMARY = 0xFF2563EB;
    static final int PRIMARY_SOFT = 0xFFE8F0FE;
    static final int ON_PRIMARY = 0xFFFFFFFF;
    static final int GREEN = 0xFF15803D;
    static final int GREEN_SOFT = 0xFFDCFCE7;
    static final int RED = 0xFFB91C1C;
    static final int RED_SOFT = 0xFFFEE2E2;
    static final int NEUTRAL = 0xFF4B5563;
    static final int NEUTRAL_SOFT = 0xFFE5E7EB;

    private Ui() {
    }

    static int dp(Context c, float value) {
        return (int) (value * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static GradientDrawable rounded(Context c, int fill, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static GradientDrawable roundedStroke(Context c, int fill, float radiusDp,
                                          int strokeColor, float strokeDp) {
        GradientDrawable g = rounded(c, fill, radiusDp);
        g.setStroke(dp(c, strokeDp), strokeColor);
        return g;
    }

    static GradientDrawable topSheet(Context c) {
        float r = dp(c, 24);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    static Drawable pressable(Drawable content, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    static TextView text(Context c, String value, float sp, int color, boolean medium) {
        TextView v = new TextView(c);
        v.setText(value);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        v.setTextColor(color);
        v.setLineSpacing(0, 1.12f);
        if (medium) {
            v.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        return v;
    }

    static Button button(Context c, String label, boolean primary, boolean small) {
        Button b = new Button(c);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, small ? 13 : 15);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(primary ? ON_PRIMARY : PRIMARY);
        b.setBackground(pressable(
                rounded(c, primary ? PRIMARY : PRIMARY_SOFT, 12),
                primary ? 0x40FFFFFF : 0x332563EB));
        b.setBackgroundTintList(null);
        b.setStateListAnimator(null);
        b.setMinHeight(dp(c, small ? 40 : 48));
        b.setMinimumHeight(dp(c, small ? 40 : 48));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(c, 14), dp(c, small ? 8 : 12), dp(c, 14), dp(c, small ? 8 : 12));
        b.setGravity(Gravity.CENTER);
        return b;
    }

    static Button iconButton(Context c, String symbol, String description) {
        Button b = new Button(c);
        b.setText(symbol);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextColor(TEXT);
        b.setBackground(pressable(
                roundedStroke(c, CARD, 12, BORDER, 1),
                0x1F111827));
        b.setBackgroundTintList(null);
        b.setStateListAnimator(null);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(0, 0, 0, 0);
        b.setGravity(Gravity.CENTER);
        b.setContentDescription(description);
        return b;
    }

    static Button copyButton(Context c, String description) {
        Button b = new Button(c);
        b.setBackground(pressable(
                rounded(c, PRIMARY_SOFT, 10),
                0x332563EB));
        b.setBackgroundTintList(null);
        b.setStateListAnimator(null);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8));
        Drawable icon = copyIcon(c, PRIMARY, PRIMARY_SOFT);
        b.setCompoundDrawablesWithIntrinsicBounds(icon, null, null, null);
        b.setContentDescription(description);
        return b;
    }

    static Drawable copyIcon(final Context c, final int color, final int fillColor) {
        final float d = c.getResources().getDisplayMetrics().density;
        return new Drawable() {
            private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);

            {
                stroke.setColor(color);
                stroke.setStyle(Paint.Style.STROKE);
                stroke.setStrokeWidth(1.6f * d);
                stroke.setStrokeJoin(Paint.Join.ROUND);
                stroke.setStrokeCap(Paint.Cap.ROUND);
                fill.setColor(fillColor);
                fill.setStyle(Paint.Style.FILL);
            }

            @Override
            public int getIntrinsicWidth() {
                return dp(c, 20);
            }

            @Override
            public int getIntrinsicHeight() {
                return dp(c, 20);
            }

            @Override
            public void draw(Canvas canvas) {
                Rect b = getBounds();
                float w = b.width();
                float h = b.height();
                float r = 2.2f * d;
                RectF back = new RectF(b.left + w * 0.10f, b.top + h * 0.10f,
                        b.left + w * 0.68f, b.top + h * 0.68f);
                canvas.drawRoundRect(back, r, r, stroke);
                RectF front = new RectF(b.left + w * 0.32f, b.top + h * 0.32f,
                        b.left + w * 0.90f, b.top + h * 0.90f);
                canvas.drawRoundRect(front, r, r, fill);
                canvas.drawRoundRect(front, r, r, stroke);
            }

            @Override
            public void setAlpha(int alpha) {
                stroke.setAlpha(alpha);
            }

            @Override
            public void setColorFilter(ColorFilter colorFilter) {
                stroke.setColorFilter(colorFilter);
            }

            @Override
            public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        };
    }

    static EditText input(Context c, String hint, int inputType) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setInputType(inputType);
        e.setSingleLine(true);
        e.setBackground(roundedStroke(c, INPUT_BG, 12, BORDER, 1));
        e.setBackgroundTintList(null);
        e.setPadding(dp(c, 12), dp(c, 11), dp(c, 12), dp(c, 11));
        return e;
    }

    static LinearLayout card(Context c) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        card.setBackground(roundedStroke(c, CARD, 18, BORDER, 1));
        card.setElevation(dp(c, 1));
        return card;
    }

    static TextView badge(Context c) {
        TextView tv = new TextView(c);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tv.setPadding(dp(c, 10), dp(c, 4), dp(c, 10), dp(c, 4));
        tv.setGravity(Gravity.CENTER);
        return tv;
    }

    static void setBadge(TextView tv, String value, int bg, int fg) {
        tv.setText(value);
        tv.setTextColor(fg);
        tv.setBackground(rounded(tv.getContext(), bg, 100));
    }

    static void setBadgeState(TextView tv, String value, boolean positive, boolean neutral) {
        if (positive) {
            setBadge(tv, value, GREEN_SOFT, GREEN);
        } else if (neutral) {
            setBadge(tv, value, NEUTRAL_SOFT, NEUTRAL);
        } else {
            setBadge(tv, value, RED_SOFT, RED);
        }
    }

    static LinearLayout.LayoutParams lp(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    static LinearLayout.LayoutParams lpWeight(float weight) {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
    }

    static LinearLayout.LayoutParams lpWeight(float weight, int height) {
        return new LinearLayout.LayoutParams(0, height, weight);
    }

    static void margin(View v, int l, int t, int r, int b) {
        ViewGroup.LayoutParams raw = v.getLayoutParams();
        if (!(raw instanceof LinearLayout.LayoutParams)) {
            raw = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) raw;
        Context c = v.getContext();
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        v.setLayoutParams(p);
    }

    static void addCard(LinearLayout parent, View v, int topDp) {
        Context c = parent.getContext();
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, dp(c, topDp), 0, 0);
        parent.addView(v, p);
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 1));
        p.setMargins(0, dp(c, 12), 0, dp(c, 12));
        v.setLayoutParams(p);
        return v;
    }

    static void copy(Context c, String label, String value, String toast) {
        try {
            ClipboardManager cm = (ClipboardManager) c.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(label, value));
                Toast.makeText(c, toast, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(c, "Не удалось скопировать", Toast.LENGTH_SHORT).show();
        }
    }
}
