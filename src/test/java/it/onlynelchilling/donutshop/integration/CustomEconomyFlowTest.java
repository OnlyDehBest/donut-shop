package it.onlynelchilling.donutshop.integration;

import it.onlynelchilling.donutshop.gui.GuiKeys;
import it.onlynelchilling.donutshop.gui.ShopGui;
import me.clip.placeholderapi.PlaceholderAPI;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class CustomEconomyFlowTest {

    private static final String BALANCE_PLACEHOLDER = "%player_shards%";

    private PluginHarness harness;
    private PlayerMock player;

    @BeforeEach
    void setUp() {
        PlaceholderAPI.VALUES.clear();
        harness = new PluginHarness();
        harness.installPlaceholderApiAndCommands();
        player = harness.newPlayer(1000);
    }

    @AfterEach
    void tearDown() {
        PlaceholderAPI.VALUES.clear();
        harness.close();
    }

    private void buyShardItem(int itemIndex) {
        ShopGui.open(player);
        harness.click(player, harness.slotOf(player, GuiKeys.OPEN_CATEGORY, "shard"));
        harness.click(player, harness.slotOfItemIndex(player, itemIndex));
        harness.messages(player);
        harness.click(player, harness.slotOf(player, GuiKeys.CONFIRM));
    }

    @Test
    void successfulShardPurchaseRunsTakeThenRewardCommandsInsideTheClick() {
        PlaceholderAPI.VALUES.put(BALANCE_PLACEHOLDER, "1,000");
        int baseline = harness.scheduledTasks();

        buyShardItem(0);

        assertEquals("shard take " + player.getName() + " 200", harness.executedCommands.get(0));
        assertEquals("crates givekey " + player.getName() + " common 1", harness.executedCommands.get(1));
        assertEquals(2, harness.executedCommands.size());
        String messages = harness.messages(player).toLowerCase();
        assertTrue(messages.contains("purchased"), messages);
        assertTrue(messages.contains("200 shards"), messages);
        assertEquals(0, harness.economy.withdrawCalls(), "custom economies never touch Vault");
        assertEquals(baseline, harness.scheduledTasks(), "custom economy purchases create no task");
    }

    @Test
    void balanceExactlyEqualToThePriceIsEnough() {
        PlaceholderAPI.VALUES.put(BALANCE_PLACEHOLDER, "1.5K");

        buyShardItem(1);

        assertEquals("shard take " + player.getName() + " 1500", harness.executedCommands.get(0));
        assertTrue(harness.messages(player).toLowerCase().contains("purchased"));
    }

    @Test
    void balanceOneBelowThePriceIsRejectedWithoutRunningCommands() {
        PlaceholderAPI.VALUES.put(BALANCE_PLACEHOLDER, "199");

        buyShardItem(0);

        assertTrue(harness.messages(player).toLowerCase().contains("insufficient"));
        assertTrue(harness.executedCommands.isEmpty());
    }

    @Test
    void unresolvedPlaceholderIsATransactionErrorNotAFreePurchase() {
        buyShardItem(0);

        assertTrue(harness.messages(player).toLowerCase().contains("transaction error"));
        assertTrue(harness.executedCommands.isEmpty());
    }

    @Test
    void failedTakeCommandDoesNotGiveTheReward() {
        PlaceholderAPI.VALUES.put(BALANCE_PLACEHOLDER, "5000");
        harness.shardTakeSucceeds = false;

        buyShardItem(0);

        assertTrue(harness.messages(player).toLowerCase().contains("transaction error"));
        assertEquals(1, harness.executedCommands.size());
        assertTrue(harness.executedCommands.get(0).startsWith("shard take"));
    }

    @Test
    void aFailedShardPurchaseDoesNotBlockTheNextOne() {
        buyShardItem(0);
        harness.messages(player);
        PlaceholderAPI.VALUES.put(BALANCE_PLACEHOLDER, "5000");

        harness.click(player, harness.slotOf(player, GuiKeys.CONFIRM));

        assertTrue(harness.messages(player).toLowerCase().contains("purchased"));
    }
}
