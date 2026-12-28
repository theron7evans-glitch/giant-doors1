package fr.giantdoors.block;

import com.mojang.serialization.MapCodec;
import fr.giantdoors.door.DoorManager;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class DoorControllerBlock extends Block {
    public static final MapCodec<DoorControllerBlock> CODEC = createCodec(DoorControllerBlock::new);
    public static final BooleanProperty LIT = Properties.LIT;
    /** Dernier niveau Redstone vu ; sauvegardé avec le bloc. */
    public static final BooleanProperty POWERED = Properties.POWERED;

    public DoorControllerBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(LIT, false).with(POWERED, false));
    }

    @Override
    protected MapCodec<DoorControllerBlock> getCodec() {
        return CODEC;
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(LIT, POWERED);
    }

    @Override
    protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        // Posé à côté d'une source déjà active : ne pas déclencher.
        if (!world.isClient && !oldState.isOf(this) && world.isReceivingRedstonePower(pos)) {
            world.setBlockState(pos, state.with(POWERED, true), Block.NOTIFY_LISTENERS);
        }
    }

    @Override
    protected void neighborUpdate(BlockState state, World world, BlockPos pos, Block sourceBlock, BlockPos sourcePos, boolean notify) {
        if (!(world instanceof ServerWorld server)) return;
        boolean powered = world.isReceivingRedstonePower(pos);
        if (powered == state.get(POWERED)) return;
        world.setBlockState(pos, state.with(POWERED, powered), Block.NOTIFY_LISTENERS);
        if (powered) DoorManager.signal(server, pos);
    }

    @Override
    protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (world instanceof ServerWorld server && !newState.isOf(this)) DoorManager.unlink(server, pos);
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
