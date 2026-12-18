package dev.kansamu.pyrion;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

final class ResearchNote extends Item {
    private static final String TOPIC = "pyrion:research_note";

    ResearchNote() {
        super(new Properties().stacksTo(1));
    }

    static boolean blank(ItemStack stack) {
        return stack.is(Pyrion.RESEARCH_NOTE.get()) && stack.getCount() == 1
                && !stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(TOPIC);
    }

    static String topic(ItemStack stack) {
        if (!stack.is(Pyrion.RESEARCH_NOTE.get())) return "";
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(TOPIC);
    }

    static ItemStack inscribe(ItemStack blank, String key) {
        var result = blank.copy();
        CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> tag.putString(TOPIC, key));
        return result;
    }

    @Override public Component getName(ItemStack stack) {
        var key = topic(stack);
        var name = super.getName(stack);
        return WorkshopKnowledge.valid(key) ? name.copy().append(" · ").append(WorkshopKnowledge.title(key)) : name;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> text, TooltipFlag flag) {
        if (stack.has(DataComponents.CUSTOM_NAME) && WorkshopKnowledge.valid(topic(stack))) {
            text.add(WorkshopKnowledge.title(topic(stack)));
        }
        text.add(Component.translatable(blank(stack) ? "pyrion.note.blank" : "pyrion.note.read")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        var key = topic(stack);
        if (player.isSpectator() || !WorkshopKnowledge.valid(key)) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer reader) {
            boolean known = WorkshopKnowledge.known(reader).contains(key);
            // A pending entry persists across death and grants the topic once its prerequisites are met.
            boolean learned = known;
            if (!known && !FieldJournal.notes(reader).getBoolean(key)) {
                learned = WorkshopKnowledge.learn(reader, key);
                stack.shrink(1);
            }
            ResearchNoteMenu.read(reader, key, learned);
            reader.playNotifySound(PyrionSounds.GUIDE_READ.get(), SoundSource.PLAYERS, .65f, 1f);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
