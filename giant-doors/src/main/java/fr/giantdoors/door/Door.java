package fr.giantdoors.door;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.math.BlockPos;

public class Door {
    public enum Mode { SWING, VERTICAL, SLIDING }
    public enum Phase { CLOSED, OPENING, OPEN, CLOSING }

    public final UUID id;
    public final String dimension;
    public final BlockPos min, max;
    /** Positions des blocs quand la porte est fermée. */
    public final List<BlockPos> blocks = new ArrayList<>();
    /** Contenu en transit : sauvegardé pour ne rien perdre pendant une animation. */
    public final List<Moving> moving = new ArrayList<>();
    public String name = "Porte";
    public Mode mode = Mode.SWING;
    public Phase phase = Phase.CLOSED;
    /** Battants : sens d'ouverture inversé. Vertical : descend. */
    public boolean reversed;
    public int distance, openTicks = 60, closeTicks = 60;
    public BlockPos controller;

    public Door(UUID id, String dimension, BlockPos min, BlockPos max) {
        this.id = id;
        this.dimension = dimension;
        this.min = min;
        this.max = max;
    }

    public boolean isMoving() { return phase == Phase.OPENING || phase == Phase.CLOSING; }

    private boolean alongX() { return max.getX() - min.getX() >= max.getZ() - min.getZ(); }

    private boolean leftHalf(BlockPos p) {
        int along = alongX() ? p.getX() : p.getZ();
        int lo = alongX() ? min.getX() : min.getZ();
        int hi = alongX() ? max.getX() : max.getZ();
        return along <= Math.floorDiv(lo + hi, 2);
    }

    private int swing() { return reversed ? -1 : 1; }

    private int face() {
        if (alongX()) return swing() > 0 ? max.getZ() : min.getZ();
        return swing() > 0 ? max.getX() : min.getX();
    }

    /** Sens horaire (vu de dessus) pour le battant contenant cette position fermée. */
    public boolean clockwise(BlockPos closed) {
        boolean cw = leftHalf(closed) == (swing() > 0);
        return alongX() ? cw : !cw;
    }

    /** Centre de la colonne servant de charnière (x, z). */
    public double[] pivot(BlockPos closed) {
        boolean left = leftHalf(closed);
        int x = alongX() ? (left ? min.getX() : max.getX()) : face();
        int z = alongX() ? face() : (left ? min.getZ() : max.getZ());
        return new double[] { x + 0.5, z + 0.5 };
    }

    public BlockPos openPos(BlockPos p) {
        if (mode == Mode.VERTICAL) return p.up(reversed ? -distance : distance);
        boolean x = alongX(), left = leftHalf(p);
        if (mode == Mode.SLIDING) {
            int d = left ? -distance : distance;
            return x ? p.add(d, 0, 0) : p.add(0, 0, d);
        }
        int lo = x ? min.getX() : min.getZ(), hi = x ? max.getX() : max.getZ();
        int u = left ? (x ? p.getX() : p.getZ()) - lo : hi - (x ? p.getX() : p.getZ());
        int v = ((x ? p.getZ() : p.getX()) - face()) * swing();
        int along = left ? lo - v : hi + v;
        int normal = face() + swing() * u;
        return x ? new BlockPos(along, p.getY(), normal) : new BlockPos(normal, p.getY(), along);
    }

    public record Moving(BlockPos closed, BlockPos from, BlockPos to, NbtCompound state, NbtCompound endState, NbtCompound data) {
        NbtCompound write() {
            NbtCompound n = new NbtCompound();
            n.putLong("closed", closed.asLong());
            n.putLong("from", from.asLong());
            n.putLong("to", to.asLong());
            n.put("state", state);
            n.put("end", endState);
            if (data != null) n.put("data", data);
            return n;
        }

        static Moving read(NbtCompound n) {
            return new Moving(BlockPos.fromLong(n.getLong("closed")), BlockPos.fromLong(n.getLong("from")),
                    BlockPos.fromLong(n.getLong("to")), n.getCompound("state"), n.getCompound("end"),
                    n.contains("data") ? n.getCompound("data") : null);
        }
    }

    public NbtCompound write() {
        NbtCompound n = new NbtCompound();
        n.putUuid("id", id);
        n.putString("dimension", dimension);
        n.putLong("min", min.asLong());
        n.putLong("max", max.asLong());
        n.putString("name", name);
        n.putString("mode", mode.name());
        n.putString("phase", phase.name());
        n.putBoolean("reversed", reversed);
        n.putInt("distance", distance);
        n.putInt("openTicks", openTicks);
        n.putInt("closeTicks", closeTicks);
        if (controller != null) n.putLong("controller", controller.asLong());
        n.putLongArray("blocks", blocks.stream().mapToLong(BlockPos::asLong).toArray());
        NbtList list = new NbtList();
        moving.forEach(m -> list.add(m.write()));
        n.put("moving", list);
        return n;
    }

    public static Door read(NbtCompound n) {
        Door d = new Door(n.getUuid("id"), n.getString("dimension"),
                BlockPos.fromLong(n.getLong("min")), BlockPos.fromLong(n.getLong("max")));
        d.name = n.getString("name");
        d.mode = Mode.valueOf(n.getString("mode"));
        d.phase = Phase.valueOf(n.getString("phase"));
        d.reversed = n.getBoolean("reversed");
        d.distance = n.getInt("distance");
        d.openTicks = n.getInt("openTicks");
        d.closeTicks = n.getInt("closeTicks");
        if (n.contains("controller")) d.controller = BlockPos.fromLong(n.getLong("controller"));
        for (long l : n.getLongArray("blocks")) d.blocks.add(BlockPos.fromLong(l));
        NbtList list = n.getList("moving", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < list.size(); i++) d.moving.add(Moving.read(list.getCompound(i)));
        return d;
    }
}
