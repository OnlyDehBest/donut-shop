package it.onlynelchilling.donutshop.integration;

import it.onlynelchilling.donutshop.gui.GuiKeys;
import it.onlynelchilling.donutshop.gui.ShopGui;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AdvancedPurchaseTest {

    private PluginHarness harness;

    @BeforeEach
    void setUp() {
        harness = new PluginHarness();
        harness.installPlaceholderApiAndCommands();
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    private void openConfirm(PlayerMock player, String category, int index) {
        ShopGui.open(player);
        harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, category));
        harness.click(player, harness.slotOfItemIndex(player, index));
        harness.messages(player);
    }

    private void confirm(PlayerMock player) {
        harness.click(player, harness.slotOf(player, GuiKeys.CONFIRM));
    }

    @Test
    void vaultPricedCommandItemChargesThenRunsCommandsWithoutNeedingInventorySpace() {
        harness.writeDataFile("categories/gear.yml", """
                items:
                  - material: NETHER_STAR
                    display-name: "Reward"
                    amount: 1
                    price: 100.0
                    max-stack: 3
                    commands:
                      - "giveall %player% reward"
                """);
        harness.reloadAndWait();
        PlayerMock player = harness.newPlayer(500);
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.STONE, 64));
        }
        openConfirm(player, "gear", 0);
        harness.click(player, harness.slotOf(player, GuiKeys.SET_MAX));

        confirm(player);
        harness.awaitTicks(() -> harness.executedCommands.size() == 3);

        assertEquals(200.0, harness.economy.balance(player.getUniqueId()), "3 x 100 charged");
        assertEquals("giveall " + player.getName() + " reward", harness.executedCommands.get(0));
        assertEquals(0, harness.count(player, Material.NETHER_STAR));
    }

    @Test
    void nonStackableItemsNeedOneFreeSlotEach() {
        harness.writeDataFile("categories/gear.yml", """
                items:
                  - material: DIAMOND_SWORD
                    display-name: "Sword"
                    amount: 1
                    price: 10.0
                    max-stack: 5
                """);
        harness.reloadAndWait();
        PlayerMock player = harness.newPlayer(500);
        for (int slot = 2; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.STONE, 64));
        }
        openConfirm(player, "gear", 0);
        harness.click(player, harness.slotOf(player, GuiKeys.SET_MAX));
        assertEquals(5, harness.holder(player).getSelectedAmount());

        confirm(player);
        harness.tick(3);

        assertTrue(harness.messages(player).toLowerCase().contains("inventory is full"));
        assertEquals(0, harness.economy.withdrawCalls());

        harness.click(player, harness.slotOf(player, GuiKeys.CANCEL));
        harness.click(player, harness.slotOfItemIndex(player, 0));
        harness.click(player, 14);
        harness.click(player, harness.slotOf(player, GuiKeys.CONFIRM));
        harness.awaitTicks(() -> harness.count(player, Material.DIAMOND_SWORD) == 2);
        assertEquals(480.0, harness.economy.balance(player.getUniqueId()));
    }

    @Test
    void bundlePriceIsDividedPerUnit() {
        harness.writeDataFile("categories/food.yml", """
                items:
                  - material: ARROW
                    display-name: "Arrows"
                    amount: 16
                    price: 160.0
                    max-stack: 64
                """);
        harness.reloadAndWait();
        PlayerMock player = harness.newPlayer(1000);
        openConfirm(player, "food", 0);
        assertEquals(16, harness.holder(player).getSelectedAmount());

        harness.click(player, 14);
        confirm(player);
        harness.awaitTicks(() -> harness.count(player, Material.ARROW) == 17);

        assertEquals(830.0, harness.economy.balance(player.getUniqueId()));
    }

    @Test
    void manyPlayersBuyingInTheSameTickAllGetTheirItemsAndPayExactlyOnce() {
        List<PlayerMock> players = new ArrayList<>();
        for (int index = 0; index < 20; index++) {
            PlayerMock buyer = harness.newPlayer(1000);
            players.add(buyer);
            openConfirm(buyer, "food", 0);
        }

        for (PlayerMock buyer : players) {
            confirm(buyer);
        }
        harness.awaitTicks(() -> {
            for (PlayerMock buyer : players) {
                if (harness.count(buyer, Material.POTATO) != 1) {
                    return false;
                }
            }
            return true;
        });

        for (PlayerMock buyer : players) {
            assertEquals(975.0, harness.economy.balance(buyer.getUniqueId()));
        }
        assertEquals(20, harness.economy.withdrawCalls());
    }

    @Test
    void worldStaysConsistentWhenThePluginIsDisabledWithAPurchaseInFlight() {
        PlayerMock player = harness.newPlayer(1000);
        openConfirm(player, "food", 0);

        confirm(player);
        harness.close();

        assertEquals(975.0, harness.economy.balance(player.getUniqueId()), "money was taken exactly once");
        assertEquals(1, harness.count(player, Material.POTATO), "and the item was still delivered on shutdown");
        assertFalse(harness.threadNames().contains("DonutShop-Worker"));
    }

    @Test
    void pluginDisablesItselfCleanlyWhenNoVaultEconomyExists() {
        harness.close();
        PluginHarness bare = new PluginHarness(false);
        try {
            assertFalse(bare.plugin.isEnabled());
            assertFalse(bare.threadNames().contains("DonutShop-Worker"));
        } finally {
            bare.close();
        }
    }
}
