package it.onlynelchilling.donutshop.config;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;

import java.util.List;
import java.util.Objects;

public record ShopItem(Material material, Component displayName, int amount, double price, int maxStack,
                       List<String> commands, String economy) {

    public ShopItem {
        Objects.requireNonNull(material, "material");
        if (amount < 1) {
            throw new IllegalArgumentException("amount must be at least 1 but was " + amount);
        }
        if (maxStack < 1) {
            throw new IllegalArgumentException("max-stack must be at least 1 but was " + maxStack);
        }
        if (!Double.isFinite(price) || price < 0.0) {
            throw new IllegalArgumentException("price must be a finite number >= 0 but was " + price);
        }
    }
}
