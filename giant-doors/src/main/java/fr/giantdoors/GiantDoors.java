package fr.giantdoors;

import fr.giantdoors.door.DoorAnimator;
import fr.giantdoors.door.DoorManager;
import fr.giantdoors.net.Net;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import fr.giantdoors.registry.ModBlocks;
import fr.giantdoors.registry.ModItemGroups;
import fr.giantdoors.registry.ModItems;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;

public class GiantDoors implements ModInitializer {
    public static final String MOD_ID = "giantdoors";

    public static Identifier id(String path) {
        return Identifier.of(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModBlocks.register();
        ModItems.register();
        ModItemGroups.register();
        ModConfig.load();
        Net.register();

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!player.getStackInHand(hand).isOf(ModItems.DOOR_SELECTOR)) return ActionResult.PASS;
            if (player instanceof ServerPlayerEntity server) {
                if (server.isSneaking()) DoorManager.cancel(server);
                else DoorManager.click(server, hit.getBlockPos());
            }
            return ActionResult.SUCCESS;
        });
        ServerTickEvents.END_SERVER_TICK.register(DoorManager::tick);
        ServerLifecycleEvents.SERVER_STARTED.register(DoorAnimator::finishAll);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            DoorAnimator.finishAll(server);
            DoorManager.reset();
        });
        // Supprime les affichages orphelins restés après un arrêt brutal.
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity.getCommandTags().contains(DoorAnimator.TAG) && !DoorAnimator.isOwnDisplay(entity)) entity.discard();
        });
    }
}
