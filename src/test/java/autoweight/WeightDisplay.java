package autoweight;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** A draft can retain its original kg or be converted from the displayed tenths of a pound. */
final class WeightDisplay {
    private static final BigDecimal KG_PER_LB = new BigDecimal("0.45359237");

    private WeightDisplay() {}

    static void assertRoundTrip(String entered, String displayedLb, String returnedKg) {
        BigDecimal kg = new BigDecimal(entered);
        BigDecimal pounds = kg.divide(KG_PER_LB, 1, RoundingMode.HALF_UP);
        assertTrue(pounds.compareTo(new BigDecimal(displayedLb)) == 0,
                () -> "Expected " + pounds + " lb, got " + displayedLb);
        BigDecimal converted = pounds.multiply(KG_PER_LB).setScale(2, RoundingMode.HALF_UP);
        BigDecimal actual = new BigDecimal(returnedKg);
        assertTrue(actual.compareTo(kg) == 0 || actual.compareTo(converted) == 0,
                () -> "Expected original " + kg + " kg or converted " + converted + " kg, got " + actual);
    }
}
