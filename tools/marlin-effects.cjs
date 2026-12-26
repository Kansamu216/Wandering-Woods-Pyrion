// Run node tools/marlin-effects.cjs from the project root.
// The sheet atlas uses four horizontal lanes, each periodic in U and clamped in V.
const fs = require('node:fs');
const zlib = require('node:zlib');
const {root} = require('./field-pixels.cjs');
const {sin, cos, abs, hypot, PI, exp, max, min, atan2} = Math;
const clamp = x => min(1, max(0, x));
const line = (d, w) => exp(-(d * d) / (w * w));

function chunk(tag, data) {
    const out = Buffer.alloc(data.length + 12);
    out.writeUInt32BE(data.length);
    out.write(tag, 4);
    data.copy(out, 8);
    out.writeUInt32BE(zlib.crc32(out.subarray(4, -4)), out.length - 4);
    return out;
}

function draw(name, n, sample, profile = false) {
    const header = Buffer.alloc(13);
    header.writeUInt32BE(n);
    header.writeUInt32BE(n, 4);
    header[8] = 8;
    header[9] = 6;
    const stride = 4 * n + 1;
    const rows = Buffer.alloc(n * stride);
    for (let j = 0; j < n; ++j) for (let i = 0; i < n; ++i) {
        const [a, light = 1] = sample((i + .5) / n, (j + .5) / n);
        const offset = j * stride + i * 4 + 1;
        if (profile) {
            rows.fill(Math.round(255 * clamp(a)), offset, offset + 4);
            continue;
        }
        rows[offset] = 48 + Math.round(207 * clamp(light));
        rows[offset + 1] = 148 + Math.round(107 * clamp(light));
        rows[offset + 2] = 255;
        rows[offset + 3] = Math.round(255 * clamp(a));
    }
    const data = Buffer.concat([Buffer.from('89504e470d0a1a0a', 'hex'),
        chunk('IHDR', header), chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))]);
    const dir = root + (profile ? 'textures/fx/' : 'textures/block/fx/');
    fs.mkdirSync(dir, {recursive:true});
    fs.writeFileSync(dir + (profile ? '' : 'marlin_') + name + '.png', data);
}

// Premultiplied intensity for FxRadiance. No bright RGB in transparent pixels.
draw('radiance', 256, (u, v) => {
    if (v < .5) {
        const d = 4 * v - 1;
        return [.54 * line(d, .15) + .31 * line(d, .34) + .15 * line(d, .53)];
    }
    const x = 4 * (u % .5) - 1, y = 4 * v - 3, r = hypot(x, y);
    if (u < .5) return [.58 * line(r, .33) + .42 * line(r, .49)];
    const beams = line(x, .018 + .042 * (1 - abs(y)) ** 8) + line(y, .022 + .034 * (1 - abs(x)) ** 8);
    return [1.3 * beams * clamp(1 - r) ** 1.7 + line(r, .13) + .19 * line(r, .34)];
}, true);

// Use the full strip for the spirit's illuminated edge, water body and dissolving foam.
draw('spirit_surf', 256, (u,y) => {
    const lane = Math.floor(4*y), v=4*y-lane, x=2*PI*u;
    const rip = sin(3*x+.61*cos(6*x)) + .44*cos(7*x);
    const foam = line(sin(7*x+12*v+2*rip)+cos(19*v+2*x),.22);
    const seam = line(v-.14-.047*rip,.058);
    const core = line(v-.29-.038*rip,.15);
    const wisp = line(v-.5-.15*cos(2*x)-.045*rip,.034);
    switch(lane) {
        case 0: return [seam+.68*core+(.56+.73*foam+.48*wisp)*(1-v)*clamp(v*9),
            .12+.94*seam+.54*foam+.2*core];
        case 1: return [line(v-.072,.062)+.79*core+.9*wisp+.7*(1-v)**2,
            .31+line(v-.072,.084)+.2*core+.48*wisp];
        case 2: {
            const tube = line(sin(5*x-8*v+1.2*sin(2*x+9*v)),.36);
            return [(.45+.79*tube+.21*foam)*clamp(12*min(v,1-v)),.14+.78*tube+.44*foam];
        }
        default: return [.84*seam+.52*core+.67*wisp+.22*line(v-.44,.32),
            .24+.76*seam+.48*wisp+.23*core];
    }
});

draw('surf', 256, (u, y) => {
    const lane = Math.floor(y * 4), v = y * 4 - lane, x = u * 2 * PI;
    const ripple = sin(3 * x + .6 * cos(5 * x)) + .49 * sin(8 * x) + .23 * cos(15 * x);
    switch (lane) {
        case 0: { // Spilling lip, breaking into foam lace and a comb of little currents.
            const d = v - .16 - .063 * ripple;
            const crest = line(d, .043) + .42 * line(d, .122);
            const streams = .5 + .5 * sin(11 * x + 17 * v + 2 * sin(5 * x - 8 * v));
            const lace = line(sin(8 * x + 6 * v) + cos(26 * v + 2 * ripple), .19);
            const body = clamp(10 * d) * (1 - v) * (.51 + .42 * streams + .54 * lace);
            return [crest + body + .6 * line(d - .23, .015), .13 + crest + .53 * lace + .14 * streams];
        }
        case 1: { // Two honed edges with glints peeling off the concave face.
            const blade = line(v - .065, .046) + .72 * line(v - .18 - .018 * ripple, .018);
            const vein = line(v - .34 - .12 * cos(2 * x) - .026 * ripple, .027);
            const flare = line(v - .58 - .27 * sin(x), .054) * (.5 + .5 * sin(5 * x));
            return [blade + .66 * vein + .4 * flare + .66 * (1 - v) ** 2, .11 + blade + .7 * vein + flare];
        }
        case 2: { // Updraft. Filaments split and reconnect in the widening mouth.
            const a = 7 * x - 14 * v + .9 * sin(3 * x + 9 * v);
            const b = 13 * x - 23 * v + 1.3 * sin(a);
            const foam = line(sin(a * .5), .25) + .5 * line(sin(b * .5), .21);
            return [(.29 + .62 * foam + .17 * cos(a)) * clamp(8 * min(v, 1 - v)), .14 + foam];
        }
        default: { // A split glint along the fork and the shield.
            const silk = line(v - .35 - .12 * sin(x), .1) + .7 * line(v - .55 + .17 * cos(x), .044);
            return [silk + .38 * line(v - .42, .29), .48 + silk];
        }
    }
});

draw('wake', 64, (u, v) => [line(v - .37, .111) + .6 * line(v - .68, .055) + .27 * line(v - .5, .31)]);
draw('drop', 64, (u, v) => {
    const x = (u - .5) * 2, y = (v - .5) * 2;
    const d = hypot(x + .32 * y, y * .5) - (.32 + .13 * y);
    return [clamp(.5 - 22 * d) * (.52 + .48 * line(d + .07, .067)), .5 + .46 * line(d, .15)];
});
draw('fork', 96, (u, v) => {
    const x = 2 * u - 1, y = 2 * v - 1;
    const r = hypot(x, y);
    const fan = line(abs(y) - .59 * x ** 2, .062) * clamp(1 - r);
    return [1.8 * fan + .72 * line(r, .34) + line(x + .16 * y, .038) * line(y, .46), .68 + fan];
});
draw('eddy', 128, (u, v) => {
    const x = 2 * u - 1, y = 2 * v - 1, r = hypot(x, y);
    const a = 3 * atan2(y, x) + 11 * r;
    const foam = line(sin(.5 * a), .19) + .63 * line(sin(.5 * a + .6), .12);
    return [clamp(8 * (.98 - r)) * (.28 + .62 * foam + .4 * line(r - .84, .025)), .21 + .75 * foam];
});

// A paired wave seal. It is used once at the shared origin of the two fish,
// so the centre of the attack reads as one motion instead of two duplicated rings.
draw('wave', 128, (u, v) => {
    const x = 2 * u - 1, y = 2 * v - 1, r = hypot(x, y), a = atan2(y, x);
    const reach = clamp(1.16 - r);
    const oval = hypot(x * .94, y * 1.08);
    const ring = line(oval - (.52 + .055 * cos(2 * a)), .031);
    const echo = .42 * line(oval - .73, .023);
    const lobe = .5 + .5 * cos(2 * a - .18);
    const pair = line(y - .13 * (1 - x * x), .036) * clamp(1 - abs(x) * .86);
    const split = line(y + .13 * (1 - x * x), .036) * clamp(1 - abs(x) * .86);
    const foam = line(sin(6 * a + 9 * r), .18) * reach;
    const alpha = (ring * (.62 + .38 * lobe) + echo + .44 * pair + .36 * split + .12 * foam) * reach;
    return [clamp(alpha), .18 + .43 * lobe + .28 * ring + .16 * foam];
});
