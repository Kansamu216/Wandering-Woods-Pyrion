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

// Slots are permanent. Keep each crest, flank pattern and wing edge visible even in deep water.
function twin(name, colors, depth) {
    function skin(x, y) {
        const base = paint(x, y);
        if (y < 32 || (y < 52 && x < 56)) {
            // Use the local height of each unfolded torso segment to continue the lateral line.
            const row = y < 32 ? y - (x < 56 ? 16 : x < 88 ? 8 : 9) : y - (x < 32 ? 40 : 38);
            const mid = y < 32 ? (x < 56 ? 4 : 3) : x < 32 ? 2 : 1;
            const d = Math.abs(row - mid);
            if (row < 0) return base;
            if (depth) {
                // A chain of cyan lozenges against deep violet.
                const diamond = Math.abs((x + 2) % 8 - 4) + d;
                if (diamond === 2) return 13;
                if (diamond === 1) return 9;
                if (diamond === 0) return 14;
            } else {
                // A continuous gold line with pairs of rising slashes.
                if (d === 0) return 13;
                if (row < mid && (x + row) % 8 < 2) return 12;
            }
            return base === 15 ? 4 : base;
        }
        if (y < 52) return x >= 88 && y % 3 === 0 ? 13 : base;
        if (y < 80) {
            if (x >= 72) return 13;
            const rib = Math.floor(x / 10);
            const u = x % 10;
            const v = y - 55;
            if (v < 1) return 13;
            if (depth) {
                if (v === 1 || v === 4 && rib % 3 !== 0) return 12;
                return u === 0 || u === 6 ? 8 : v < 4 ? 10 : 9;
            }
            if (v === 1 || v === 2) return 12;
            if (v === 5 && rib > 0 && rib < 6) return 13;
            return base;
        }
        if (y < 96) {
            if (x < 20) return base === 11 ? 12 : 0;
            if (x < 32) return 14;
            if (x < 56) return y === 86 ? 12 : base;
            if (x < 96) return (x + Math.floor(y / 2)) % 5 < 2 ? 12 : 9;
            return 13;
        }
        if (y >= 110) return x >= 32 ? 14 : y % 4 === 0 || x % 3 === 0 ? 12 : 9;
        if (x < 56) return (x + y) % (depth ? 6 : 10) < 2 ? 12 : base;
        return y === 102 || x % 9 === 2 ? 12 : base;
    }

    const id = 'sunfin_marlin_' + name;
    tile(id, colors, skin, 'entity', 128);
    tile(id + '_glow', colors, (x, y) => {
        const ink = skin(x, y);
        return ink >= 12 ? ink : -1;
    }, 'entity', 128);
}

twin('surge', [
    0x27112b, 0x502337, 0x8e372f, 0xc96128, 0xe78738, 0xf7bc65, 0xffde9a, 0xfff2ce,
    0x7b1f28, 0xb03222, 0xd84b18, 0xf87a17, 0xff8119, 0xffc345, 0xfff2a3
], false);
twin('depth', [
    0x0c0d2f, 0x14163e, 0x212663, 0x354995, 0x456cbd, 0x6675bd, 0x8c99d8, 0xb2ccf9,
    0x251651, 0x383d96, 0x295bc0, 0x2e8ed0, 0x059af5, 0x1ae7ff, 0x9afafa
], true);
