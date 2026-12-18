package dev.kansamu.pyrion;

// Generated from tools/river-drive.cjs.
final class RiverParts {
    record Piece(net.minecraft.resources.ResourceLocation material, float x, float y, float z, float X, float Y, float Z, int faces) {}
    static final Piece[] SHAFT = {
        new Piece(Pyrion.id("block/forge/wood"), -8f, -2f, -2f, 8f, 2f, 2f, 63),
        new Piece(Pyrion.id("block/forge/rolled_bronze"), -7f, -2.5f, -2.5f, -5f, 2.5f, 2.5f, 63),
        new Piece(Pyrion.id("block/forge/rolled_bronze"), 5f, -2.5f, -2.5f, 7f, 2.5f, 2.5f, 63),
        new Piece(Pyrion.id("block/forge/lashing"), -2f, -2.3f, -2.3f, 2f, 2.3f, 2.3f, 63),
        new Piece(Pyrion.id("block/forge/ivory_slip"), -5f, 2f, -1f, -2f, 2.3f, 1f, 14),
        new Piece(Pyrion.id("block/forge/indigo"), 2f, 2f, -1f, 5f, 2.3f, 1f, 14)
    };
    static final Piece[] CRANK = {
        new Piece(Pyrion.id("block/forge/wood"), -8f, -2f, -2f, -1f, 2f, 2f, 31),
        new Piece(Pyrion.id("block/forge/rolled_bronze"), -7f, -2.5f, -2.5f, -5f, 2.5f, 2.5f, 63),
        new Piece(Pyrion.id("block/forge/indigo"), -1f, -2f, -2f, 1f, 6f, 2f, 63),
        new Piece(Pyrion.id("block/forge/reed"), 1f, -1f, -1f, 2f, 1f, 1f, 47),
        new Piece(Pyrion.id("block/forge/copper"), 1f, 3.5f, -1.5f, 2f, 6.5f, 1.5f, 63),
        new Piece(Pyrion.id("block/forge/steel_edge"), 2f, -0.65f, -0.65f, 2.42f, 0.65f, 0.65f, 47),
        new Piece(Pyrion.id("block/forge/reed"), -1.18f, 1.4f, -0.44f, -1f, 4.5f, 0.44f, 30)
    };
    static final Piece[] GRIP = {
        new Piece(Pyrion.id("block/forge/lashing"), 2.25f, 4f, -1f, 7f, 6f, 1f, 15),
        new Piece(Pyrion.id("block/forge/madder"), 7f, 3.75f, -1.25f, 7.7f, 6.25f, 1.25f, 63),
        new Piece(Pyrion.id("block/forge/copper"), 2f, 3.75f, -1.25f, 2.25f, 6.25f, 1.25f, 63),
        new Piece(Pyrion.id("block/forge/steel_edge"), 7.7f, 4.4f, -0.6f, 8f, 5.6f, 0.6f, 47),
        new Piece(Pyrion.id("block/forge/ivory_slip"), 2.7f, 5.25f, -1.16f, 3.6f, 5.8f, -1f, 55)
    };
    static final Piece[] HUB = {
        new Piece(Pyrion.id("block/forge/wood"), -8f, -2f, -2f, 8f, 2f, 2f, 63),
        new Piece(Pyrion.id("block/forge/rolled_bronze"), -7f, -2.5f, -2.5f, -5f, 2.5f, 2.5f, 31),
        new Piece(Pyrion.id("block/forge/rolled_bronze"), 5f, -2.5f, -2.5f, 7f, 2.5f, 2.5f, 47),
        new Piece(Pyrion.id("block/forge/bark"), -4f, -4f, -4f, 4f, 4f, 4f, 63),
        new Piece(Pyrion.id("block/forge/reed"), -5f, -3.5f, -3.5f, -4f, 3.5f, 3.5f, 31),
        new Piece(Pyrion.id("block/forge/reed"), 4f, -3.5f, -3.5f, 5f, 3.5f, 3.5f, 47)
    };
    static final Piece[] BUCKET = {
        new Piece(Pyrion.id("block/forge/wood"), -1.5f, 3.8f, -1.4f, 1.5f, 15f, 1.4f, 61),
        new Piece(Pyrion.id("block/forge/lashing"), -2f, 10f, -1.8f, 2f, 12f, 1.8f, 63),
        new Piece(Pyrion.id("block/forge/reed"), -3.5f, 13f, -1.6f, 3.5f, 15f, 1.6f, 61),
        new Piece(Pyrion.id("block/forge/river"), -4f, 15f, -5f, 4f, 17f, 5f, 63),
        new Piece(Pyrion.id("block/forge/wood"), -4f, 17f, -5f, 4f, 22f, -3.5f, 60),
        new Piece(Pyrion.id("block/forge/reed"), -4f, 17f, 3.5f, 4f, 19f, 5f, 14),
        new Piece(Pyrion.id("block/forge/ivory_slip"), -4f, 22f, -5f, 4f, 23f, -3.5f, 62),
        new Piece(Pyrion.id("block/forge/bark"), -6f, 14f, -5.79f, -4f, 16f, 5.79f, 63),
        new Piece(Pyrion.id("block/forge/river"), -6f, 16f, -5f, -4f, 21f, 5f, 60),
        new Piece(Pyrion.id("block/forge/reed"), -6f, 21f, -5f, -4f, 22f, 5f, 62),
        new Piece(Pyrion.id("block/forge/wave_band"), -6.5f, 16f, -4f, -6f, 21f, 4f, 31),
        new Piece(Pyrion.id("block/forge/copper"), -6.5f, 14.5f, -0.85f, -6f, 15.8f, 0.85f, 31),
        new Piece(Pyrion.id("block/forge/bark"), -3.25f, 17f, -5.3f, -2.05f, 22f, -5f, 55),
        new Piece(Pyrion.id("block/forge/copper"), -3.08f, 19.1f, -5.56f, -2.2199999999999998f, 20.25f, -5.3f, 55),
        new Piece(Pyrion.id("block/forge/bark"), 4f, 14f, -5.79f, 6f, 16f, 5.79f, 63),
        new Piece(Pyrion.id("block/forge/river"), 4f, 16f, -5f, 6f, 21f, 5f, 60),
        new Piece(Pyrion.id("block/forge/reed"), 4f, 21f, -5f, 6f, 22f, 5f, 62),
        new Piece(Pyrion.id("block/forge/wave_band"), 6f, 16f, -4f, 6.5f, 21f, 4f, 47),
        new Piece(Pyrion.id("block/forge/copper"), 6f, 14.5f, -0.85f, 6.5f, 15.8f, 0.85f, 47),
        new Piece(Pyrion.id("block/forge/bark"), 2.05f, 17f, -5.3f, 3.25f, 22f, -5f, 55),
        new Piece(Pyrion.id("block/forge/copper"), 2.2199999999999998f, 19.1f, -5.56f, 3.08f, 20.25f, -5.3f, 55),
        new Piece(Pyrion.id("block/forge/ivory_slip"), -1.55f, 8.9f, -1.47f, 1.55f, 9.5f, 1.47f, 63)
    };
    static final Piece[] CAGE = {
        new Piece(Pyrion.id("block/forge/indigo"), -3f, -3f, -3f, 3f, 3f, 3f, 63),
        new Piece(Pyrion.id("block/forge/bark"), -8f, -7f, -8f, -5f, 7f, -5f, 60),
        new Piece(Pyrion.id("block/forge/copper"), -8f, -8f, -8f, -5f, -7f, -5f, 61),
        new Piece(Pyrion.id("block/forge/copper"), -8f, 7f, -8f, -5f, 8f, -5f, 62),
        new Piece(Pyrion.id("block/forge/bark"), -8f, -7f, 5f, -5f, 7f, 8f, 60),
        new Piece(Pyrion.id("block/forge/copper"), -8f, -8f, 5f, -5f, -7f, 8f, 61),
        new Piece(Pyrion.id("block/forge/copper"), -8f, 7f, 5f, -5f, 8f, 8f, 62),
        new Piece(Pyrion.id("block/forge/bark"), 5f, -7f, -8f, 8f, 7f, -5f, 60),
        new Piece(Pyrion.id("block/forge/copper"), 5f, -8f, -8f, 8f, -7f, -5f, 61),
        new Piece(Pyrion.id("block/forge/copper"), 5f, 7f, -8f, 8f, 8f, -5f, 62),
        new Piece(Pyrion.id("block/forge/bark"), 5f, -7f, 5f, 8f, 7f, 8f, 60),
        new Piece(Pyrion.id("block/forge/copper"), 5f, -8f, 5f, 8f, -7f, 8f, 61),
        new Piece(Pyrion.id("block/forge/copper"), 5f, 7f, 5f, 8f, 8f, 8f, 62),
        new Piece(Pyrion.id("block/forge/wood"), -5f, -7.75f, -7.75f, 5f, -5.75f, -5.75f, 63),
        new Piece(Pyrion.id("block/forge/wood"), -7.75f, -7.75f, -5f, -5.75f, -5.75f, 5f, 63),
        new Piece(Pyrion.id("block/forge/wood"), -5f, -7.75f, 5.75f, 5f, -5.75f, 7.75f, 63),
        new Piece(Pyrion.id("block/forge/wood"), 5.75f, -7.75f, -5f, 7.75f, -5.75f, 5f, 63),
        new Piece(Pyrion.id("block/forge/wood"), -5f, 5.75f, -7.75f, 5f, 7.75f, -5.75f, 63),
        new Piece(Pyrion.id("block/forge/wood"), -7.75f, 5.75f, -5f, -5.75f, 7.75f, 5f, 63),
        new Piece(Pyrion.id("block/forge/wood"), -5f, 5.75f, 5.75f, 5f, 7.75f, 7.75f, 63),
        new Piece(Pyrion.id("block/forge/wood"), 5.75f, 5.75f, -5f, 7.75f, 7.75f, 5f, 63)
    };
    static final Piece[] SPINDLE = {
        new Piece(Pyrion.id("block/forge/indigo"), -4.4f, -2.6f, -2.6f, -3f, 2.6f, 2.6f, 47),
        new Piece(Pyrion.id("block/forge/reed"), -5.6f, -3.1f, -3.1f, -4.4f, 3.1f, 3.1f, 63),
        new Piece(Pyrion.id("block/forge/wood"), -7.25f, -2.25f, -2.25f, -5.6f, 2.25f, 2.25f, 31),
        new Piece(Pyrion.id("block/forge/die_face"), -8f, -1.8f, -1.8f, -7.25f, 1.8f, 1.8f, 31),
        new Piece(Pyrion.id("block/forge/copper"), -5.6f, -4.4f, -1f, -4.3999999999999995f, -3.1000000000000005f, 1f, 63),
        new Piece(Pyrion.id("block/forge/copper"), -5.6f, -1f, -4.4f, -4.3999999999999995f, 1f, -3.1000000000000005f, 63),
        new Piece(Pyrion.id("block/forge/copper"), -5.6f, 3.1f, -1f, -4.3999999999999995f, 4.4f, 1f, 63),
        new Piece(Pyrion.id("block/forge/copper"), -5.6f, -1f, 3.1f, -4.3999999999999995f, 1f, 4.4f, 63),
        new Piece(Pyrion.id("block/forge/indigo"), 3f, -2.6f, -2.6f, 4.4f, 2.6f, 2.6f, 31),
        new Piece(Pyrion.id("block/forge/reed"), 4.4f, -3.1f, -3.1f, 5.6f, 3.1f, 3.1f, 63),
        new Piece(Pyrion.id("block/forge/wood"), 5.6f, -2.25f, -2.25f, 7.25f, 2.25f, 2.25f, 47),
        new Piece(Pyrion.id("block/forge/die_face"), 7.25f, -1.8f, -1.8f, 8f, 1.8f, 1.8f, 47),
        new Piece(Pyrion.id("block/forge/copper"), 4.4f, -4.4f, -1f, 5.6000000000000005f, -3.1000000000000005f, 1f, 63),
        new Piece(Pyrion.id("block/forge/copper"), 4.4f, -1f, -4.4f, 5.6000000000000005f, 1f, -3.1000000000000005f, 63),
        new Piece(Pyrion.id("block/forge/copper"), 4.4f, 3.1f, -1f, 5.6000000000000005f, 4.4f, 1f, 63),
        new Piece(Pyrion.id("block/forge/copper"), 4.4f, -1f, 3.1f, 5.6000000000000005f, 1f, 4.4f, 63)
    };
}
