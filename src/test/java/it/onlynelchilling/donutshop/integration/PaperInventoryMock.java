package it.onlynelchilling.donutshop.integration;

import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryHolder;
import org.mockbukkit.mockbukkit.inventory.InventoryMock;

final class PaperInventoryMock extends InventoryMock {

    PaperInventoryMock(InventoryHolder holder, int size) {
        super(holder, size, InventoryType.CHEST);
    }

    @Override
    public InventoryHolder getHolder(boolean useSnapshot) {
        return getHolder();
    }
}
