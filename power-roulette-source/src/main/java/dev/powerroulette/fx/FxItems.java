package dev.powerroulette.fx;

import dev.powerroulette.PowerRoulette;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/** Hidden items that only exist to carry the effect textures/models shown by {@link Vfx}. */
public final class FxItems {

    private static final Map<Vfx.Sprite, Item> ITEMS = new EnumMap<>(Vfx.Sprite.class);

    private FxItems() {
    }

    public static void init() {
        for (Vfx.Sprite s : Vfx.Sprite.values()) {
            String name = "fx_" + s.name().toLowerCase(Locale.ROOT);
            RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, PowerRoulette.id(name));
            Item item = new Item(new Item.Settings().registryKey(key));
            Registry.register(Registries.ITEM, key, item);
            ITEMS.put(s, item);
        }
    }

    public static Item get(Vfx.Sprite s) {
        return ITEMS.get(s);
    }
}
