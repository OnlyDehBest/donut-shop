package it.onlynelchilling.donutshop.service;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class InventorySpaceChecker {

    private InventorySpaceChecker() {
    }

    public static boolean canHold(Player player, Material material, int amount) {
        int maxStack = Math.max(1, material.getMaxStackSize());
        ItemStack template = new ItemStack(material);
        int remaining = amount;

        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot == null || slot.getType() == Material.AIR) {
                remaining -= maxStack;
            } else if (slot.isSimilar(template)) {
                remaining -= Math.max(0, maxStack - slot.getAmount());
            }
            if (remaining <= 0) {
                return true;
            }
        }
        return false;
    }
}
