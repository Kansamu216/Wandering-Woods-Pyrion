// One texel per model unit, matching the other Lossa guardians.
const {tile} = require('./horizon-tile.cjs');
const palette = [
    0x0d1730, 0x142749, 0x1a4166, 0x27628b, 0x5394ab,
    0x90c2ca, 0xc9e1db, 0xfaf5d6, 0x71263a, 0xa13b32,
    0xd76432, 0xf59339, 0xffc654, 0xffe68a, 0xfff9c5, 0x70e0e7
];

function scales(x, y, depth, height) {
    if (y < depth) return (x + y) % 4 === 0 ? 2 : 1;
    const row = y - depth;
    const side = row / height;
    const stagger = (x + Math.floor(row / 2)) % 5;
    if (row === Math.floor(height * .43)) return x % 7 === 1 ? 15 : 6;
    if (side < .4) return stagger === 0 ? 1 : stagger === 1 ? 3 : 2;
    if (side < .7) return stagger < 2 ? 4 : 5;
    return stagger < 2 ? 6 : 7;
}

function paint(x, y) {
    const fleck = (x * 23 + y * 29 + 7 * x * y) % 17;
    if (y < 32) {
        if (x < 56) {
            if (y < 16 && x >= 26) return fleck < 6 ? 6 : 7;
            return scales(x, y, 16, 10);
        }
        if (x < 88) {
            if (y < 8 && x >= 72) return 6;
            return scales(x, y, 8, 8);
        }
        if (y < 9 && x >= 105) return 6;
        return scales(x, y, 9, 8);
    }
    if (y < 52) {
        if (x < 32) return scales(x, y - 32, 8, 6);
        if (x < 56) return scales(x, y - 32, 6, 4);
        if (x < 88) return fleck < 3 ? 6 : 7;
        // Silver bill with a cool central highlight.
        return y % 3 === 0 ? 7 : fleck > 3 ? 6 : 5;
    }
    if (y < 80) {
        if (x >= 72) return fleck < 6 ? 12 : 13;
        // Each sail ray has a dark rib and a small ocellus facing both sides.
        const ray = Math.floor(x / 10);
        const u = x % 10;
        const v = y - 55;
        const eye = Math.abs(v - (3 + ray % 2)) + Math.min(Math.abs(u - 1), Math.abs(u - 5));
        if (eye === 0) return 13;
        if (eye === 1) return 8;
        if (u === 0 || u === 6) return v > 7 ? 8 : 9;
        if (v < 2) return 12;
        return v < 7 ? (fleck < 5 ? 10 : 11) : (fleck < 3 ? 9 : 10);
    }
    if (y < 96) {
        if (x < 20) return y === 84 || y === 87 ? 11 : 0;
        if (x < 32) return fleck < 3 ? 14 : 13;
        if (x < 56) return fleck < 6 ? 2 : 1;
        if (x < 96) return (x + y) % 6 < 2 ? 2 : 3;
        return fleck < 8 ? 12 : 13;
    }
    if (x < 56) {
        const band = (2 * x + y) % 11;
        return band < 2 ? 8 : band < 4 ? 11 : fleck < 6 ? 9 : 10;
    }
    return (x + y) % 7 < 2 ? 4 : fleck < 4 ? 3 : 2;
}

tile('sunfin_marlin', palette, paint, 'entity', 128);
tile('sunfin_marlin_glow', palette, (x, y) => {
    const ink = paint(x, y);
    if (ink === 15 || ink === 14) return ink;
    if (ink === 13 && (x < 72 || y >= 80)) return ink;
    return -1;
}, 'entity', 128);
