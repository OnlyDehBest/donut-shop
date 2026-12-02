package it.onlynelchilling.donutshop.shop;

import org.junit.jupiter.api.Test;

import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class LocalizedNumberParserTest {

    private static double parse(String raw) {
        OptionalDouble result = LocalizedNumberParser.parse(raw);
        assertTrue(result.isPresent(), "expected a number for '" + raw + "'");
        return result.getAsDouble();
    }

    @Test
    void parsesPlainIntegers() {
        assertEquals(1500.0, parse("1500"));
    }

    @Test
    void parsesEnglishGrouping() {
        assertEquals(1234.56, parse("1,234.56"));
    }

    @Test
    void parsesEuropeanGrouping() {
        assertEquals(1234.56, parse("1.234,56"));
    }

    @Test
    void commaWithThreeDigitGroupIsThousands() {
        assertEquals(1000.0, parse("1,000"));
        assertEquals(1_000_000.0, parse("1,000,000"));
    }

    @Test
    void commaWithShortFractionIsDecimal() {
        assertEquals(1.5, parse("1,5"));
    }

    @Test
    void repeatedDotsAreThousands() {
        assertEquals(1_000_000.0, parse("1.000.000"));
    }

    @Test
    void parsesSuffixes() {
        assertEquals(1500.0, parse("1.5K"));
        assertEquals(1500.0, parse("1,5k"));
        assertEquals(2_000_000.0, parse("2KK"));
        assertEquals(2_500_000.0, parse("2.5M"));
        assertEquals(3_000_000_000.0, parse("3B"));
    }

    @Test
    void parsesNegativeNumbers() {
        assertEquals(-5.0, parse("-5"));
    }

    @Test
    void ignoresSurroundingSymbols() {
        assertEquals(250.0, parse("$250 "));
    }

    @Test
    void rejectsNonNumericInput() {
        assertTrue(LocalizedNumberParser.parse("abc").isEmpty());
        assertTrue(LocalizedNumberParser.parse("").isEmpty());
    }
}
