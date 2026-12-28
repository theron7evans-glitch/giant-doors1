package fr.giantdoors.client;

import fr.giantdoors.net.Net;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class GiantDoorsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Net.Open.ID,
                (payload, context) -> context.client().setScreen(new DoorScreen(payload.nbt())));
    }
}
