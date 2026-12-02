package it.onlynelchilling.donutshop.config;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class ShopItemTest {

    private static ShopItem item(int amount, double price, int maxStack) {
        return new ShopItem(Material.STONE, Component.empty(), amount, price, maxStack, List.of(), "vault");
    }

    @Test
    void acceptsValidItem() {
        assertDoesNotThrow(() -> item(1, 10.0, 64));
        assertDoesNotThrow(() -> item(16, 0.0, 1));
    }

    @Test
    void rejectsNonPositiveAmount() {
        assertThrows(IllegalArgumentException.class, () -> item(0, 10.0, 64));
        assertThrows(IllegalArgumentException.class, () -> item(-3, 10.0, 64));
    }

    @Test
    void rejectsNonPositiveMaxStack() {
        assertThrows(IllegalArgumentException.class, () -> item(1, 10.0, 0));
    }

    @Test
    void rejectsNegativeOrNonFinitePrice() {
        assertThrows(IllegalArgumentException.class, () -> item(1, -1.0, 64));
        assertThrows(IllegalArgumentException.class, () -> item(1, Double.NaN, 64));
        assertThrows(IllegalArgumentException.class, () -> item(1, Double.POSITIVE_INFINITY, 64));
    }
}
