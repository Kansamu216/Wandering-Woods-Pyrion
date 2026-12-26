package dev.kansamu.pyrion;

import net.minecraft.nbt.CompoundTag;

record WorkView(long batch, double work, int goal, double rate, long sampledAt) {
    static final WorkView IDLE = new WorkView(0, 0, 1, 0, 0);

    float fraction(long now, float partialTick) {
        double elapsed = Math.max(0.0, now - sampledAt + (double) partialTick);
        return (float) Math.clamp((work + elapsed * rate) / goal, 0.0, 1.0);
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putLong("Batch", batch);
        tag.putDouble("Work", work);
        tag.putInt("Goal", goal);
        tag.putDouble("Rate", rate);
        tag.putLong("At", sampledAt);
        return tag;
    }

    static WorkView read(CompoundTag tag) {
        return new WorkView(tag.getLong("Batch"), tag.getDouble("Work"), Math.max(1, tag.getInt("Goal")),
                Math.max(0, tag.getDouble("Rate")), tag.getLong("At"));
    }
}
