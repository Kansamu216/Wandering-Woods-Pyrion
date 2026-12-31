package dev.kansamu.pyrion;

import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Create is compile-only. Cookery 1.8 is runtime-only, including on the dedicated server. */
@EventBusSubscriber(modid = Pyrion.ID)
final class CreateKitchen {
    private static final String MOD = "kaleidoscope_cookery";
    private static final ResourceLocation POT = ResourceLocation.fromNamespaceAndPath(MOD, "pot");
    private static final String BATCH = "pyrion:kitchen_batch";
    private static final String HELD = "pyrion:kitchen_remaining";
    private static final String NEXT = "pyrion:kitchen_next";
    private static final String INPUT = "pyrion:kitchen_input";
    private static final String PAID_OIL = "pyrion:kitchen_oil";
    private static final String BOWL_SLOT = "pyrion:kitchen_bowl_slot";
    private static final int EMPTY = 0, COOKING = 1, FINISHED = 2;
    private final boolean withCreate = Pyrion.withCreate();
    private final Map<ServerLevel, Set<BlockPos>> pots = new WeakHashMap<>();

    private final List<BlockEntity> paused = new ArrayList<>();

    // CreateDrive registers the powered path. Keep paid pots paused after an offline uninstall.
    @SubscribeEvent
    public static void protectWithoutCreate(FMLCommonSetupEvent event) {
        if (!Pyrion.withCreate()) event.enqueueWork(CreateKitchen::register);
    }

    static void register() {
        if (!net.neoforged.fml.ModList.get().isLoaded(MOD)) return;
        try {
            var kitchen = new CreateKitchen();
            NeoForge.EVENT_BUS.addListener(kitchen::load);
            NeoForge.EVENT_BUS.addListener(kitchen::unload);
            NeoForge.EVENT_BUS.addListener(kitchen::changed);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, kitchen::beforeBreak);
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, kitchen::harvest);
            NeoForge.EVENT_BUS.addListener(kitchen::tick);
            NeoForge.EVENT_BUS.addListener(kitchen::afterTick);
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            com.mojang.logging.LogUtils.getLogger().warn("Cookery automation unavailable", unavailable);
        }
    }

    private static final String ROOT = "com.github.ysbbbbbb.kaleidoscopecookery.";
    private final Class<?> potClass = Class.forName(ROOT + "blockentity.kitchen.PotBlockEntity", false, getClass().getClassLoader());
    private final Constructor<?> input = Class.forName(ROOT + "crafting.container.SimpleInput", false,
            getClass().getClassLoader()).getConstructor(List.class);
    private final Method carrier = Class.forName(ROOT + "crafting.recipe.PotRecipe", false,
            getClass().getClassLoader()).getMethod("carrier");
    private final Method heat = potClass.getMethod("hasHeatSource", Level.class);
    private final Method status = potClass.getMethod("getStatus");
    private final Method empty = potClass.getMethod("isEmpty");
    private final Method oil = potClass.getMethod("canInsertOil", ItemStack.class);
    private final Method insert = potClass.getMethod("absorbIngredient", Level.class, ItemStack.class);
    private final Method inputs = potClass.getMethod("getInputs");
    private final Method container = Class.forName(ROOT + "util.ItemUtils", false,
            getClass().getClassLoader()).getMethod("getContainerItem", ItemStack.class);
    private final Method reset = potClass.getMethod("reset");
    private final Method accepts = potClass.getMethod("canInsertIngredient", ItemStack.class);
    private final Method stir = potClass.getMethod("stirFryByRedstone", Level.class);
    private final Method result = potClass.getMethod("getResult");
    private final Method serve = potClass.getMethod("takeOutProductByDispenser", Level.class, ItemStack.class);
    private final Field remaining = potClass.getDeclaredField("currentTick");
    private final Field turns = potClass.getDeclaredField("stirFryCount");

    private CreateKitchen() throws ReflectiveOperationException {
        if (!remaining.trySetAccessible() || !turns.trySetAccessible()) throw new IllegalAccessException();
    }

    // Only inspect existing block entity positions on chunk load. Never request neighbouring chunks here.
    private void load(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        var block = BuiltInRegistries.BLOCK.getOptional(POT).orElse(null);
        if (block == null) return;
        for (var pos : chunk.getBlockEntitiesPos()) {
            if (!chunk.getBlockState(pos).is(block)) continue;
            track(level, pos);
            // CHECK also unpacks pending NBT. Promotion can happen after LevelTickEvent.Pre.
            var pot = chunk.getBlockEntity(pos);
            if (!potClass.isInstance(pot) || !pot.getPersistentData().contains(BATCH)) continue;
            try {
                guardClock(pot, chunk);
            } catch (ReflectiveOperationException failure) {
                com.mojang.logging.LogUtils.getLogger().error("Cannot guard kitchen clock at {}", pos, failure);
            }
        }
    }

    private void unload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var positions = pots.get(level);
        if (positions == null || positions.isEmpty()) return;
        var chunk = event.getChunk().getPos();
        positions.removeIf(pos -> (pos.getX() >> 4) == chunk.x && (pos.getZ() >> 4) == chunk.z);
    }

    private void changed(BlockEvent.NeighborNotifyEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.getState().isAir()
                || !event.getState().is(BuiltInRegistries.BLOCK.get(POT))) return;
        var pos = event.getPos();
        track(level, pos);
        // Manual take-out resets the pot and notifies neighbours synchronously. Retire
        // its payment before another recipe can start at the same position this tick.
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        var pot = chunk == null ? null : chunk.getBlockEntity(pos);
        if (!potClass.isInstance(pot) || !pot.getPersistentData().contains(BATCH)) return;
        try {
            if ((int) status.invoke(pot) == EMPTY) {
                clearBatch(pot);
                chunk.setUnsaved(true);
            }
        } catch (ReflectiveOperationException failure) {
            com.mojang.logging.LogUtils.getLogger().error("Cannot check kitchen reset at {}", pos, failure);
        }
    }

    private void track(ServerLevel level, BlockPos pos) {
        pots.computeIfAbsent(level, ignored -> new HashSet<>()).add(pos.immutable());
    }

    private void tick(LevelTickEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var positions = pots.get(level);
        if (positions == null || positions.isEmpty()) return;
        // Cookery invokes neighbour callbacks synchronously when changing oil state.
        for (var pos : List.copyOf(positions)) {
            // A transient cache miss during promotion must not forget a paid batch.
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) continue;
            var pot = chunk.getBlockEntity(pos);
            if (!potClass.isInstance(pot) || (!withCreate && !pot.getPersistentData().contains(BATCH))) {
                positions.remove(pos);
                continue;
            }
            try {
                if (ticking(level, chunk, pos)) {
                    process(level, pos, pot, chunk);
                } else if (pot.getPersistentData().contains(BATCH)) {
                    // The chunk may re-enter ticking range between Pre and the pot ticker.
                    guardClock(pot, chunk);
                }
            } catch (ReflectiveOperationException failure) {
                positions.remove(pos);
                com.mojang.logging.LogUtils.getLogger().error("Cookery automation failed at {}", pos, failure);
            }
        }
    }

    // A heated pot decrements before testing for completion/burning. Keep its temporary
    // counter away from zero and the five-tick refresh cadence, then restore the exact
    // counter after block entities tick. NeoForgeData also survives a save between events.
    private void guardClock(BlockEntity pot, LevelChunk chunk) throws ReflectiveOperationException {
        int phase = (int) status.invoke(pot);
        if (phase != COOKING && phase != FINISHED) return;
        var data = pot.getPersistentData();
        if (!data.contains(HELD)) {
            data.putInt(HELD, Math.max(1, remaining.getInt(pot)));
            // Only private bookkeeping changed. Avoid neighbour callbacks during chunk load.
            chunk.setUnsaved(true);
        }
        int ticks = Math.max(1, data.getInt(HELD));
        remaining.setInt(pot, ticks + (ticks % 5 == 0 ? 2 : 1));
    }

    private void afterTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel) || paused.isEmpty()) return;
        for (var pot : paused) {
            if (pot.isRemoved() || !pot.getPersistentData().contains(HELD)) continue;
            try {
                int phase = (int) status.invoke(pot);
                if (phase == COOKING || phase == FINISHED)
                    remaining.setInt(pot, pot.getPersistentData().getInt(HELD));
            } catch (ReflectiveOperationException failure) {
                com.mojang.logging.LogUtils.getLogger().error("Cannot restore kitchen clock at {}", pot.getBlockPos(), failure);
            }
        }
        paused.clear();
    }

    // Keep Create's classes out of verification when only Cookery is installed.
    private static final class Mixer {
        private static boolean powered(ServerLevel level, BlockPos pos) {
            if (!level.isEmptyBlock(pos.above())
                    || !(level.getBlockEntity(pos.above(2)) instanceof MechanicalMixerBlockEntity mixer)
                    || mixer.isRemoved() || !mixer.hasNetwork() || mixer.isOverStressed()) return false;
            float speed = mixer.getSpeed();
            return Float.isFinite(speed) && speed != 0 && mixer.isSpeedRequirementFulfilled();
        }

        // Use Create's own descent and return strokes. Hold just before its basin recipe
        // tick while Cookery owns the pan. An interrupted stroke can finish on its own.
        private static void stirMotion(ServerLevel level, BlockPos pos, boolean mixing) {
            if (!(level.getBlockEntity(pos.above(2)) instanceof MechanicalMixerBlockEntity mixer)) return;
            if (!mixing) {
                if (mixer.running && mixer.runningTicks <= 20) {
                    mixer.runningTicks = Math.max(21, 40 - mixer.runningTicks);
                    mixer.sendData();
                }
                return;
            }
            if (!mixer.running || mixer.runningTicks > 20) {
                mixer.runningTicks = mixer.running ? Math.max(0, 40 - mixer.runningTicks) : 0;
                mixer.running = true;
                mixer.sendData();
            }
            if (mixer.runningTicks == 20) mixer.runningTicks = 19;
        }
    }

    private static boolean ticking(ServerLevel level, LevelChunk chunk, BlockPos pos) {
        return chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING)
                && level.shouldTickBlocksAt(pos) && level.areEntitiesLoaded(chunk.getPos().toLong())
                && level.getWorldBorder().isWithinBounds(pos);
    }

    static BarrelBlockEntity barrel(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk != null && ticking(level, chunk, pos)
                && chunk.getBlockEntity(pos) instanceof BarrelBlockEntity barrel
                && !barrel.isRemoved() && barrel.getLootTable() == null ? barrel : null;
    }

    // Existing west-to-east kitchens keep priority. A sideways pan with its
    // barrels north/south takes supplies on the cook's left. Do not switch
    // the paid batch to another pair when its containers unload or are moved.
    private static Direction intake(ServerLevel level, BlockPos pos, BlockEntity pot, boolean active) {
        if (active) {
            return switch (pot.getPersistentData().getString(INPUT)) {
                case "north" -> Direction.NORTH;
                case "south" -> Direction.SOUTH;
                default -> Direction.WEST;
            };
        }
        var front = pot.getBlockState().getOptionalValue(
                net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING)
                .orElse(Direction.SOUTH);
        if (front.getAxis() != Direction.Axis.X || !level.hasChunkAt(pos.west()) || !level.hasChunkAt(pos.east())
                || level.getBlockState(pos.west()).is(net.minecraft.world.level.block.Blocks.BARREL)
                || level.getBlockState(pos.east()).is(net.minecraft.world.level.block.Blocks.BARREL)) return Direction.WEST;
        return front.getClockWise();
    }

    private void process(ServerLevel level, BlockPos pos, BlockEntity pot, LevelChunk chunk) throws ReflectiveOperationException {
        var data = pot.getPersistentData();
        boolean active = data.contains(BATCH);
        if (!active && (level.getGameTime() + pos.asLong()) % 10 != 0) return;
        int phase = (int) status.invoke(pot);
        if (!active && phase != EMPTY) return;
        var dish = active ? (ItemStack) result.invoke(pot) : ItemStack.EMPTY;
        if (active && ((phase != COOKING && phase != FINISHED) || !data.getString(BATCH).equals(region(dish)))) {
            clearBatch(pot);
            pot.setChanged();
            return;
        }
        if (!withCreate) {
            guardClock(pot, chunk);
            paused.add(pot);
            return;
        }
        // A stove may relight after Pre. Cold pots need the same guard as unpowered ones.
        boolean running = (boolean) heat.invoke(pot, level) && Mixer.powered(level, pos);
        var side = running ? intake(level, pos, pot, active) : Direction.WEST;
        var from = running ? barrel(level, pos.relative(side)) : null;
        var to = running ? barrel(level, pos.relative(side.getOpposite())) : null;
        int bowl = to == null ? -1 : bowlSlot(from);
        if (!active) {
            if (bowl >= 0 && (boolean) empty.invoke(pot)) {
                start(level, pot, from, to, bowl);
                if (data.contains(BATCH)) data.putString(INPUT, side.getName());
            }
            return;
        }

        int slot = bowl < 0 ? -1 : space(to, dish);
        if (slot >= 0 && phase == COOKING) {
            if (data.contains(HELD)) {
                remaining.setInt(pot, Math.max(1, data.getInt(HELD)));
                data.remove(HELD);
                chunk.setUnsaved(true);
            }
            Mixer.stirMotion(level, pos, remaining.getInt(pot) > 20);
            if (turns.getInt(pot) > 0 && (level.getGameTime() % 10 == 0 || remaining.getInt(pot) <= turns.getInt(pot)))
                stir.invoke(pot, level);
            return;
        }
        // The dispenser API consumes one actual bowl and resets the pot. Never copy the recipe as output.
        var product = slot < 0 ? ItemStack.EMPTY : (ItemStack) serve.invoke(pot, level, from.getItem(bowl));
        if (product.isEmpty()) {
            Mixer.stirMotion(level, pos, false);
            guardClock(pot, chunk);
            paused.add(pot);
            return;
        }
        from.setChanged();
        var existing = to.getItem(slot);
        if (existing.isEmpty()) to.setItem(slot, product);
        else existing.grow(product.getCount());
        to.setChanged();
        clearBatch(pot);
        pot.setChanged();
    }

    private static void clearBatch(BlockEntity pot) {
        var data = pot.getPersistentData();
        data.remove(BATCH);
        data.remove(INPUT);
        data.remove(HELD);
        data.remove(PAID_OIL);
        data.remove(BOWL_SLOT);
    }

    private static int bowlSlot(BarrelBlockEntity from) {
        if (from != null) {
            for (int i = 0; i < from.getContainerSize(); i++) {
                var stack = from.getItem(i);
                if (!stack.isEmpty() && stack.is(Items.BOWL)) return i;
            }
        }
        return -1;
    }

    // A refunded rice bowl or an unserved dish must have a real bowl before removal.
    // Leave the whole batch in place if it cannot be recovered. Never pay on a preview.
    private void beforeBreak(BlockEvent.BreakEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)
                || !event.getState().is(BuiltInRegistries.BLOCK.get(POT))
                || !(event.getPlayer() instanceof ServerPlayer player)
                || player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) return;
        var pos = event.getPos();
        var pot = level.getBlockEntity(pos);
        if (!potClass.isInstance(pot) || !pot.getPersistentData().contains(BATCH)) return;
        try {
            if (!level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)
                    || !event.getState().canHarvestBlock(level, pos, player)
                    || recovery(level, pos, event.getState(), pot) == null) event.setCanceled(true);
        } catch (ReflectiveOperationException failure) {
            event.setCanceled(true);
            com.mojang.logging.LogUtils.getLogger().error("Cannot check kitchen at {}", pos, failure);
        }
    }

    // Only settle the removed instance alongside Cookery's ordinary empty pot drop.
    private void harvest(BlockDropsEvent event) {
        if (event.isCanceled() || !(event.getBreaker() instanceof ServerPlayer player)
                || player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL
                || !potClass.isInstance(event.getBlockEntity())) return;
        var pot = event.getBlockEntity();
        var level = event.getLevel();
        if (!pot.isRemoved() || !pot.getPersistentData().contains(BATCH)
                || !event.getState().is(BuiltInRegistries.BLOCK.get(POT))
                || !level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)
                || event.getDrops().size() != 1 || !ItemStack.matches(event.getDrops().getFirst().getItem(),
                        event.getState().getBlock().asItem().getDefaultInstance())) return;
        try {
            var pos = event.getPos();
            var plan = recovery(level, pos, event.getState(), pot);
            if (plan == null) return;
            if (plan.slot() >= 0 && !plan.from().removeItem(plan.slot(), 1).is(Items.BOWL)) return;
            clearBatch(pot);
            for (var stack : plan.drops()) {
                var drop = new ItemEntity(level, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, stack);
                drop.setDefaultPickUpDelay();
                event.getDrops().add(drop);
            }
        } catch (ReflectiveOperationException failure) {
            com.mojang.logging.LogUtils.getLogger().error("Cannot recover kitchen at {}", event.getPos(), failure);
        }
    }

    private record Recovery(List<ItemStack> drops, BarrelBlockEntity from, int slot) {}

    @SuppressWarnings("unchecked")
    private Recovery recovery(ServerLevel level, BlockPos pos, BlockState state, BlockEntity pot)
            throws ReflectiveOperationException {
        var data = pot.getPersistentData();
        int phase = (int) status.invoke(pot);
        if (phase != COOKING && phase != FINISHED) return null;
        var dish = (ItemStack) result.invoke(pot);
        var batch = data.getString(BATCH);
        if (dish.getCount() != 1 || !batch.equals(region(dish))
                || CulinarySeasoning.DISHES.stream().noneMatch(entry -> entry.region().equals(batch))) return null;

        var drops = new ArrayList<ItemStack>();
        ItemStack needsBowl = ItemStack.EMPTY;
        if (phase == COOKING) {
            // Result is populated at the first stir. Only the actual inputs are recoverable.
            var contents = (List<ItemStack>) inputs.invoke(pot);
            int refunded = data.contains(BOWL_SLOT) ? data.getInt(BOWL_SLOT) : -1;
            for (int i = 0; i < contents.size(); i++) {
                var stack = contents.get(i);
                if (stack.isEmpty()) continue;
                if (stack.getCount() != 1) return null;
                var vessel = container.invoke(null, stack);
                if (i == refunded || vessel == Items.BOWL) {
                    if (!needsBowl.isEmpty()) return null;
                    needsBowl = stack.copy();
                } else if (vessel == Items.AIR) {
                    drops.add(stack.copy());
                } else return null;
            }
            if (data.contains(BOWL_SLOT) && needsBowl.isEmpty()) return null;
            // Older batches have no record of the oil item. Never infer it from a tag.
            var fat = ItemStack.parseOptional(level.registryAccess(), data.getCompound(PAID_OIL));
            if (fat.getCount() == 1) drops.add(fat);
        }
        // The rice bowl was already returned. A finished serving likewise still
        // owes one bowl. Never charge the output barrel or the breaking player.
        if (phase == COOKING && needsBowl.isEmpty()) return new Recovery(drops, null, -1);
        var from = barrel(level, pos.relative(intake(level, pos, pot, true)));
        int slot = bowlSlot(from);
        if (slot < 0) return null;
        if (phase == FINISHED) {
            if (turns.getInt(pot) != 0) return null;
            // reset() writes block state. Check serving on a detached copy so
            // Cookery cannot touch air or a replacement at the old position.
            var registry = level.registryAccess();
            var detached = BlockEntity.loadStatic(pos, state, pot.saveWithFullMetadata(registry), registry);
            if (!potClass.isInstance(detached) || detached.hasLevel()) return null;
            var bowl = from.getItem(slot).copyWithCount(1);
            needsBowl = (ItemStack) serve.invoke(detached, level, bowl);
            if (!bowl.isEmpty() || !ItemStack.matches(needsBowl, dish)) return null;
        }
        drops.add(needsBowl);
        return new Recovery(drops, from, slot);
    }

    private static String region(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString("pyrion_region");
    }

    private static int space(BarrelBlockEntity to, ItemStack dish) {
        int emptySlot = -1;
        for (int i = 0; i < to.getContainerSize(); i++) {
            var stack = to.getItem(i);
            if (stack.isEmpty()) {
                if (emptySlot < 0) emptySlot = i;
            } else if (ItemStack.isSameItemSameComponents(stack, dish)
                    && stack.getCount() < Math.min(stack.getMaxStackSize(), to.getMaxStackSize())) return i;
        }
        return emptySlot;
    }

    private static int find(BarrelBlockEntity from, Ingredient ingredient, int[] reserved) {
        for (int i = 0; i < from.getContainerSize(); i++) {
            var stack = from.getItem(i);
            if (stack.getCount() > reserved[i] && ingredient.test(stack)) return i;
        }
        return -1;
    }

    @SuppressWarnings("unchecked")
    private void start(ServerLevel level, BlockEntity pot, BarrelBlockEntity from, BarrelBlockEntity to, int bowl)
            throws ReflectiveOperationException {
        int fat = -1;
        for (int i = 0; i < from.getContainerSize(); i++) {
            if (i != bowl && !from.getItem(i).isEmpty() && (boolean) oil.invoke(pot, from.getItem(i))) {
                fat = i;
                break;
            }
        }
        if (fat < 0) return;
        var manager = level.getRecipeManager();
        var data = pot.getPersistentData();
        var dishes = CulinarySeasoning.DISHES;
        for (int offset = 0; offset < dishes.size(); offset++) {
            int index = Math.floorMod(data.getInt(NEXT) + offset, dishes.size());
            var entry = dishes.get(index);
            var id = entry.recipeId();
            var holder = manager.byKey(id).orElse(null);
            if (holder == null || !carrier.getDeclaringClass().isInstance(holder.value())) continue;
            var recipe = holder.value();
            var dish = recipe.getResultItem(level.registryAccess());
            if (dish.getCount() != 1 || !entry.region().equals(region(dish)) || space(to, dish) < 0
                    || !((Ingredient) carrier.invoke(recipe)).test(from.getItem(bowl))) continue;

            var reserved = new int[from.getContainerSize()];
            reserved[bowl]++;
            reserved[fat]++;
            var ingredients = recipe.getIngredients();
            var stacks = NonNullList.withSize(ingredients.size(), ItemStack.EMPTY);
            int count = 0;
            boolean complete = true;
            for (var ingredient : ingredients) {
                if (ingredient.isEmpty()) continue;
                int slot = find(from, ingredient, reserved);
                if (slot < 0) {
                    complete = false;
                    break;
                }
                reserved[slot]++;
                stacks.set(count++, from.getItem(slot).copyWithCount(1));
            }
            if (!complete || count == 0) continue;
            var type = (RecipeType<Recipe<RecipeInput>>) recipe.getType();
            var match = manager.getRecipeFor(type, (RecipeInput) input.newInstance(stacks), level);
            if (match.isEmpty() || !match.get().id().equals(id)) continue;

            // Cookery drops the cooked_rice bowl above the pot (or loses it with doTileDrops off).
            // Reserve a slot after payment, including slots emptied by this batch. Keep the
            // serving bowl in the barrel until the dispenser actually consumes it.
            reserved[bowl]--;
            int rice = -1;
            for (int i = 0; i < count; i++) {
                if (container.invoke(null, stacks.get(i)) == Items.BOWL) {
                    if (rice >= 0) { complete = false; break; }
                    rice = i;
                }
            }
            if (!complete) continue;
            int refund = -1;
            if (rice >= 0) {
                refund = space(from, Items.BOWL.getDefaultInstance());
                if (refund < 0) {
                    for (int i = 0; i < reserved.length; i++) {
                        if (reserved[i] == from.getItem(i).getCount()) {
                            refund = i;
                            break;
                        }
                    }
                }
                if (refund < 0) continue;
            }

            // Cookery can only check its blocklist on an oiled pot. Stage the batch synchronously
            // and debit the reserved slots only after the entire batch has been accepted.
            if (!(boolean) insert.invoke(pot, level, from.getItem(fat).copyWithCount(1))) return;
            for (int i = 0; i < count; i++) {
                if (!(boolean) accepts.invoke(pot, stacks.get(i))) {
                    reset.invoke(pot);
                    return;
                }
            }
            for (int i = 0; i < count; i++) {
                // Only the bowl-bearing ingredient uses the live, validated input slot.
                // absorbIngredient would also spawn a second bowl. The first stir syncs all slots.
                if (i == rice) {
                    ((List<ItemStack>) inputs.invoke(pot)).set(i, stacks.get(i));
                } else if (!(boolean) insert.invoke(pot, level, stacks.get(i))) {
                    reset.invoke(pot);
                    return;
                }
            }
            // The first stir actually selects the recipe. A failed start must leave
            // neither a paid batch nor a second set of ingredients in the pot.
            if (!(boolean) stir.invoke(pot, level) || (int) status.invoke(pot) != COOKING
                    || !ItemStack.matches((ItemStack) result.invoke(pot), dish)) {
                reset.invoke(pot);
                return;
            }
            // Cookery only retains a boolean for oil. Keep the actual debit, including components.
            ItemStack paidOil = ItemStack.EMPTY;
            for (int i = 0; i < reserved.length; i++) {
                if (reserved[i] <= 0) continue;
                var removed = from.removeItem(i, reserved[i]);
                if (i == fat) paidOil = removed;
            }
            if (refund >= 0) {
                var target = from.getItem(refund);
                if (target.isEmpty()) from.setItem(refund, Items.BOWL.getDefaultInstance());
                else target.grow(1);
                from.setChanged();
            }
            clearBatch(pot);
            if (!paidOil.isEmpty()) data.put(PAID_OIL, paidOil.copyWithCount(1).save(level.registryAccess()));
            if (rice >= 0) data.putInt(BOWL_SLOT, rice);
            data.putString(BATCH, entry.region());
            data.putInt(NEXT, (index + 1) % dishes.size());
            pot.setChanged();
            return;
        }
    }
}
