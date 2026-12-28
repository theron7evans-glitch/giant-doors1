package fr.giantdoors.item;

import fr.giantdoors.door.DoorManager;
import java.util.List;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

public class DoorSelectorItem extends Item {
    public DoorSelectorItem(Settings settings) {
        super(settings);
    }

    /** Accroupi + clic droit dans le vide : annuler. */
    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        if (user.isSneaking() && user instanceof ServerPlayerEntity player) DoorManager.cancel(player);
        return TypedActionResult.success(user.getStackInHand(hand), world.isClient);
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("item.giantdoors.door_selector.tooltip").formatted(Formatting.GRAY));
    }
}
