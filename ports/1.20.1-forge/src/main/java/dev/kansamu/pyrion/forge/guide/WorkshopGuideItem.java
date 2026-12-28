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
        START, SUPPLIES, FRAME, RESEARCH, MELTING, STEEL,
        WOODLAND(0, 0), ELAN(-1200, 0), SOVA(-1004, 1100), CANYON(-1000, 2000), LOSSA(0, 1000),
        TRIALS,
        STAG(new BlockPos(-104, 82, 232), new BlockPos(-104, 82, 232)),
        GOLEM(new BlockPos(-104, -38, 246), new BlockPos(-104, -38, 232)),
        GUARD(new BlockPos(23, 18, 902), new BlockPos(23, 26, 910)),
        EEL(new BlockPos(-38, -33, 990), new BlockPos(-38, -25, 998)),
        DUET(new BlockPos(-81, 38, 891), new BlockPos(-81, 46, 899)),
        HOME;

        public final String key = "guide.pyrion.forge." + name().toLowerCase(java.util.Locale.ROOT);
        public final BlockPos seal;
        public final BlockPos center;
        public final BlockPos waypoint;

        Page() {
            this(null, null);
        }

        Page(BlockPos seal, BlockPos center) {
            this.seal = seal;
            this.center = center;
            this.waypoint = null;
        }

        Page(int x, int z) {
            this.seal = null;
            this.center = null;
            this.waypoint = new BlockPos(x, 64, z);
        }

        public Component body(boolean chinese) {
            if (this == RESEARCH) {
                return Component.translatableWithFallback(key + ".workshop", chinese
                        ? "挑灯木板摆四角，左右两侧各放一根木棍，做木制框架。三块木板下摆木棍、框架、木棍，做研究台。背包留一块挑灯木板，主手持药铜坩埚右击研究台。"
                        : "Frame recipe: Jadevein planks in the corners, sticks on both sides. Put three planks over stick, frame, stick. Carry a Jadevein plank and use a Copper Crucible on the table.");
            }
            if (waypoint == null) return Component.translatable(key + ".body");
            String hint = switch (this) {
                case WOODLAND -> chinese
                        ? "入林先记下回程门坐标。金点是区域参考点。找幡榕（Bannerfig），右击成熟的挂脂树瘤收取鸣脂。"
                        : "Note the return gate coordinates. Gold marks a reference point. Use ripe Resin Knots on Bannerfig trunks for Ringing Resin.";
                case ELAN -> chinese
                        ? "从原点向西走。找金穗草皮上的风羽树（Windplum），草皮下可见风蚀凝灰岩。"
                        : "Go west from the origin. Look for Windplum on Golden Turf and Windswept Tuff beneath the turf.";
                case SOVA -> chinese
                        ? "从埃兰往南偏东找索瓦冰川（sova_glacier）。用不带精准采集的镐挖松脂冰，取得冻松脂。"
                        : "Go south and slightly east from Elan to sova_glacier. Mine Resin-Flecked Ice without Silk Touch for Frozen Pine Resin.";
                case CANYON -> chinese
                        ? "从索瓦冰川向南找地热峡谷。留意泉华石旁的硫黄壳，用不带精准采集的镐挖取硫黄晶簇。"
                        : "Go south from the glacier. Look near Travertine and vents. Mine Sulfur Crust without Silk Touch for Sulfur Clusters.";
                case LOSSA -> chinese
                        ? "从原点向南进入洛萨。备好水下呼吸手段，用不带精准采集的镐挖水下珠母礁，取得潮珠。挑战入口见后页。"
                        : "Go south from the origin. Bring water breathing. Mine Nacre Reef underwater without Silk Touch for Tide Pearls. See the trial pages for seals.";
                default -> throw new IllegalStateException(name());
            };
            return Component.translatableWithFallback(key + ".atlas", "X %s   Z %s\n" + hint,
                    waypoint.getX(), waypoint.getZ());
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
