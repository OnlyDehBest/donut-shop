package it.onlynelchilling.donutshop.text;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

final class LegacyToMiniMessageConverterTest {

    private static String convert(String input) {
        return LegacyToMiniMessageConverter.convert(input);
    }

    @Test
    void convertsSingleColor() {
        assertEquals("<green>Verde", convert("&aVerde"));
    }

    @Test
    void colorAfterDecorationEmitsReset() {
        assertEquals("<bold>Bold<reset><green>Verde", convert("&lBold&aVerde"));
    }

    @Test
    void resetCodeEmitsReset() {
        assertEquals("<bold>Bold<reset>Plain", convert("&lBold&rPlain"));
    }

    @Test
    void ampersandHexEmitsResetAndHexTag() {
        assertEquals("<reset><#ff0000>Rosso", convert("&#ff0000Rosso"));
    }

    @Test
    void bungeeHexIsConverted() {
        assertEquals("<reset><#ff0000>Oro", convert("§x§f§f§0§0§0§0Oro"));
    }

    @Test
    void bungeeHexWithAmpersandIsConverted() {
        assertEquals("<reset><#a1b2c3>Hi", convert("&x&a&1&b&2&c&3Hi"));
    }

    @Test
    void escapedAmpersandIsLiteral() {
        assertEquals("&e", convert("\\&e"));
    }

    @Test
    void looseLessThanIsEscaped() {
        assertEquals("\\<3 <reset><red>Cuore", convert("<3 &cCuore"));
    }

    @Test
    void ampersandFollowedBySpaceIsLiteral() {
        assertEquals("Tom & Jerry", convert("Tom & Jerry"));
    }

    @Test
    void miniMessageTagsPassThrough() {
        assertEquals("<gradient:#ff0000:#00ff00>Hi</gradient>", convert("<gradient:#ff0000:#00ff00>Hi</gradient>"));
    }

    @Test
    void quotedTagArgumentsPassThrough() {
        String input = "<click:run_command:'/say a > b'>x</click>";
        assertEquals(input, convert(input));
    }

    @Test
    void sectionSignBehavesLikeAmpersand() {
        assertEquals("<bold>x<reset><red>y", convert("§lx§cy"));
    }

    @Test
    void uppercaseCodesAreAccepted() {
        assertEquals("<bold>x<reset><green>y", convert("&Lx&Ay"));
    }

    @Test
    void unknownCodesAndIncompleteHexStayText() {
        assertEquals("&z &#12 end", convert("&z &#12 end"));
    }

    @Test
    void nullAndEmptyAreReturnedUnchanged() {
        assertNull(convert(null));
        assertEquals("", convert(""));
    }

    @Test
    void convertedTextRoundTripsThroughMiniMessage() {
        String plain = PlainTextComponentSerializer.plainText()
                .serialize(MiniMessage.miniMessage().deserialize(convert("<3 &cCuore &lBold &#00ff00Verde")));
        assertEquals("<3 Cuore Bold Verde", plain);
    }
}
