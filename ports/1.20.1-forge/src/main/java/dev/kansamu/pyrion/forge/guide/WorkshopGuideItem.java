package dev.kansamu.pyrion.forge.guide;

import dev.kansamu.pyrion.forge.starter.SurvivalProgressionRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** The client opens the illustrated journal. Only progression is authoritative here. */
public final class WorkshopGuideItem extends Item {
    /** Shared text keys and world positions. No screen classes are resolved on the server. */
    public enum Page {
        START, SUPPLIES, FRAME, RESEARCH, WOODLAND, ELAN, SOVA, CANYON, LOSSA, TRIALS,
        STAG(new BlockPos(-104, 82, 232), new BlockPos(-104, 82, 232)),
        GOLEM(new BlockPos(-104, -38, 246), new BlockPos(-104, -38, 232)),
        GUARD(new BlockPos(23, 18, 902), new BlockPos(23, 26, 910)),
        EEL(new BlockPos(-38, -33, 990), new BlockPos(-38, -25, 998)),
        DUET(new BlockPos(-81, 38, 891), new BlockPos(-81, 46, 899)),
        HOME;

        public final String key = "guide.pyrion.forge." + name().toLowerCase(java.util.Locale.ROOT);
        public final BlockPos seal;
        public final BlockPos center;

        Page() {
            this(null, null);
        }

        Page(BlockPos seal, BlockPos center) {
            this.seal = seal;
            this.center = center;
        }
    }

    public WorkshopGuideItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.pyrion.workshop_guide.use"));
        lines.add(Component.translatable("item.pyrion.workshop_guide.hint"));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) {
            SurvivalProgressionRuntime.markGuideOpened(player);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
