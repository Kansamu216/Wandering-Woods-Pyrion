package dev.kansamu.pyrion.forge;

import dev.kansamu.pyrion.shared.PyrionIds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PyrionIds.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PyrionForgeMachineTypeGameTests {
    private PyrionForgeMachineTypeGameTests() {
    }

    @GameTest(template = "empty", batch = "pyrion_workshop_machine_types")
    public static void variantMachinesKeepTheirRegisteredBlockEntityType(GameTestHelper test) {
        BlockPos kilnCorePos = test.absolutePos(new BlockPos(1, 1, 1));
        BlockPos blastFurnacePos = test.absolutePos(new BlockPos(3, 1, 1));
        test.getLevel().setBlockAndUpdate(kilnCorePos, PyrionForgeMachineRegistries.KILN_CORE.defaultBlockState());
        test.getLevel().setBlockAndUpdate(
                blastFurnacePos,
                PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE.defaultBlockState());

        BlockEntity kilnCore = test.getLevel().getBlockEntity(kilnCorePos);
        BlockEntity blastFurnace = test.getLevel().getBlockEntity(blastFurnacePos);
        test.assertTrue(
                kilnCore != null && kilnCore.getType() == PyrionForgeMachineRegistries.KILN_CORE_BLOCK_ENTITY,
                "kiln_core used the ordinary kiln block entity type");
        test.assertTrue(
                blastFurnace != null
                        && blastFurnace.getType() == PyrionForgeMachineRegistries.PYRION_BLAST_FURNACE_BLOCK_ENTITY,
                "pyrion_blast_furnace used the ordinary steel furnace block entity type");
        test.succeed();
    }
}
