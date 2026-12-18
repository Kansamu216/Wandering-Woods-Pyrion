// Original 128px mob atlases. Larger faces retain a voxel-size pixel pitch.
const {tile} = require('./horizon-tile.cjs');

{
    const id = 'rift_eel';
    const palette = [0x14162f,0x28214a,0x504479,0x7869a2,0xb2a2cc,0xffe7c7,
                     0x263768,0x3f4f96,0x628acc,0x77ebea,0xd5fcff,0x080c23];
    function paint(x,y) {
        const spot = (x*41 + y*23 + x*y*17) % 19;
        if (x >= 84) {
            if (y < 20) return y % 5 === 1 ? 5 : 10;
            if (y < 44) return spot < 3 ? 0 : 11;
            if (y < 70) return spot < 5 ? 8 : 9;
            return spot < 8 ? 9 : 10;
        }
        if (y >= 76) return spot < 3 ? 4 : 5;
        if (y >= 40) {
            const stripe = (x + Math.floor((y-40)*.48)) % 8;
            if (stripe <= 1) return 6;
            if (stripe === 7 || y === 42) return 9;
            return spot < 5 ? 7 : 8;
        }
        // Dark scales, a lateral stripe and a pale belly.
        if (y < 11) return (x + 2 * Math.floor(y / 3)) % 7 < 2 ? 1 : 0;
        const band = (x + 2 * Math.floor(y / 3)) % 6;
        const stripe = 19 + (Math.floor(x / 3) % 2);
        if (y === stripe) return x % 9 < 6 ? 9 : 2;
        if (y > stripe + 4) return spot < 4 ? 3 : 4;
        if (y > stripe) return band === 0 ? 2 : 3;
        if (band === 0) return 0;
        return spot < 5 || band === 1 ? 2 : 1;
    }
    tile(id,palette,paint,'entity',128);
    tile(id+'_glow',palette,(x,y) => {
        if (x >= 84 && (y < 20 || y >= 70)) return paint(x,y);
        if (x < 84 && y === 19 + (Math.floor(x / 3) % 2) && x % 9 < 4) return 9;
        return -1;
    },'entity',128);
}

// An enamelled bronze diving suit. Map each surface to a 64 x 32 patch.
const sentinel = [
    0x112439,0x1a424d,0x226566,0x4c9690,0x86bbb1,
    0x573733,0x905332,0xc78945,0xf6bc65,0xffe39a,
    0x826d5a,0xb9a787,0xe4d8ad,0xffefc7,
    0x4c1a32,0x7a2c44,0xb4494c,0xdc7158,
    0x100f22,0x212333,0x39324a,0x74efd5,0xe2ffdd,0x573536
];
function enamel(x,y) {
    const n = (19*x + 23*y + x*y*5) % 31;
    const stripe = (x + 2*y) % 15;
    const row = y % 32;
    switch ((y >> 5)*2 + (x >> 6)) {
        case 0: // Old verdigris with traces of metal
            if (n < 2 && stripe < 3) return 7;
            if (row % 8 === 7) return 1;
            return stripe === 0 || n < 4 ? 3 : n > 26 ? 1 : 2;
        case 1: // hammered edges
            return stripe < 3 ? 9 : stripe < 7 || n < 7 ? 8 : n > 27 ? 6 : 7;
        case 2: // white shell plate
            return n < 4 ? 11 : stripe < 3 ? 13 : 12;
        case 3: // wine-red crest and split mantle
            return x % 6 === 1 ? 14 : x % 6 === 2 ? 17 : n < 8 ? 15 : 16;
        case 4: return n < 5 ? 20 : n > 25 ? 18 : 19;
        case 5: return stripe < 3 ? 22 : 21;
        case 6: {
            // 16 x 16 shield, depth 2. Its nautilus inlay follows the broken sea wall.
            const u = x - 9.5, v = row - 9.5;
            const r = Math.hypot(u,v);
            if (r > 7.8) return n < 4 ? 6 : 7;
            if (r > 6.9) return 9;
            const vein = (r * 2.5 - Math.atan2(v,u)*3/Math.PI + 8) % 4;
            return vein < 1.35 ? 8 : vein < 2 ? 1 : 2;
        }
        case 7: return x % 4 === 1 ? 5 : n < 4 ? 7 : 23;
    }
}
tile('lossa_guard',sentinel,enamel,'entity',128);
tile('lossa_guard_glow',sentinel,(x,y) => x >= 64 && y >= 64 && y < 96 ? enamel(x,y) : -1,'entity',128);
