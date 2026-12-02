package it.onlynelchilling.donutshop.integration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PluginLoadTest {

    private PluginHarness harness;

    @BeforeEach
    void setUp() {
        harness = new PluginHarness();
    }

    @AfterEach
    void tearDown() {
        harness.close();
    }

    @Test
    void pluginEnablesAndLoadsEveryDefaultCategory() {
        assertTrue(harness.plugin.isEnabled());
        assertEquals(5, harness.plugin.getShopConfig().getCategories().size(),
                "categories: " + harness.plugin.getShopConfig().getCategories().keySet());
    }
}
