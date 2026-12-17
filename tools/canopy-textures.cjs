// Run with node tools/canopy-textures.cjs from the project root.
const fs = require('node:fs');
const zlib = require('node:zlib');
const dir = 'src/main/resources/assets/pyrion/textures/block/';
function chunk(name, bytes) {
    const data = Buffer.alloc(bytes.length + 12);
    data.writeUInt32BE(bytes.length);
    data.write(name, 4);
    bytes.copy(data, 8);
    data.writeUInt32BE(zlib.crc32(data.subarray(4, -4)), data.length - 4);
    return data;
}
function draw(name, palette, sample, size = 16) {
    const stride = 1 + 4 * size;
    const pixels = Buffer.alloc(stride * size);
    for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
        const index = sample(x, y);
        if (index < 0) continue;
        const offset = stride * y + 1 + 4 * x;
        pixels.writeUIntBE(palette[index], offset, 3);
        pixels[offset + 3] = 255;
    }
    const header = Buffer.from([0,0,0,size,0,0,0,size,8,6,0,0,0]);
    const png = Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',header),
        chunk('IDAT',zlib.deflateSync(pixels)),chunk('IEND',Buffer.alloc(0))]);
    fs.writeFileSync(dir + name + '.png', png);
}
const grain = (x,y) => ((x*83 + y*29 + x*y*31) ^ (x*5 + y*17)) >>> 0;
require('./assembly-model.cjs').finishes(draw, grain);
if (process.argv.includes('--assembly')) return;
function tree(name, wood, foliage, hanging) {
    draw(name+'_log', wood, (x,y) => {
        const ridge = (x + (Math.floor(y/5)+x)%3) % 5;
        if (ridge===0) return 0;
        return 1 + grain(x, Math.floor(y/4))%3;
    });
    draw(name+'_log_top', wood, (x,y) => {
        const radius = Math.max(Math.abs(x-7.5), Math.abs(y-7.5));
        if (radius>6) return grain(x,y)%2;
        return [2,4,3,4,2,4][Math.floor(radius)];
    });
    draw(name+'_planks',wood,(x,y) => {
        if (y%4===3 || (x+Math.floor(y/4)*7)%16===0) return 1;
        return y%4===0 ? 4 : 2 + grain(Math.floor(x/3),y)%2;
    });
    draw(name+'_leaves',foliage,(x,y) => {
        const noise = grain(x+3,y+2);
        if (noise%13===1 || noise%17===4) return -1;
        const a = hanging ? Math.floor(x/2) : Math.floor((x+y)/3);
        return Math.min(4, grain(a,Math.floor(y/3))%4+(noise%5===0?1:0));
    });
    draw(name+'_sapling',wood.concat(foliage),(x,y) => {
        const d = Math.abs(x-7);
        if (x===7 && y>=4 || y===15 && d<=2 || (y+d===12 && d<5)) return 2;
        if (hanging) {
            const tip = 2 + Math.floor(d*d/9);
            return d<7 && y>=tip && y<tip+3+(x%3)*2 ? 5+grain(x,y)%5 : -1;
        }
        return y>=1 && y<=11 && d<=Math.min(6,Math.floor(y/2)+1) && (y+d)%4!==0 ? 5+grain(x,y)%5 : -1;
    });
    fs.copyFileSync(dir+name+'_planks.png',dir+'forge/'+name+'.png');
    fs.copyFileSync(dir+name+'_log.png',dir+'forge/'+name+'_rib.png');
}
tree('silverwillow',[0x52635b,0x718374,0x9dae96,0xb3c2a8,0xd2ddc2],
     [0x324b36,0x486441,0x68885a,0x94af78,0xbdd09b],true);
tree('inkplume',[0x221b2e,0x33253e,0x493448,0x644863,0x82627d],
     [0x1e2637,0x343750,0x484864,0x68577b,0x96759a],false);
draw('forge/lilac_silk',[0x635184,0x8672a7,0x9c8aba,0xb8a4cf,0xe1d7ed],
    (x,y)=> y%8===7 ? 0 : Math.abs(4-x%8)===y%8 ? 4 : 1+grain(x>>1,y>>1)%3);
draw('forge/porcelain',[0x9da6aa,0xc6cfc9,0xe1e6da,0xf2f2e2],
    (x,y)=>y%8===7 ? 0 : y%8===0 ? 3 : grain(x,y)%7===0 ? 1 : 2);
draw('forge/moss',[0x233a30,0x345642,0x477052,0x699260,0xa6c576],
    (x,y)=>x%8===3 ? 4 : (x+y)%6===0 ? 0 : 1+grain(x>>1,y)%3);

// Matte finishes for the collector joinery. Broad grain reads across short beams.
function finish(name, colors, weave = false) {
    draw('forge/' + name, colors, (x,y) => {
        if (weave) {
            if (y % 8 === 7) return 0;
            return grain(x >> 1, y >> 1) % 5 === 0 ? 2 : 1;
        }
        const stripe = (y + (x > 10 && y === 4 ? 1 : 0)) % 8;
        if (stripe === 7) return 0;
        if (stripe === 0) return 3;
        return grain(x >> 2, y) % 3 === 1 ? 2 : 1;
    });
}
finish('plume_beam', [0x382d31,0x574347,0x654f50,0x79605b]);
finish('sage_mat', [0x43533f,0x6d8060,0x879270],true);
finish('sage_wrap', [0x313b32,0x495c4c,0x60705a],true);
finish('claret_wrap', [0x48232a,0x71373d,0x88434b],true);
finish('sailcloth', [0xa19582,0xc4b99e,0xd5cab2],true);
finish('bellows_hide', [0x342931,0x534049,0x644c4e,0x765958]);

// Plain weave, waxed wood, and two narrow selvedge colours for the wind collectors.
draw('forge/mill_stitch',[0x49352e,0x735044,0xc7b38a],(x,y)=>{
    const step=Math.abs(3-(x%6));
    return (y%4)===step ? 2 : (y%4)===3 ? 0 : 1;
});

require('./workshop-finishes.cjs')(draw, grain);

// The hand-cut leaf has a single open vein, wide enough to survive mipmapping.
const leaf = [
    '..............#.',
    '.............##.',
    '...........####.',
    '........#######.',
    '....##.########.',
    '...##.#####.##..',
    '..###.###..###..',
    '.#######...##...',
    '.#######..##..#.',
    '.######...#####.',
    '..#####.######..',
    '...###.######...',
    '....########....',
    '...#####........',
    '..###...........',
    '.##.............'
];
// The workshop's source tiles use unfiltered 16x16 RGB or RGBA scanlines.
function groundTile(name) {
    const png = fs.readFileSync(dir + 'forge/' + name + '.png');
    const start = png.indexOf('IDAT');
    const bytes = zlib.inflateSync(png.subarray(start+4, start+4+png.readUInt32BE(start-4)));
    const channels = png[25] === 6 ? 4 : 3;
    const stride = 16 * channels + 1;
    if (bytes.length !== 16 * stride || bytes.some((b,i) => i % stride === 0 && b !== 0)) {
        throw Error('Unexpected tile format: ' + name);
    }
    return (x,y) => bytes.readUIntBE((y%16)*stride + 1 + (x%16)*channels, 3);
}

// Coordinates are measured from the visible face's upper left, in model texels.
function scuff(name, tile, width, height, centerX, centerY, extent, angle, ink, strength, size) {
    const sample = groundTile(tile);
    const palette = [];
    const cos = Math.cos(angle) * 16 / extent;
    const sin = Math.sin(angle) * 16 / extent;
    draw('forge/sigil_' + name, palette, (x, y) => {
        const dx = (x + 0.5) * width / size;
        const dy = (y + 0.5) * height / size;
        const u = Math.floor(8 + (dx - centerX) * cos + (dy - centerY) * sin);
        const v = Math.floor(8 + (dy - centerY) * cos - (dx - centerX) * sin);
        const base = sample(Math.floor(dx), Math.floor(dy));
        if (leaf[v]?.[u] !== '#') return palette.push(base) - 1;
        const wear = grain(u + width, v + height) % 17;
        const opacity = strength * (wear === 0 ? 0.14 : 0.62 + wear * 0.023);
        let color = 0;
        for (const shift of [16,8,0]) {
            const ground = (base >> shift) & 255;
            const pigment = (ink >> shift) & 255;
            color |= Math.round(ground + (pigment - ground) * opacity) << shift;
        }
        return palette.push(color) - 1;
    }, size);
}
scuff('glaze', 'ivory_slip', 22, 7, 6.8, 4.1, 5.3, -0.21, 0x594528, 0.62, 128);
scuff('metal', 'indigo', 15, 16, 10.3, 10.8, 6.4, 0.27, 0xd7c6a2, 0.54, 64);
// The weighted cloth overlaps the left edge of the print on the apron beam.
scuff('wood', 'wood', 46, 3, 13.0, 1.9, 4.2, -0.12, 0xf2deae, 0.62, 128);
