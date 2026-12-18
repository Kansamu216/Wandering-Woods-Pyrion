// Run from the project root. Keep the drowned masonry and the animal in the same palette.
const fs = require('node:fs');
const { tile } = require('./horizon-tile.cjs');
const assets = 'src/main/resources/assets/pyrion/';
const loot = 'src/main/resources/data/pyrion/loot_table/blocks/';

function save(path, json) {
    fs.writeFileSync(path + '.json', JSON.stringify(json, null, 2) + '\n');
}

function stone(id, model = {parent:'minecraft:block/cube_all', textures:{all:'pyrion:block/' + id}}) {
    const resource = 'pyrion:block/' + id;
    save(assets + 'blockstates/' + id, {variants: {'': {model:resource}}});
    save(assets + 'models/block/' + id, model);
    save(assets + 'models/item/' + id, {parent:resource});
    const template = fs.readFileSync(loot + 'shellstone.json','utf8');
    save(loot + id, JSON.parse(template.replaceAll('pyrion:shellstone', 'pyrion:' + id)));
}

function grain(x, y) {
    const n = Math.imul(x + 517, 1664525) ^ Math.imul(y + 3, 1013904223);
    return (Math.imul(n ^ (n >>> 17), 0x85ebca6b) >>> 25);
}

tile('shell_bricks', [0x948b7b,0xb5aa91,0xc8bea4,0xd7ccb1,0xded3ba,0xeee5cd], (x,y) => {
    const sx = (x + (y >= 8 ? 7 : 0)) % 16;
    const speckle = grain(x,y);
    if (sx === 15 || y % 8 === 7) return speckle < 40 ? 0 : 1;
    if (sx === 0 || y % 8 === 0) return speckle < 52 ? 4 : 5;
    if (sx === 14 || y % 8 === 6) return speckle < 68 ? 2 : 3;
    if (sx === 3 && y % 8 === 2 && y > 7) return 1;
    return speckle < 10 ? 2 : speckle < 73 ? 3 : 4;
});
stone('shell_bricks');

tile('lossa_tile', [0x13244b,0x1c3773,0x244888,0x315699,0x4e71a5,0x966536,0xcd9346,0xe6bc65,0xf8d790], (x,y) => {
    const a = Math.min(x,15-x), b = Math.min(y,15-y);
    const r = 14-a-b;
    const s = grain(x,y);
    if (a === 0 || b === 0) return s < 98 ? 0 : 1;
    if (r === 4 || r === 5) return s < 9 ? 5 : y < 8 ? 7 : 6;
    if (r === 0) return y < 8 ? 8 : 6;
    if (r === 6 || r === 3) return 1;
    if (a === 1 || b === 1 || a + b === 5) return s < 39 ? 3 : 4;
    return s < 16 ? 1 : s < 93 ? 2 : 3;
});
stone('lossa_tile');

// Pearl in a broken gold bezel. Blue corners pick up the glaze on the old city.
tile('pearl_lamp', [0x192949,0x2b457a,0x43649b,0x996239,0xd6984e,0xffd882,
                    0xffbd83,0xffde9e,0xfff3cd,0xfffdef], (x,y) => {
    const a = Math.abs(x - 7.5), b = Math.abs(y - 7.5);
    const edge = Math.max(a,b);
    const d = Math.hypot(a,b);
    if (edge > 7) return a+b === 12 ? 4 : 0;
    if (d > 6.6) return a+b === 10 ? 4 : edge === 6.5 ? 2 : 1;
    if (d > 5.45) return x+y < 15 ? 5 : 3;
    if (d > 4.75) return 0;
    if (d > 3.6) return x+y < 15 ? 8 : 6;
    if (x < 8 && y < 7) return 9;
    return x+y > 17 ? 7 : 8;
});
stone('pearl_lamp');

const branches = [
    '................',
    '.....6....5.....',
    '..5..5.6..4..6..',
    '..4.63.5.53..4..',
    '6.3.42.4.3.5.3.5',
    '5.243..3.2.4.2.4',
    '.4.23.52.2.32.3.',
    '.32.2.43.1.21.2.',
    '5.12.2.2.12..1.6',
    '43.12.21.1.12.34',
    '..221..1111.123.',
    '....112.2121....',
    '......1210......',
    '.......10.......',
    '......2101......',
    '....11000011....'
];
tile('moon_fan', [0x493f77,0x8363ad,0xc18aca,0xf2a9d5,0xffc6c9,0xffdfb6,0xfff9db],
    (x,y) => branches[y][x] === '.' ? -1 : Number(branches[y][x]));
stone('moon_fan', {parent:'minecraft:block/cross',render_type:'minecraft:cutout',
    textures:{cross:'pyrion:block/moon_fan'}});
save(assets+'models/item/moon_fan',{parent:'minecraft:item/generated',textures:{layer0:'pyrion:block/moon_fan'}});

function masonry(name, material, count, recipe) {
    const data = 'src/main/resources/data/pyrion/';
    save(data+'recipe/'+name, {...recipe,category:'building',result:{id:'pyrion:'+name,count}});
    const unlock = 'advancement/recipes/workshop/';
    const template = fs.readFileSync(data+unlock+'tidewillow_planks.json','utf8');
    save(data+unlock+name, JSON.parse(template.replaceAll('tidewillow_log',material).replaceAll('tidewillow_planks',name)));
}
masonry('shell_bricks','shellstone',4,{type:'minecraft:crafting_shaped',
    pattern:['SS','SS'],key:{S:{item:'pyrion:shellstone'}}});
masonry('lossa_tile','shell_bricks',4,{type:'minecraft:crafting_shaped',
    pattern:[' S ','SLS',' S '],key:{S:{item:'pyrion:shell_bricks'},L:{item:'minecraft:lapis_lazuli'}}});
masonry('pearl_lamp','moon_fan',2,{type:'minecraft:crafting_shapeless',
    ingredients:['lossa_tile','lossa_tile','tide_pearl','moon_fan'].map(id => ({item:'pyrion:'+id}))});

const amber = [0x653724,0x9b4e23,0xc17830,0xd99339,0xe8ac4b,0xffd56b,0xffed9a];
tile('sun_sponge', amber, (x,y) => {
    if (y < 2) return 6 - (x+y)%2;
    const p = grain(x,y);
    if (p < 12) return 1;
    return Math.max(1, 5 - Math.floor(y/5) - (p < 35 ? 1 : 0) - (x%5 === 0 ? 1 : 0));
});
tile('sun_sponge_mouth', amber, (x,y) => {
    const ring = Math.min(x,15-x,y,15-y);
    if (ring < 3) return 5 + grain(x,y)%2;
    if (ring < 5) return 2;
    return y > 8 ? 1 : 0;
});

function tube(x,z,w,h) {
    const faces = {};
    for (const dir of ['north','south','east','west']) {
        faces[dir] = {texture:'#side', uv:[0,0,w,16]};
    }
    faces.up = {texture:'#mouth',uv:[0,0,16,16]};
    faces.down = {texture:'#side',uv:[0,11,5,16]};
    return {from:[x,0,z],to:[x+w,h,z+w],faces};
}

stone('sun_sponge', {
    parent:'minecraft:block/block',
    textures:{particle:'pyrion:block/sun_sponge',side:'pyrion:block/sun_sponge',mouth:'pyrion:block/sun_sponge_mouth'},
    elements:[tube(1,3,6,12),tube(8,7,7,15),tube(4,10,4,7)]
});

const skin = [0x101731,0x182447,0x223458,0x2d456a,0x47668d,0x8ab3be,0xc1e3db,0xd8af69,0x0a101e];
tile('reef_ray', skin, (x,y) => {
    const n = grain(x,y);
    if (x >= 58 && x <= 63 && y <= 4) return y === 1 ? 7 : 8;
    if (x < 64) {
        if (x >= 17 && x < 41 && y < 17) {
            const u = (x-17)%12;
            if (x >= 29) return u === 0 || u === 11 ? 4 : 5;
            if ((u === 2 || u === 9) && y%4 === 0) return 6;
            if (u === 5 || u === 6) return 3;
        }
        if (y >= 32) return n < 90 ? 1 : 2;
        if (y === 20 || x >= 45 && y >= 22) return 5;
        return n < 32 ? 3 : 2;
    }
    const segment = Math.floor(y/21);
    const row = y%21, chord = 15 - 3*segment, col = x-64;
    if (col >= chord+7 && col < chord+14 && row < chord) return row < 2 ? 4 : 5;
    if (row === 0 || row >= chord) return 1;
    const span = (col - chord) + segment*7;
    if (row === 2 && span%4 === 0 || row === 4 && span%7 === 0) return 6;
    if (row === 1 || row === chord-2) return 4;
    return n < 22 ? 3 : 2;
}, 'entity', 128);
// Only the eyes and paired wing markings catch the light in deep water.
tile('reef_ray_glow', [0xffdc93,0x9cbfd5,0xfff1cb], (x,y) => {
    if (x >= 58 && x <= 63 && y === 1) return 0;
    if (x < 64 || y >= 84) return -1;
    const panel = Math.floor(y/21);
    const chord = 15 - 3 * panel;
    const col = x - 64 - chord;
    const row = y % 21;
    if (col < 0 || col >= 14 || row >= chord) return -1;
    const span = col % 7 + panel * 7;
    if (row === 2 && span % 4 === 0) return 2;
    if (row === 4 && span % 7 === 1) return 1;
    return -1;
},'entity',128);
save(assets+'models/item/reef_ray_spawn_egg',{parent:'minecraft:item/template_spawn_egg'});

// Goldsail. Lay the scales from snout to tail, then unfold the two sides of the skin.
const scales = [0x131d39,0x273460,0x2c537c,0x448ba0,0xb37648,0xd66928,
                0xf69930,0xffca49,0xffec99,0xfff8d5,0x98d9cc];
const fish = Array.from({length:32}, () => new Int8Array(32).fill(-1));
function paint(x,y,rows) {
    for (const row of rows) {
        for (let i=0; i<row.length; i++) {
            if (row[i] !== '.') fish[y][x+i] = parseInt(row[i],16);
        }
        y++;
    }
}
function flanks(x,y,width,rows) {
    paint(x,y,rows.map(row => [...row].reverse().join('')));
    paint(x + rows[0].length + width,y,rows);
}
for (let y=0; y<9; y++) {
    fish[y].fill(y<2 ? 6 : 1,9,12);
    fish[y].fill(9,12,15);
}
flanks(0,9,3,[
    '662112122','780167828','800286621','774279671','8982a9983','a998a3322'
]);
paint(9,9,['565','676','878','676','898','a9a']);
paint(21,9,['121','272','878','676','232','121']);
paint(25,0,['.66..','57765','48884']);
flanks(0,21,0,['...76','..786','88765','68321','..221','...21']);
flanks(10,25,0,['...8777665','..871.....','.87121....','8712875...','71236765..']);
flanks(0,30,0,['8786','267.']);
tile('goldsail',scales,(x,y) => fish[y][x],'entity',32);
save(assets+'models/item/goldsail_spawn_egg',{parent:'minecraft:item/template_spawn_egg'});

// Overlay the small golden dorsal fin on the in-game water bucket.
const sailIcon = [
    '................','.........87.....','........875.....','.......876.1..7.',
    '......87111..87.','.....6778822876.','....7801671221..','....58618621.21.',
    '.....488a21.....','................'
];
tile('goldsail_bucket',scales,(x,y) => {
    const ink = sailIcon[y]?.[x];
    return !ink || ink === '.' ? -1 : parseInt(ink,16);
},'item');
save(assets+'models/item/goldsail_bucket',{parent:'minecraft:item/generated',
    textures:{layer0:'minecraft:item/water_bucket',layer1:'pyrion:item/goldsail_bucket'}});

// Tidewillow. Broad blue-grey flutes in the bark and pale veins on the submerged fronds.
const bark = [0x202138,0x302944,0x413858,0x554665,0x695876,0x897994,0xada6b0];
const wood = [0x2b384b,0x3b5164,0x546f80,0x648597,0x82a2af,0x9fbdc2,0xc6dcdc];
const fronds = [0x103344,0x11505e,0x136976,0x21858a,0x3aa297,0x6ec6a5,0xbbe5b9];
tile('tidewillow_log', bark, (x,y) => {
    const bend = [0,0,0,1,1,1,2,2,2,2,1,1,1,0,0,0][y];
    const line = (x + (x < 8 ? bend : -bend) + 16) % 16;
    const tone = [1,2,4,4,3,1,0,2,3,4,5,3,2,1,2,3][line];
    if (line === 6 && y >= 5 && y < 9) return y === 5 ? 6 : 4;
    return Math.min(6, tone + (grain(line, y >> 2) < 35 ? 1 : 0));
});
tile('tidewillow_log_top', bark.concat(wood), (x,y) => {
    const border = Math.min(x,y,15-x,15-y);
    if (border <= 1) return 1 + grain(x,y)%3;
    const ring = Math.round(Math.hypot((x - 8) * .85, y - 7));
    return 7 + [1,3,5,3,2,4,5,3,2,3][ring];
});
tile('tidewillow_planks', wood, (x,y) => {
    const row = y >> 2, col = (x + [1,9,4,13][row]) % 16;
    const light = grain(col >> 2,row) < 54 ? 1 : 0;
    if (col === 0 || y%4 === 3) return light;
    if (y%4 === 0) return 4 + light;
    if (col === 1) return 2;
    return (grain(col >> 1,y) < 28 ? 2 : 3) + light;
});
const blades = ['...4...', '..535..', '.45264.', '3422265', '32.3.24', '2..4..2', '...3...'];
const spray = new Int8Array(256).fill(-1);
for (let row=0; row<3; row++) {
    for (let column=0; column<3; column++) {
        const shift = grain(row,column) % 3;
        blades.forEach((line,dy) => [...line].forEach((c,dx) => {
            if (c === '.') return;
            const y = (5*row+dy+shift)%16;
            const x = (5*column+row*2+dx+Math.floor(dy/3))%16;
            spray[y*16+x] = +c - (shift === 0 ? 2 : 1);
        }));
    }
}
tile('tidewillow_leaves', fronds, (x,y) => {
    const tone = spray[y*16+x];
    return tone < 0 && grain(x,y) < 34 ? 1 : tone;
});

const tassel = [
    '.......33.......',
    '....5..24..4....',
    '....45.24.54....',
    '...4.434434.4...',
    '...42.3553.25...',
    '..53..2532..35..',
    '..34..4335..43..',
    '..88.43..34.88..',
    '.9ba.89..98.ab9.',
    '..a..9a..a9..a..',
    '..8...9..9...8..',
    '......9aa9......',
    '.....9bccb9.....',
    '......bccb......',
    '.......aa.......',
    '.......88.......'
];
const seed = [
    '................',
    '.........8......',
    '........ab9.....',
    '...5....bc9.....',
    '...45...99..56..',
    '...345..4..54...',
    '....23.34.543...',
    '.45..423.43..5..',
    '..454.3433..54..',
    '...343.53.543...',
    '....23443432....',
    '......3532......',
    '......243.......',
    '.....23432......',
    '....2133231.....',
    '...21.12.12.....'
];
const colors = fronds.concat([0x985270,0xe27a61,0xffae69,0xffd675,0xffec99,0xfff9d5]);
function sprite(name, rows, folder) {
    if (rows.length !== 16 || rows.some(row => row.length !== 16)) throw Error('Wrong sprite size ' + name);
    tile(name, colors, (x,y) => rows[y][x] === '.' ? -1 : parseInt(rows[y][x], 16), folder);
}
sprite('tidewillow_tassel',tassel,'block');
sprite('tidewillow_sapling',seed,'block');
sprite('tidewillow_sapling',seed,'item');

function willowTemplate(file) {
    save(file.replaceAll('brinewood','tidewillow'),
        JSON.parse(fs.readFileSync(file + '.json','utf8').replaceAll('brinewood','tidewillow')));
}
for (const part of ['log','planks','leaves','sapling']) {
    const name = 'brinewood_' + part;
    willowTemplate(loot + name);
    willowTemplate(assets+'models/item/'+name);
    if (part !== 'sapling') {
        willowTemplate(assets+'blockstates/'+name);
        willowTemplate(assets+'models/block/'+name);
    }
}
for (const dir of ['recipe','advancement/recipes/workshop']) {
    willowTemplate('src/main/resources/data/pyrion/' + dir + '/brinewood_planks');
}
save(assets+'blockstates/tidewillow_sapling', {variants:{
    'hanging=false': {model:'pyrion:block/tidewillow_sapling'},
    'hanging=true': {model:'pyrion:block/tidewillow_tassel'}
}});
for (const id of ['tidewillow_sapling','tidewillow_tassel']) {
    save(assets+'models/block/'+id, {
        parent:'minecraft:block/cross',render_type:'minecraft:cutout',textures:{cross:'pyrion:block/'+id}
    });
}
const tags = {'block/mineable/axe':['log','planks'], 'block/mineable/hoe':['leaves']};
for (const kind of ['block','item']) {
    tags[kind+'/logs_that_burn'] = ['log'];
    tags[kind+'/planks'] = ['planks'];
    tags[kind+'/leaves'] = ['leaves'];
    tags[kind+'/saplings'] = ['sapling'];
}
for (const [tag,parts] of Object.entries(tags)) {
    const file = 'src/main/resources/data/minecraft/tags/' + tag;
    const data = JSON.parse(fs.readFileSync(file+'.json','utf8'));
    for (const part of parts) {
        const id = 'pyrion:tidewillow_'+part;
        if (!data.values.includes(id)) data.values.push(id);
    }
    save(file,data);
}
