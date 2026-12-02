package it.onlynelchilling.donutshop.integration;

import it.onlynelchilling.donutshop.gui.GuiHolder;
import it.onlynelchilling.donutshop.gui.GuiKeys;
import it.onlynelchilling.donutshop.gui.ShopGui;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PurchaseFlowTest {

    private PluginHarness harness;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        harness = new PluginHarness();
        player = harness.newPlayer(1000);
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    private void openConfirmFor(String categoryId, int itemIndex) {
        ShopGui.open(player);
        harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, categoryId));
        harness.click(player, harness.slotOfItemIndex(player, itemIndex));
        assertNotNull(harness.holder(player).getConfirmItem(), "confirm menu should be open");
        harness.messages(player);
    }

    private void confirm() {
        harness.click(player, harness.slotOf(player, GuiKeys.CONFIRM));
    }

    private void settle() {
        harness.tick(3);
    }

    @Test
    void successfulPurchaseWithdrawsOnTheWorkerAndDeliversOnTheMainThread() {
        openConfirmFor("food", 0);

        confirm();
        harness.awaitTicks(() -> harness.count(player, Material.POTATO) == 1);

        assertEquals(975.0, harness.economy.balance(player.getUniqueId()));
        assertEquals("DonutShop-Worker", harness.economy.withdrawThreadName());
        assertTrue(harness.messages(player).toLowerCase().contains("purchased"));
    }

    @Test
    void keepOpenAfterPurchaseShowsAFreshUnlockedConfirmMenu() {
        openConfirmFor("food", 0);
        GuiHolder before = harness.holder(player);

        confirm();
        harness.awaitTicks(() -> harness.count(player, Material.POTATO) == 1);
        settle();

        GuiHolder after = harness.holder(player);
        assertNotNull(after.getConfirmItem());
        assertFalse(after == before);
        assertFalse(after.isLocked());
    }

    @Test
    void purchaseOfSeveralUnitsScalesPriceAndAmount() {
        openConfirmFor("food", 0);
        harness.click(player, 15);
        assertEquals(17, harness.holder(player).getSelectedAmount());

        confirm();
        harness.awaitTicks(() -> harness.count(player, Material.POTATO) == 17);

        assertEquals(1000.0 - 17 * 25.0, harness.economy.balance(player.getUniqueId()));
    }

    @Test
    void insufficientFundsDeliversNothingAndNeverWithdraws() {
        harness.economy.setBalance(player.getUniqueId(), 3.0);
        openConfirmFor("food", 0);

        confirm();
        String messages = harness.awaitMessage(player, "insufficient");

        assertTrue(messages.toLowerCase().contains("insufficient"));
        assertEquals(0, harness.count(player, Material.POTATO));
        assertEquals(0, harness.economy.withdrawCalls());
        assertEquals(3.0, harness.economy.balance(player.getUniqueId()));
    }

    @Test
    void fullInventoryRejectsBeforeTouchingTheEconomy() {
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.STONE, 64));
        }
        openConfirmFor("food", 0);

        confirm();
        settle();

        assertTrue(harness.messages(player).toLowerCase().contains("inventory is full"));
        assertEquals(0, harness.economy.withdrawCalls());
        assertEquals(1000.0, harness.economy.balance(player.getUniqueId()));
    }

    @Test
    void partiallyFilledInventoryOfDifferentItemsStillRejectsWhenNoRoomRemains() {
        for (int slot = 0; slot < 36; slot++) {
            ItemStack named = new ItemStack(Material.POTATO, 10);
            var meta = named.getItemMeta();
            meta.setDisplayName("custom " + slot);
            named.setItemMeta(meta);
            player.getInventory().setItem(slot, named);
        }
        openConfirmFor("food", 0);

        confirm();
        settle();

        assertEquals(0, harness.economy.withdrawCalls(), "renamed potatoes cannot stack with a plain potato");
        assertEquals(1000.0, harness.economy.balance(player.getUniqueId()));
    }

    @Test
    void withdrawFailureReportsATransactionErrorAndDeliversNothing() {
        harness.economy.failWithdrawWith("boom");
        openConfirmFor("food", 0);

        confirm();
        String messages = harness.awaitMessage(player, "transaction error");

        assertTrue(messages.toLowerCase().contains("transaction error"));
        assertEquals(0, harness.count(player, Material.POTATO));
    }

    @Test
    void doubleClickingConfirmBuysOnlyOnce() {
        openConfirmFor("food", 0);

        confirm();
        confirm();
        harness.awaitTicks(() -> harness.count(player, Material.POTATO) >= 1);
        settle();

        assertEquals(1, harness.count(player, Material.POTATO));
        assertEquals(1, harness.economy.withdrawCalls());
    }

    @Test
    void dropAndNumberKeyClicksOnConfirmDoNotBuy() {
        openConfirmFor("food", 0);
        int confirmSlot = harness.slotOf(player, GuiKeys.CONFIRM);

        harness.click(player, ClickType.DROP, confirmSlot);
        harness.click(player, ClickType.NUMBER_KEY, confirmSlot);
        harness.click(player, ClickType.DOUBLE_CLICK, confirmSlot);
        settle();

        assertEquals(0, harness.economy.withdrawCalls());
        assertEquals(0, harness.count(player, Material.POTATO));
    }

    @Test
    void playerLeavingMidPurchaseIsRefunded() {
        openConfirmFor("food", 0);

        confirm();
        player.disconnect();
        harness.awaitTicks(() -> harness.economy.withdrawCalls() == 1
                && harness.economy.balance(player.getUniqueId()) == 1000.0);

        assertEquals(1000.0, harness.economy.balance(player.getUniqueId()));
    }

    @Test
    void commandItemWithCustomEconomyFailsCleanlyWithoutPlaceholderApi() {
        openConfirmFor("shard", 0);

        confirm();
        settle();

        assertTrue(harness.messages(player).toLowerCase().contains("transaction error"));
        assertEquals(0, harness.economy.withdrawCalls());
    }

    @Test
    void aSecondPurchaseWorksAfterAFailedOne() {
        openConfirmFor("shard", 0);
        confirm();
        settle();
        harness.messages(player);

        ShopGui.open(player);
        harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "food"));
        harness.click(player, harness.slotOfItemIndex(player, 0));
        confirm();
        harness.awaitTicks(() -> harness.count(player, Material.POTATO) == 1);

        assertEquals(1, harness.count(player, Material.POTATO));
    }

    @Test
    void idleServerSchedulesNoTaskAndNoRepeatingTaskEverExists() {
        int baseline = harness.scheduledTasks();

        harness.tick(200);

        assertEquals(0, harness.repeatingTasks());
        assertEquals(baseline, harness.scheduledTasks(), "no task may be created while nobody buys");
    }

    @Test
    void severalPurchasesInARowScheduleAtMostOneDrainPerBurst() {
        openConfirmFor("food", 0);
        int baseline = harness.scheduledTasks();

        confirm();
        harness.awaitTicks(() -> harness.count(player, Material.POTATO) == 1);
        int afterFirst = harness.scheduledTasks();

        harness.tick(100);

        assertEquals(0, harness.repeatingTasks());
        assertTrue(afterFirst - baseline >= 1 && afterFirst - baseline <= 2,
                "one purchase should need one drain task, saw " + (afterFirst - baseline));
        assertEquals(afterFirst, harness.scheduledTasks(), "nothing may stay scheduled after the purchase");
    }

    @Test
    void syncEconomyModeDeliversImmediatelyWithoutAnyTask() {
        String config = harness.readDataFile("config.yml").replace("async-economy: true", "async-economy: false");
        harness.writeDataFile("config.yml", config);
        harness.reloadAndWait();
        harness.tick(5);
        openConfirmFor("food", 0);
        int baseline = harness.scheduledTasks();

        confirm();

        assertEquals(1, harness.count(player, Material.POTATO), "delivery must happen inside the click");
        assertEquals(baseline, harness.scheduledTasks());
        assertEquals(975.0, harness.economy.balance(player.getUniqueId()));
        assertFalse("DonutShop-Worker".equals(harness.economy.withdrawThreadName()));
    }

    @Test
    void disablingThePluginStopsTheWorkerThread() {
        assertTrue(harness.threadNames().contains("DonutShop-Worker"));

        harness.close();

        assertFalse(harness.threadNames().contains("DonutShop-Worker"));
    }
}
