package it.onlynelchilling.donutshop.config;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ShopConfig {

    private static final String[] DEFAULT_CATEGORIES = {
            "shard.yml", "end.yml", "food.yml", "gear.yml", "nether.yml"
    };
    private static final String CATEGORY_EXTENSION = ".yml";
    private static final int MIN_ROWS = 1;
    private static final int MAX_ROWS = 6;

    private final JavaPlugin plugin;
    private final MainConfig mainConfig;
    private volatile Map<String, Category> categories = Map.of();

    public ShopConfig(JavaPlugin plugin, MainConfig mainConfig) {
        this.plugin = plugin;
        this.mainConfig = mainConfig;
        saveDefaults();
        load();
    }

    private void saveDefaults() {
        File categoriesDir = new File(plugin.getDataFolder(), "categories");
        if (!categoriesDir.exists()) {
            categoriesDir.mkdirs();
        }
        for (String name : DEFAULT_CATEGORIES) {
            File file = new File(categoriesDir, name);
            if (!file.exists()) {
                plugin.saveResource("categories/" + name, false);
            }
        }
    }

    public void load() {
        apply(readCategoryFiles());
    }

    public Map<String, YamlConfiguration> readCategoryFiles() {
        File categoriesDir = new File(plugin.getDataFolder(), "categories");
        File[] files = categoriesDir.listFiles((dir, name) -> name.endsWith(CATEGORY_EXTENSION));
        if (files == null) {
            return Map.of();
        }

        Arrays.sort(files);
        Map<String, YamlConfiguration> loaded = new LinkedHashMap<>();
        for (File file : files) {
            String categoryId = file.getName().substring(0, file.getName().length() - CATEGORY_EXTENSION.length());
            loaded.put(categoryId, YamlConfiguration.loadConfiguration(file));
        }
        return loaded;
    }

    public void apply(Map<String, YamlConfiguration> files) {
        Map<String, Category> loaded = new LinkedHashMap<>();

        for (Map.Entry<String, YamlConfiguration> entry : files.entrySet()) {
            String categoryId = entry.getKey();
            if (!mainConfig.isCategoryEnabled(categoryId)) {
                continue;
            }
            try {
                loaded.put(categoryId, buildCategory(categoryId, entry.getValue()));
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to load category " + categoryId + ": " + e.getMessage());
            }
        }

        categories = Collections.unmodifiableMap(loaded);
    }

    private Category buildCategory(String categoryId, YamlConfiguration config) {
        Material icon = mainConfig.getCategoryIconType(categoryId);
        Component displayName = MainConfig.colorize(mainConfig.getCategoryIconName(categoryId));
        int slot = mainConfig.getCategorySlot(categoryId);

        List<ShopItem> items = readItems(categoryId, config);

        int rows = Math.max(MIN_ROWS, Math.min(MAX_ROWS, mainConfig.getCategoryRows(categoryId)));
        int inventorySize = rows * 9;
        List<String> layout = mainConfig.getCategoryLayout(categoryId);
        List<Component> iconLore = MainConfig.colorizeList(mainConfig.getCategoryIconLore(categoryId));
        Component inventoryName = MainConfig.colorize(mainConfig.getCategoryInventoryName(categoryId));

        List<Integer> itemSlots = new ArrayList<>();
        int backSlot = -1;
        int nextSlot = -1;
        for (int row = 0; row < layout.size(); row++) {
            String line = layout.get(row);
            for (int col = 0; col < Math.min(line.length(), 9); col++) {
                int position = row * 9 + col;
                if (position >= inventorySize) {
                    continue;
                }
                switch (line.charAt(col)) {
                    case 'O' -> itemSlots.add(position);
                    case '<' -> backSlot = position;
                    case '>' -> nextSlot = position;
                    default -> { }
                }
            }
        }
        int prevSlot = backSlot >= 0 && backSlot + 1 < inventorySize ? backSlot + 1 : -1;

        if (itemSlots.isEmpty()) {
            plugin.getLogger().warning("Category " + categoryId + " has no 'O' slots in its layout, no item will be shown");
        }

        ItemStack cachedIcon = new ItemStack(icon);
        ItemMeta iconMeta = cachedIcon.getItemMeta();
        iconMeta.displayName(displayName.decoration(TextDecoration.ITALIC, false));
        if (!iconLore.isEmpty()) {
            iconMeta.lore(iconLore);
        }
        cachedIcon.setItemMeta(iconMeta);

        return new Category(
                categoryId, slot, List.copyOf(items),
                rows, inventoryName,
                List.copyOf(itemSlots), backSlot, nextSlot, prevSlot,
                cachedIcon
        );
    }

    private List<ShopItem> readItems(String categoryId, YamlConfiguration config) {
        List<ShopItem> items = new ArrayList<>();
        for (Map<?, ?> map : config.getMapList("items")) {
            try {
                items.add(readItem(map));
            } catch (Exception e) {
                plugin.getLogger().warning("Invalid item in " + categoryId + CATEGORY_EXTENSION + ": " + e.getMessage());
            }
        }
        return items;
    }

    private ShopItem readItem(Map<?, ?> map) {
        Material material = Material.valueOf(((String) map.get("material")).toUpperCase());
        if (!material.isItem() || material.isAir()) {
            throw new IllegalArgumentException(material.name() + " cannot be used as a shop item");
        }

        String rawName = (String) map.get("display-name");
        Component itemName = MainConfig.colorize(rawName != null ? rawName : material.name());
        int amount = map.containsKey("amount") ? ((Number) map.get("amount")).intValue() : 1;
        double price = map.containsKey("price") ? ((Number) map.get("price")).doubleValue() : 0.0;
        int maxStack = map.containsKey("max-stack") ? ((Number) map.get("max-stack")).intValue() : 64;

        List<String> commands = new ArrayList<>();
        if (map.get("commands") instanceof List<?> commandList) {
            for (Object command : commandList) {
                commands.add(String.valueOf(command));
            }
        }

        String economy = map.containsKey("economy") ? String.valueOf(map.get("economy")) : "vault";

        return new ShopItem(material, itemName, amount, price, maxStack, List.copyOf(commands), economy);
    }

    public Map<String, Category> getCategories() {
        return categories;
    }
}
