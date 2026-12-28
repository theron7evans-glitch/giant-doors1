package fr.giantdoors.door;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;

public class DoorData extends PersistentState {
    private static final Type<DoorData> TYPE = new Type<>(DoorData::new, DoorData::fromNbt, null);
    public final Map<UUID, Door> doors = new LinkedHashMap<>();

    public static DoorData get(MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "giantdoors");
    }

    public static String dimensionOf(ServerWorld world) {
        return world.getRegistryKey().getValue().toString();
    }

    public Door byController(ServerWorld world, BlockPos pos) {
        String dim = dimensionOf(world);
        return doors.values().stream()
                .filter(d -> d.dimension.equals(dim) && pos.equals(d.controller))
                .findFirst().orElse(null);
    }

    private static DoorData fromNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        DoorData data = new DoorData();
        NbtList list = nbt.getList("doors", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) {
            Door d = Door.read(list.getCompound(i));
            data.doors.put(d.id, d);
        }
        return data;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
        NbtList list = new NbtList();
        doors.values().forEach(d -> list.add(d.write()));
        nbt.put("doors", list);
        return nbt;
    }
}
