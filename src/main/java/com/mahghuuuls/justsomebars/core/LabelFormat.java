package com.mahghuuuls.justsomebars.core;

import com.mahghuuuls.justsomebars.api.v1.Reading;
import com.mahghuuuls.justsomebars.core.Presentation.Content;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

public final class LabelFormat {
    private static final MathContext SHORT = new MathContext(3, RoundingMode.HALF_UP);
    private static final String[] UNITS = {"", "K", "M", "B", "T"};

    private LabelFormat() {}

    public static boolean eligible(Content content, Reading r) {
        if (r.state != Reading.State.AVAILABLE) return false;
        switch (content) {
            case CURRENT: return true;
            case PERCENT: return r.range != Reading.Range.NONE;
            default: return r.range == Reading.Range.MAXIMUM;
        }
    }

    static String label(Reading r, Content content, boolean compact) {
        if (content == Content.PERCENT) return Math.round(fraction(r) * 100) + "%";
        BigDecimal current = BigDecimal.valueOf(r.value);
        if (content == Content.CURRENT_MAX) {
            return number(current, compact) + "/" + number(BigDecimal.valueOf(r.high), compact);
        }
        if (content == Content.MISSING) current = current.subtract(BigDecimal.valueOf(r.high)).min(BigDecimal.ZERO);
        return number(current, compact);
    }

    static String number(BigDecimal value, boolean compact) {
        if (!compact || value.abs().compareTo(BigDecimal.valueOf(1000)) < 0) {
            return value.stripTrailingZeros().toPlainString();
        }
        BigDecimal rounded = value.round(SHORT).stripTrailingZeros();
        int exponent = rounded.precision() - rounded.scale() - 1;
        int unit = exponent / 3;
        if (unit >= UNITS.length) return rounded.movePointLeft(exponent).toPlainString() + "E" + exponent;
        return rounded.movePointLeft(unit * 3).toPlainString() + UNITS[unit];
    }

    public static double fraction(Reading r) {
        return fraction(r, r.value);
    }

    static double fraction(Reading r, double value) {
        if (r.range == Reading.Range.NONE) return 0;
        return Math.max(0, Math.min(1, (value - r.low) / (r.high - r.low)));
    }
}
