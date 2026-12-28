package fr.giantdoors.door;

import fr.giantdoors.ModConfig;
import fr.giantdoors.net.Net;
import fr.giantdoors.registry.ModBlocks;
import fr.giantdoors.registry.ModItems;
import java.util.*;
import net.minecraft.block.BlockState;
import net.minecraft.block.FallingBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

/** Sélection, association et commandes venant de l'interface. */
public final class DoorManager {
    private record Corner(String dimension, BlockPos pos) {}
    private record Signal(ServerWorld world, BlockPos pos) {}
    private static final Map<UUID, Corner> FIRST = new HashMap<>();
    private static final Map<UUID, UUID> LINKING = new HashMap<>();
    private static final Map<UUID, UUID> SHOWN = new HashMap<>();
    private static final Set<Signal> SIGNALS = new LinkedHashSet<>();

    private static void say(ServerPlayerEntity player, String key, Object... args) {
        player.sendMessage(Text.translatable(key, args), true);
    }

    public static void cancel(ServerPlayerEntity player) {
        FIRST.remove(player.getUuid());
        LINKING.remove(player.getUuid());
        SHOWN.remove(player.getUuid());
        say(player, "giantdoors.cancelled");
    }

    public static void click(ServerPlayerEntity player, BlockPos pos) {
        if (!player.isCreative()) return;
        ServerWorld world = player.getServerWorld();
        DoorData data = DoorData.get(player.server);
        String dim = DoorData.dimensionOf(world);
        UUID me = player.getUuid();
        boolean isController = world.getBlockState(pos).isOf(ModBlocks.DOOR_CONTROLLER);

        if (LINKING.containsKey(me)) {
            Door door = data.doors.get(LINKING.get(me));
            if (!isController) { say(player, "giantdoors.link.click"); return; }
            if (door == null || door.isMoving() || !door.dimension.equals(dim)) { cancel(player); return; }
            Door other = data.byController(world, pos);
            if (other != null && other != door) { say(player, "giantdoors.link.used", other.name); return; }
            door.controller = pos.toImmutable();
            LINKING.remove(me);
            data.markDirty();
            say(player, "giantdoors.link.done", door.name);
            return;
        }

        if (!FIRST.containsKey(me)) {
            // Clic sur une porte ou un contrôleur connu : ouvrir sa configuration.
            Door found = isController ? data.byController(world, pos) : null;
            if (found == null) {
                found = data.doors.values().stream()
                        .filter(d -> d.dimension.equals(dim) && currentPositions(d).contains(pos))
                        .findFirst().orElse(null);
            }
            if (found != null) { open(player, found); return; }
        }

        Corner first = FIRST.get(me);
        if (first == null || !first.dimension().equals(dim)) {
            FIRST.put(me, new Corner(dim, pos.toImmutable()));
            say(player, "giantdoors.select.first");
            return;
        }
        FIRST.remove(me);
        create(player, first.pos(), pos);
    }

    private static Set<BlockPos> currentPositions(Door d) {
        Set<BlockPos> set = new HashSet<>();
        for (BlockPos p : d.blocks) set.add(d.phase == Door.Phase.CLOSED ? p : d.openPos(p));
        return set;
    }

    private static void create(ServerPlayerEntity player, BlockPos a, BlockPos b) {
        ServerWorld world = player.getServerWorld();
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()));
        BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()));
        int sx = max.getX() - min.getX() + 1, sy = max.getY() - min.getY() + 1, sz = max.getZ() - min.getZ() + 1;
        if (Math.max(sx, Math.max(sy, sz)) > ModConfig.maxDimension) {
            say(player, "giantdoors.error.size", ModConfig.maxDimension);
            return;
        }
        DoorData data = DoorData.get(player.server);
        String dim = DoorData.dimensionOf(world);
        Door door = new Door(UUID.randomUUID(), dim, min, max);
        Set<BlockPos> used = new HashSet<>();
        for (Door d : data.doors.values()) {
            if (!d.dimension.equals(dim)) continue;
            used.addAll(d.blocks);
            d.blocks.forEach(p -> used.add(d.openPos(p)));
        }
        for (BlockPos p : BlockPos.iterate(min, max)) {
            BlockState s = world.getBlockState(p);
            if (s.isAir() || s.isOf(ModBlocks.DOOR_CONTROLLER)) continue;
            if (used.contains(p)) { say(player, "giantdoors.error.overlap"); return; }
            if (s.getHardness(world, p) < 0 || s.getBlock() instanceof FallingBlock) {
                say(player, "giantdoors.error.forbidden", p.getX(), p.getY(), p.getZ());
                return;
            }
            if (s.contains(Properties.DOUBLE_BLOCK_HALF)) {
                int y = p.getY() + (s.get(Properties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? 1 : -1);
                if (y < min.getY() || y > max.getY()) { say(player, "giantdoors.error.cut"); return; }
            }
            door.blocks.add(p.toImmutable());
            if (door.blocks.size() > ModConfig.maxBlocks) {
                say(player, "giantdoors.error.count", ModConfig.maxBlocks);
                return;
            }
        }
        if (door.blocks.isEmpty()) { say(player, "giantdoors.error.empty"); return; }

        door.name = "Porte " + (data.doors.size() + 1);
        door.distance = sy;
        // Par défaut, les battants s'ouvrent à l'opposé du joueur.
        door.reversed = sx >= sz
                ? player.getZ() > (min.getZ() + max.getZ() + 1) / 2.0
                : player.getX() > (min.getX() + max.getX() + 1) / 2.0;
        data.doors.put(door.id, door);
        data.markDirty();
        open(player, door);
    }

    private static void open(ServerPlayerEntity player, Door door) {
        SHOWN.put(player.getUuid(), door.id);
        Net.open(player, door);
    }

    public static void action(ServerPlayerEntity player, NbtCompound n) {
        if (!player.isCreative() || !n.containsUuid("id")) return;
        DoorData data = DoorData.get(player.server);
        Door door = data.doors.get(n.getUuid("id"));
        if (door == null) return;
        if (door.isMoving()) { say(player, "giantdoors.error.moving"); return; }
        String action = n.getString("action");
        if (action.equals("unlink")) {
            door.controller = null;
            say(player, "giantdoors.saved");
        } else if (action.equals("delete")) {
            data.doors.remove(door.id);
            SHOWN.remove(player.getUuid());
            say(player, "giantdoors.deleted");
        } else {
            // save, link et test appliquent d'abord les réglages affichés.
            Door.Mode mode = Door.Mode.values()[Math.floorMod(n.getInt("mode"), 3)];
            int distance = Math.clamp(n.getInt("distance"), 1, 128);
            boolean reversed = n.getBoolean("reversed");
            if (mode != door.mode || distance != door.distance || reversed != door.reversed) {
                // Changer le mouvement d'une porte ouverte ferait perdre ses blocs.
                if (door.phase != Door.Phase.CLOSED) { say(player, "giantdoors.error.close_first"); return; }
                door.mode = mode;
                door.distance = distance;
                door.reversed = reversed;
            }
            String name = n.getString("name").trim();
            if (!name.isEmpty()) door.name = name.substring(0, Math.min(32, name.length()));
            door.openTicks = Math.clamp(n.getInt("openTicks"), 10, 1200);
            door.closeTicks = Math.clamp(n.getInt("closeTicks"), 10, 1200);
            if (action.equals("link")) {
                LINKING.put(player.getUuid(), door.id);
                say(player, "giantdoors.link.click");
            } else if (action.equals("test")) {
                Text error = DoorAnimator.toggle(player.server, door);
                if (error != null) player.sendMessage(error, false);
            } else {
                say(player, "giantdoors.saved");
            }
        }
        data.markDirty();
    }

    /** Appelé par le contrôleur sur un front montant ; traité en fin de tick. */
    public static void signal(ServerWorld world, BlockPos pos) {
        Door door = DoorData.get(world.getServer()).byController(world, pos);
        if (door != null && !door.isMoving()) SIGNALS.add(new Signal(world, pos.toImmutable()));
    }

    public static void unlink(ServerWorld world, BlockPos pos) {
        DoorData data = DoorData.get(world.getServer());
        Door door = data.byController(world, pos);
        if (door != null) { door.controller = null; data.markDirty(); }
    }

    public static void tick(MinecraftServer server) {
        for (Signal s : SIGNALS) {
            Door door = DoorData.get(server).byController(s.world(), s.pos());
            if (door == null) continue;
            Text error = DoorAnimator.toggle(server, door);
            if (error != null) {
                s.world().getPlayers(p -> p.squaredDistanceTo(s.pos().toCenterPos()) < 64 * 64)
                        .forEach(p -> p.sendMessage(error, true));
            }
        }
        SIGNALS.clear();
        DoorAnimator.tick(server);
        if (server.getTicks() % 10 == 0) server.getPlayerManager().getPlayerList().forEach(DoorManager::outline);
    }

    /** Contour de la sélection ou de la porte consultée, visible avec le Door Selector en main. */
    private static void outline(ServerPlayerEntity player) {
        if (!player.getStackInHand(Hand.MAIN_HAND).isOf(ModItems.DOOR_SELECTOR)) return;
        String dim = DoorData.dimensionOf(player.getServerWorld());
        Corner first = FIRST.get(player.getUuid());
        BlockPos a, b;
        if (first != null && first.dimension().equals(dim)) {
            a = first.pos();
            HitResult hit = player.raycast(32, 0, false);
            b = hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? block.getBlockPos() : a;
        } else {
            UUID id = SHOWN.get(player.getUuid());
            Door door = id == null ? null : DoorData.get(player.server).doors.get(id);
            if (door == null || !door.dimension.equals(dim)) return;
            a = door.min;
            b = door.max;
        }
        double[] lo = { Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()) };
        double[] hi = { Math.max(a.getX(), b.getX()) + 1, Math.max(a.getY(), b.getY()) + 1, Math.max(a.getZ(), b.getZ()) + 1 };
        for (int axis = 0; axis < 3; axis++) {
            int u = (axis + 1) % 3, v = (axis + 2) % 3;
            double step = Math.max(0.5, (hi[axis] - lo[axis]) / 48);
            for (int corner = 0; corner < 4; corner++) {
                double[] p = lo.clone();
                if ((corner & 1) != 0) p[u] = hi[u];
                if ((corner & 2) != 0) p[v] = hi[v];
                for (double t = lo[axis]; t <= hi[axis]; t += step) {
                    p[axis] = t;
                    player.getServerWorld().spawnParticles(player, ParticleTypes.END_ROD, true,
                            p[0], p[1], p[2], 1, 0, 0, 0, 0);
                }
            }
        }
    }

    public static void reset() {
        FIRST.clear();
        LINKING.clear();
        SHOWN.clear();
        SIGNALS.clear();
    }
}
