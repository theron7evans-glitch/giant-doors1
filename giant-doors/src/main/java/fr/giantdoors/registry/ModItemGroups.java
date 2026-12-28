package fr.giantdoors.registry;

import fr.giantdoors.GiantDoors;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;

public final class ModItemGroups {
    public static final ItemGroup MAIN = FabricItemGroup.builder()
            .displayName(Text.translatable("itemGroup.giantdoors.main"))
            .icon(() -> new ItemStack(ModItems.DOOR_SELECTOR))
            .entries((context, entries) -> {
                entries.add(ModItems.DOOR_SELECTOR);
                entries.add(ModItems.DOOR_CONTROLLER);
            })
            .build();

    private ModItemGroups() {}

    public static void register() {
        Registry.register(Registries.ITEM_GROUP, GiantDoors.id("main"), MAIN);
    }
}
