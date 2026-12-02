package it.onlynelchilling.donutshop.config;

import net.kyori.adventure.text.Component;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public record Category(String id, int slot, List<ShopItem> items, int rows, Component inventoryName,
                       List<Integer> itemSlots, int backSlot, int nextSlot, int prevSlot,
                       ItemStack cachedIcon) {

    public int itemsPerPage() {
        return itemSlots.size();
    }

    public int totalPages() {
        int perPage = itemsPerPage();
        if (perPage <= 0) {
            return 1;
        }
        return Math.max(1, (items.size() + perPage - 1) / perPage);
    }
}
