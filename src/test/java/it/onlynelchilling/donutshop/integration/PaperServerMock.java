package it.onlynelchilling.donutshop.integration;

import net.kyori.adventure.text.Component;
import org.bukkit.inventory.InventoryHolder;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.command.CommandMapMock;
import org.mockbukkit.mockbukkit.inventory.InventoryMock;

final class PaperServerMock extends ServerMock {

    private CountingScheduler countingScheduler;

    @Override
    public synchronized CountingScheduler getScheduler() {
        if (countingScheduler == null) {
            countingScheduler = new CountingScheduler();
        }
        return countingScheduler;
    }

    @Override
    public CommandMapMock getCommandMap() {
        return super.getCommandMap();
    }

    @Override
    public InventoryMock createInventory(InventoryHolder holder, int size, Component title) {
        return new PaperInventoryMock(holder, size);
    }
}
