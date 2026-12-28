package fr.giantdoors.registry;

import fr.giantdoors.GiantDoors;
import fr.giantdoors.block.DoorControllerBlock;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;

public final class ModBlocks {
    public static final Block DOOR_CONTROLLER = Registry.register(
            Registries.BLOCK,
            GiantDoors.id("door_controller"),
            new DoorControllerBlock(AbstractBlock.Settings.create()
                    .strength(1.5f, 6.0f)
                    .sounds(BlockSoundGroup.STONE)
                    .dropsNothing()));

    private ModBlocks() {}

    /** Force le chargement de la classe, donc les enregistrements. */
    public static void register() {}
}
