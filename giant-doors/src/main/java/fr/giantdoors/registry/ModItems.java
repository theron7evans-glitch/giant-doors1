package fr.giantdoors.registry;

import fr.giantdoors.GiantDoors;
import fr.giantdoors.item.DoorSelectorItem;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModItems {
    public static final Item DOOR_SELECTOR = register("door_selector",
            new DoorSelectorItem(new Item.Settings().maxCount(1)));

    public static final Item DOOR_CONTROLLER = register("door_controller",
            new BlockItem(ModBlocks.DOOR_CONTROLLER, new Item.Settings()));

    private ModItems() {}

    private static Item register(String name, Item item) {
        return Registry.register(Registries.ITEM, GiantDoors.id(name), item);
    }

    public static void register() {}
}
