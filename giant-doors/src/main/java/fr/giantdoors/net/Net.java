package fr.giantdoors.net;

import fr.giantdoors.GiantDoors;
import fr.giantdoors.door.Door;
import fr.giantdoors.door.DoorManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

public final class Net {
    public record Open(NbtCompound nbt) implements CustomPayload {
        public static final CustomPayload.Id<Open> ID = new CustomPayload.Id<>(GiantDoors.id("open"));
        public static final PacketCodec<RegistryByteBuf, Open> CODEC = PacketCodec.of(
                (value, buf) -> PacketCodecs.NBT_COMPOUND.encode(buf, value.nbt()),
                buf -> new Open(PacketCodecs.NBT_COMPOUND.decode(buf)));
        @Override public CustomPayload.Id<Open> getId() { return ID; }
    }

    public record Action(NbtCompound nbt) implements CustomPayload {
        public static final CustomPayload.Id<Action> ID = new CustomPayload.Id<>(GiantDoors.id("action"));
        public static final PacketCodec<RegistryByteBuf, Action> CODEC = PacketCodec.of(
                (value, buf) -> PacketCodecs.NBT_COMPOUND.encode(buf, value.nbt()),
                buf -> new Action(PacketCodecs.NBT_COMPOUND.decode(buf)));
        @Override public CustomPayload.Id<Action> getId() { return ID; }
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(Open.ID, Open.CODEC);
        PayloadTypeRegistry.playC2S().register(Action.ID, Action.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Action.ID,
                (payload, context) -> DoorManager.action(context.player(), payload.nbt()));
    }

    public static void open(ServerPlayerEntity player, Door door) {
        NbtCompound n = door.write();
        n.remove("blocks");
        n.remove("moving");
        n.putInt("count", door.blocks.size());
        ServerPlayNetworking.send(player, new Open(n));
    }
}
