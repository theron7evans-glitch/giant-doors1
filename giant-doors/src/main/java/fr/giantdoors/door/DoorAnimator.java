package fr.giantdoors.door;

import fr.giantdoors.block.DoorControllerBlock;
import fr.giantdoors.registry.ModBlocks;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtFloat;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Remplace temporairement les blocs par des "block displays" vanilla animés. */
public final class DoorAnimator {
    public static final String TAG = "giantdoors_anim";
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;
    private static final Map<UUID, Anim> ACTIVE = new HashMap<>();
    private static final Set<UUID> DISPLAYS = new HashSet<>();

    private static final class Anim {
        final Door door;
        final ServerWorld world;
        final List<Entity> displays = new ArrayList<>();
        int tick;
        Anim(Door door, ServerWorld world) { this.door = door; this.world = world; }
    }

    public static boolean isOwnDisplay(Entity e) { return DISPLAYS.contains(e.getUuid()); }

    public static ServerWorld worldOf(MinecraftServer server, Door door) {
        return server.getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier.of(door.dimension)));
    }

    /** Lance l'ouverture ou la fermeture. Renvoie un message d'erreur, ou null. */
    public static Text toggle(MinecraftServer server, Door door) {
        if (door.isMoving()) return null;
        ServerWorld world = worldOf(server, door);
        if (world == null) return Text.translatable("giantdoors.error.dimension");
        boolean opening = door.phase == Door.Phase.CLOSED;

        List<Door.Moving> list = new ArrayList<>();
        Set<BlockPos> sources = new HashSet<>();
        for (BlockPos closed : door.blocks) {
            BlockPos from = opening ? closed : door.openPos(closed);
            BlockPos to = opening ? door.openPos(closed) : closed;
            BlockState state = world.getBlockState(from);
            // Le monde fait foi : un bloc cassé n'est jamais recréé.
            if (state.isAir() || state.getHardness(world, from) < 0 || state.isOf(ModBlocks.DOOR_CONTROLLER)) continue;
            BlockState end = state;
            if (door.mode == Door.Mode.SWING) {
                boolean cw = door.clockwise(closed) == opening;
                end = state.rotate(cw ? BlockRotation.CLOCKWISE_90 : BlockRotation.COUNTERCLOCKWISE_90);
            }
            BlockEntity be = world.getBlockEntity(from);
            NbtCompound data = be == null ? null : be.createNbt(world.getRegistryManager());
            list.add(new Door.Moving(closed, from, to, NbtHelper.fromBlockState(state), NbtHelper.fromBlockState(end), data));
            sources.add(from);
        }
        if (list.isEmpty()) return Text.translatable("giantdoors.error.empty");

        Set<BlockPos> targets = new HashSet<>();
        for (Door.Moving m : list) {
            BlockPos to = m.to();
            // Battants trop épais : deux blocs arriveraient au même endroit et l'un serait perdu.
            if (!targets.add(to)) return Text.translatable("giantdoors.error.thick");
            if (world.isOutOfHeightLimit(to)
                    || (!sources.contains(to) && !world.getBlockState(to).isReplaceable())
                    || !world.getOtherEntities(null, new Box(to), e -> e instanceof LivingEntity && !e.isSpectator()).isEmpty()) {
                return Text.translatable("giantdoors.error.blocked", to.getX(), to.getY(), to.getZ());
            }
        }

        door.moving.clear();
        door.moving.addAll(list);
        door.phase = opening ? Door.Phase.OPENING : Door.Phase.CLOSING;
        DoorData.get(server).markDirty();

        Anim anim = new Anim(door, world);
        for (Door.Moving m : list) anim.displays.add(spawn(world, m));
        // Retirer d'abord le Block Entity évite qu'un coffre éjecte (et duplique) son contenu.
        for (Door.Moving m : list) {
            world.removeBlockEntity(m.from());
            world.setBlockState(m.from(), Blocks.AIR.getDefaultState(), FLAGS);
        }
        ACTIVE.put(door.id, anim);
        updateController(world, door);
        return null;
    }

    private static Entity spawn(ServerWorld world, Door.Moving m) {
        Entity e = EntityType.BLOCK_DISPLAY.create(world);
        e.setPosition(m.from().getX(), m.from().getY(), m.from().getZ());
        e.addCommandTag(TAG);
        NbtCompound n = e.writeNbt(new NbtCompound());
        n.put("block_state", m.state());
        e.readNbt(n);
        DISPLAYS.add(e.getUuid());
        world.spawnEntity(e);
        return e;
    }

    public static void tick(MinecraftServer server) {
        for (Iterator<Anim> it = ACTIVE.values().iterator(); it.hasNext();) {
            Anim a = it.next();
            int total = a.door.phase == Door.Phase.OPENING ? a.door.openTicks : a.door.closeTicks;
            a.tick++;
            if (a.tick <= total + 1 && (a.tick % 2 == 0 || a.tick >= total)) {
                float p = Math.min(1f, a.tick / (float) total);
                p = p * p * (3 - 2 * p); // départ et arrivée en douceur
                for (int i = 0; i < a.displays.size(); i++) move(a.door, a.door.moving.get(i), a.displays.get(i), p);
            }
            if (a.tick >= total + 3) {
                finish(server, a.world, a.door);
                a.displays.forEach(DoorAnimator::remove);
                it.remove();
            }
        }
    }

    private static void move(Door door, Door.Moving m, Entity e, float p) {
        Vector3f t;
        Quaternionf q = new Quaternionf();
        if (door.mode == Door.Mode.SWING) {
            boolean cw = door.clockwise(m.closed()) == (door.phase == Door.Phase.OPENING);
            q.rotationY((float) Math.toRadians((cw ? -90 : 90) * p));
            double[] pivot = door.pivot(m.closed());
            float dx = (float) (m.from().getX() - pivot[0]);
            float dz = (float) (m.from().getZ() - pivot[1]);
            t = q.transform(new Vector3f(dx, 0, dz)).sub(dx, 0, dz);
        } else {
            BlockPos d = m.to().subtract(m.from());
            t = new Vector3f(d.getX(), d.getY(), d.getZ()).mul(p);
        }
        NbtCompound tr = new NbtCompound();
        tr.put("translation", floats(t.x, t.y, t.z));
        tr.put("left_rotation", floats(q.x, q.y, q.z, q.w));
        tr.put("scale", floats(1, 1, 1));
        tr.put("right_rotation", floats(0, 0, 0, 1));
        NbtCompound n = e.writeNbt(new NbtCompound());
        n.put("transformation", tr);
        n.putInt("interpolation_duration", 2);
        n.putInt("start_interpolation", 0);
        e.readNbt(n);
    }

    private static NbtList floats(float... values) {
        NbtList list = new NbtList();
        for (float v : values) list.add(NbtFloat.of(v));
        return list;
    }

    private static void remove(Entity e) {
        DISPLAYS.remove(e.getUuid());
        e.discard();
    }

    /** Repose les blocs à destination. */
    private static void finish(MinecraftServer server, ServerWorld world, Door door) {
        var lookup = world.getRegistryManager().getWrapperOrThrow(RegistryKeys.BLOCK);
        for (Door.Moving m : door.moving) {
            // Un bloc posé entre-temps est cassé proprement (il tombe en objet).
            if (!world.getBlockState(m.to()).isReplaceable()) world.breakBlock(m.to(), true);
            world.setBlockState(m.to(), NbtHelper.toBlockState(lookup, m.endState()), FLAGS);
            BlockEntity be = world.getBlockEntity(m.to());
            if (be != null && m.data() != null) {
                be.read(m.data(), world.getRegistryManager());
                be.markDirty();
                world.updateListeners(m.to(), be.getCachedState(), be.getCachedState(), Block.NOTIFY_LISTENERS);
            }
        }
        door.moving.clear();
        door.phase = door.phase == Door.Phase.OPENING ? Door.Phase.OPEN : Door.Phase.CLOSED;
        DoorData.get(server).markDirty();
        updateController(world, door);
    }

    private static void updateController(ServerWorld world, Door door) {
        if (door.controller == null) return;
        BlockState s = world.getBlockState(door.controller);
        if (s.isOf(ModBlocks.DOOR_CONTROLLER)) {
            world.setBlockState(door.controller,
                    s.with(DoorControllerBlock.LIT, door.phase != Door.Phase.CLOSED), Block.NOTIFY_LISTENERS);
        }
    }

    /** Arrêt du serveur, ou reprise après un arrêt brutal : termine tout de suite. */
    public static void finishAll(MinecraftServer server) {
        ACTIVE.values().forEach(a -> a.displays.forEach(DoorAnimator::remove));
        ACTIVE.clear();
        for (Door door : DoorData.get(server).doors.values()) {
            ServerWorld world = worldOf(server, door);
            if (world != null && door.isMoving()) finish(server, world, door);
        }
    }
}
