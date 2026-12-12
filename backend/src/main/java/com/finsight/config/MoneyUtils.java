package com.finsight.config;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Deterministic monetary normalization and comparison helpers.
 */
public final class MoneyUtils {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;
    public static final BigDecimal ZERO = BigDecimal.ZERO.setScale(SCALE, ROUNDING);

    private MoneyUtils() {
    }

    /**
     * Normalizes a monetary value to scale 2 using {@link RoundingMode#HALF_EVEN}.
     */
    public static BigDecimal normalize(BigDecimal value) {
        if (value == null) {
            return null;
        }
        return value.setScale(SCALE, ROUNDING);
    }
}
