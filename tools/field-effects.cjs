// Run from the project root with node tools/field-effects.cjs.
// WorkshopParticle, PipeGlint and GroveFirefly multiply the sprite by
// their own animated RGB. Give those sprites white ink and vary coverage.
const fs = require('node:fs');
const zlib = require('node:zlib');
const {root, writeTile} = require('./field-pixels.cjs');

function chunk(type, bytes) {
    const packet = Buffer.alloc(12 + bytes.length);
    packet.writeUInt32BE(bytes.length);
    packet.write(type, 4);
    bytes.copy(packet, 8);
    packet.writeUInt32BE(zlib.crc32(packet.subarray(4, -4)), packet.length - 4);
    return packet;
}

function rgba(name, size, sample) {
    const header = Buffer.alloc(13);
    header.writeUInt32BE(size, 0);
    header.writeUInt32BE(size, 4);
    header[8] = 8;
    header[9] = 6;
    const stride = 4 * size + 1;
    const scanlines = Buffer.alloc(stride * size);
    for (let y = 0; y < size; y++) {
        for (let x = 0; x < size; x++) {
            const [color, opacity] = sample(x, y);
            const alpha = Math.round(opacity);
            if (alpha < 0 || alpha > 255 || !Number.isFinite(alpha)) throw Error(name + ' invalid alpha');
            scanlines.writeUInt32BE(color * 256 + alpha, y * stride + 4 * x + 1);
        }
    }
    const png = Buffer.concat([
        Buffer.from('89504e470d0a1a0a', 'hex'),
        chunk('IHDR', header),
        chunk('IDAT', zlib.deflateSync(scanlines)),
        chunk('IEND', Buffer.alloc(0))
    ]);
    fs.writeFileSync(root + 'textures/' + name + '.png', png);
}

function stamp(name, rows, colors) {
    writeTile(name, rows.trim().replaceAll('.', ' ').split('\n'), colors);
}

function mask(name, size, left, top, drawing, glow = 0) {
    const rows = drawing.trim().split(/\s+/);
    if (rows.length + top > size || rows.some(line => line.length + left > size || /[^.0-9a-f]/.test(line))) {
        throw Error('Invalid mask ' + name);
    }
    rgba(name, size, (x, y) => {
        const digit = rows[y - top]?.[x - left] ?? '.';
        const coverage = digit === '.' ? 0 : parseInt(digit, 16) * 17;
        const radius = Math.hypot(x + .5 - size / 2, y + .5 - size / 2);
        const halo = glow * Math.max(0, 1 - radius / (size / 2 - 1)) ** 2;
        return [0xffffff, Math.max(coverage, halo)];
    });
}

// The workshop icon and the moving bead both use a teardrop silhouette.
stamp('gui/pyrion_drop', `
........k
.......klk
......khlk
......kwfrk
.....kwlfrpk
....kwhffrrk
...kwhlfrprpk
...kwlfrpprpk
..klhfrrghrrpk
..klffrghwrppk
..kffrrrhlrppk
..krrprrrrpppk
...krpppppppk
....kprrrppk
.....kkkkkk`, {
    k:0x301924, p:0x762438, r:0xb52f3c, f:0xf34f43,
    l:0xff8650, g:0xf89940, h:0xffcf73, w:0xfff3cb
});
mask('particle/condensate', 32, 10, 7, `
.....99
.....ff
.....ff
....aff9
....fffd
...cffff7
...fffffd
..ffb8fffa
.9ff77ffff
.fff88ffff8
.fffafffffc
.efffffffeb
.afffffffde
..efffffcd
...7bcb7`, 69);

// Twin lips frame the moving pulse so it differs from a free four-point
// research glint even when the pipe is perpendicular to the camera.
mask('particle/pipe_glint', 32, 5, 10, `
........4aaaa4
.......affffffa
......7ffccccff7
...d..ff977779ff..d
..cf..ffbffffbff..fc
6affb7ffffffffff7bffa6
6affb7ffffffffff7bffa6
..cf..ffbffffbff..fc
...d..ff977779ff..d
......7ffccccff7
.......affffffa
........4aaaa4`, 55);

// WorkshopParticle chooses a random spark angle on spawn. Even at the
// same angle, its long tip should read differently from the short ember.
mask('particle/forge_spark', 16, 4, 1, `
.....9
.....d
....cf
...6ff
...effe
..5fffc
..efffc
..ffff8
.7fffb
.afff
.6fd
..b
.6`, 43);
mask('block/fx/coal', 16, 3, 3, `
......8a
....affe
..6fffff7
..dff9ff7
.ffff7ff
.ffffffc
.affffc
.7fd9f
..b..b
..7`, 45);

// Keep the glow softly translucent at the outside and a small, asymmetric
// pair of wing streaks next to the lantern. The core carries the pulse.
mask('particle/grove_firefly', 32, 7, 10, `
.48
.8da
..8eb.......79a
..5ee8....8cd8
....8d8..ae9
.....6ceec6
......ffff
.....dffffd
.....ffffff
.....bffffb
......dffd
.......98`, 148);
mask('block/fx/leaf', 16, 2, 2, `
.........7d
......afffb
....bffff8b
...dffff6bc
...ffff6bbc
..dfff6bbd
..fff6bcca
..ff6bdd9
..f7bb97
.99
7`, 13);

// The slash has an ivory cutting edge, an ember underside and a broken
// afterimage. Its two tips must end on the billboard's original x limits.
const edge = {
    '.':[0xff8157,0], a:[0xbe254b,22], b:[0xdc2e47,44], c:[0xfa4144,100],
    d:[0xf34b45,196], e:[0xff9955,245], f:[0xffefbe,255], g:[0xfffbe5,255]
};
const wave = [
    '.....abbba......',
    '...bcddeedcba...',
    '..ceffggfffeeba.',
    '.cffeddddddeffc.',
    'bfeccbbaa..abefa',
    'ecaa..abbba..ace',
    'b..abccba......b'
];
rgba('particle/blade_wave',16, (x, y) => edge[wave[y - 3]?.[x] ?? '.']);

// DriftSeed and fruit_ascent share the high, wind-blown silhouette.
// RisingFruit carries a larger shell centered on its ascent from the water.
const drift = {
    s:0x315c38, v:0x6e9c39, l:0xa8c946, b:0x773d32, c:0xbb7131,
    d:0xe6a24c, e:0xffd177, f:0xfff1b0, w:0xfffadd,
    r:0x9b2841, h:0xe74544, i:0xff8050, j:0xffc853
};
stamp('particle/drift_seed', `
f......l.......f
wf...v.s.v....fw
efd..svsvs...dfe
dfef..vs....fefc
.cfef.bhb.defec.
..cddbjihbdedc..
...bchjjihrcb...
....brhihhrb....
......brrb......
.......b........`, drift);
stamp('particle/rising_fruit', `
................
................
.........llv....
......v.lvss....
......svvs....f.
..f...biib...fw.
.fwe.bijjhb.efd.
.efefchihreefdc.
.dfeeedhheefed..
..cdeeffffedc...
...bcdeeeedcb...
....bcdddcc.....
.....bchhb......
......brb.......`, drift);

// Mount every wing pair to the same two body columns. Only the wings
// fold. VeilMothParticle already controls the sequence and the fade.
const scales = {
    a:0x9c5637, b:0xd6883d, c:0xffb84f, d:0xffdc82,
    e:0xffedaf, f:0xfffad9, r:0xc63e39, k:0x553141, h:0x995036
};
function moth(frame, wing) {
    const body = ['...a..','....a.','.....h','.....k','.....c','.....k','.....d','.....k','.....c','.....a','......'];
    if (wing.length !== body.length || wing.some(row => row.length > 8)) {
        throw Error('Invalid wing in moth frame ' + frame);
    }
    const rows = ['', ''];
    for (const [y, shape] of wing.entries()) {
        const left = shape.padStart(8, '.').split('');
        const center = body[y];
        for (let x = 0; x < center.length; x++) {
            if (center[x] !== '.') left[x + 2] = center[x];
        }
        const half = left.join('');
        rows.push((half + left.reverse().join('')).replaceAll('.', ' '));
    }
    writeTile('particle/veil_moth_' + frame, rows, scales);
}
moth(0, ['...', '...', 'fc.', 'rf.', 'ef.', 'df.', '.c.', 'fe.', '.c.', '...', '...']);
moth(1, ['b....','fc...', 'efc..','crfd.', 'befd.', 'bcec.', '..b..', 'bfdc.','.efb.', '..c..','..b..']);
moth(2, ['b.......','ffc.....','edffb...','crrefc..','efrdffc.','.fefecb.','..bccdd.', '..effec.', '..cfdef.','...cec..','....bc..']);
