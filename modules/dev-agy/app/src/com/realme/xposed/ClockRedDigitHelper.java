package com.realme.xposed;

import android.graphics.ColorFilter;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.ImageSpan;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.callbacks.XCallback;
import com.realme.xposed.common.ReflectCache;
import java.util.function.BooleanSupplier;

/** Shared OnePlus Red (#FFEB0028) first-hour-digit styling helper for TextViews and ImageViews. */
final class ClockRedDigitHelper {

    static final int ONEPLUS_RED = 0xFFEB0028;
    static final int TAG_CLOCK_HOUR = 0x52414701;

    private static final ColorFilter RED_FILTER = new PorterDuffColorFilter(ONEPLUS_RED, PorterDuff.Mode.SRC_IN);
    private static final ThreadLocal<Boolean> sApplying = new ThreadLocal<>();

    private ClockRedDigitHelper() {}

    static int findHourPartEndIndex(CharSequence text) {
        if (text == null) return 0;
        for (int i = 0, n = text.length(); i < n; i++) {
            char ch = text.charAt(i);
            if (ch == ':' || ch == '\u2236' || ch == '\uA789' || ch == '\n') return i;
        }
        return text.length();
    }

    static int findFirstHourDigitIndex(CharSequence text, int hourEnd) {
        for (int i = 0; i < hourEnd; i++) {
            char ch = text.charAt(i);
            if (ch >= '0' && ch <= '9') return i;
        }
        return -1;
    }

    static boolean hookTrackedTextViewSetText(BooleanSupplier isEnabled) {
        if (isEnabled == null) return false;
        return ReflectCache.hook(TextView.class, "setText", CharSequence.class, TextView.BufferType.class,
                new XC_MethodHook(XCallback.PRIORITY_LOWEST) {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!isEnabled.getAsBoolean() || !(param.thisObject instanceof TextView)
                                || param.args == null || param.args.length < 1
                                || !(param.args[0] instanceof CharSequence)) return;
                        TextView tv = (TextView) param.thisObject;
                        if (tv.getTag(TAG_CLOCK_HOUR) != Boolean.TRUE || Boolean.TRUE.equals(sApplying.get())) return;
                        CharSequence cur = (CharSequence) param.args[0];
                        int hourEnd = findHourPartEndIndex(cur);
                        if (hourEnd <= 0 || hasHourImageSpan(cur, hourEnd)) return;
                        SpannableStringBuilder replaced = buildRedHourSpannable(cur, hourEnd);
                        if (replaced != null) {
                            param.args[0] = replaced;
                            if (param.args.length >= 2) param.args[1] = TextView.BufferType.SPANNABLE;
                        }
                    }
                }) != null;
    }

    static void applyToTextView(TextView tv, boolean enabled) {
        if (tv == null || Boolean.TRUE.equals(sApplying.get())) return;
        CharSequence cur = tv.getText();
        int hourEnd = findHourPartEndIndex(cur);
        if (cur == null || hourEnd <= 0 || hasHourImageSpan(cur, hourEnd)) return;

        if (enabled) {
            SpannableStringBuilder ssb = buildRedHourSpannable(cur, hourEnd);
            if (ssb != null) setTextGuarded(tv, ssb);
            return;
        }
        if (!(cur instanceof Spanned)) return;
        Spanned sp = (Spanned) cur;
        ForegroundColorSpan[] fgs = sp.getSpans(0, hourEnd, ForegroundColorSpan.class);
        boolean hasOurRed = false;
        if (fgs != null) {
            for (ForegroundColorSpan s : fgs) {
                if (sp.getSpanStart(s) < hourEnd && sp.getSpanEnd(s) > 0 && s.getForegroundColor() == ONEPLUS_RED) {
                    hasOurRed = true;
                    break;
                }
            }
        }
        if (!hasOurRed) return;
        SpannableStringBuilder ssb = new SpannableStringBuilder(cur);
        for (ForegroundColorSpan s : ssb.getSpans(0, hourEnd, ForegroundColorSpan.class)) {
            if (ssb.getSpanStart(s) < hourEnd && ssb.getSpanEnd(s) > 0 && s.getForegroundColor() == ONEPLUS_RED) {
                ssb.removeSpan(s);
            }
        }
        setTextGuarded(tv, ssb);
    }

    static void applyToDigitImageViews(ImageView ten, ImageView single, boolean enabled) {
        if (!enabled) {
            if (ten != null) ten.clearColorFilter();
            if (single != null) single.clearColorFilter();
        } else if (ten != null && ten.getVisibility() == View.VISIBLE) {
            ten.setColorFilter(RED_FILTER);
            if (single != null) single.clearColorFilter();
        } else {
            if (ten != null) ten.clearColorFilter();
            if (single != null) single.setColorFilter(RED_FILTER);
        }
    }

    private static boolean hasHourImageSpan(CharSequence cur, int hourEnd) {
        if (!(cur instanceof Spanned)) return false;
        ImageSpan[] spans = ((Spanned) cur).getSpans(0, hourEnd, ImageSpan.class);
        return spans != null && spans.length > 0;
    }

    private static SpannableStringBuilder buildRedHourSpannable(CharSequence cur, int hourEnd) {
        int idx = findFirstHourDigitIndex(cur, hourEnd);
        if (idx < 0) return null;
        if (cur instanceof Spanned && hasExactHourRedSpan((Spanned) cur, idx, hourEnd)) return null;
        SpannableStringBuilder ssb = new SpannableStringBuilder(cur);
        for (ForegroundColorSpan s : ssb.getSpans(0, hourEnd, ForegroundColorSpan.class)) {
            if (ssb.getSpanStart(s) < hourEnd && ssb.getSpanEnd(s) > 0) ssb.removeSpan(s);
        }
        ssb.setSpan(new ForegroundColorSpan(ONEPLUS_RED), idx, idx + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return ssb;
    }

    private static boolean hasExactHourRedSpan(Spanned sp, int idx, int hourEnd) {
        ForegroundColorSpan[] fgs = sp.getSpans(0, hourEnd, ForegroundColorSpan.class);
        if (fgs == null || fgs.length == 0) return false;
        boolean found = false;
        for (ForegroundColorSpan s : fgs) {
            int st = sp.getSpanStart(s), en = sp.getSpanEnd(s);
            if (st < hourEnd && en > 0) {
                if (st == idx && en == idx + 1 && s.getForegroundColor() == ONEPLUS_RED) found = true;
                else return false;
            }
        }
        return found;
    }

    private static void setTextGuarded(TextView tv, SpannableStringBuilder ssb) {
        sApplying.set(Boolean.TRUE);
        try { tv.setText(ssb, TextView.BufferType.SPANNABLE); }
        finally { sApplying.remove(); }
    }
}
