// Run from the project root after horizon-trees.cjs.
const fs = require('node:fs');
const { tile } = require('./horizon-tile.cjs');
const resources = 'src/main/resources/';
const assets = 'assets/pyrion/';
const data = 'data/pyrion/';

function read(path) {
    return JSON.parse(fs.readFileSync(resources + path + '.json', 'utf8'));
}

function write(path, value) {
    fs.writeFileSync(resources + path + '.json', JSON.stringify(value, null, 2) + '\n');
}

function copy(from, template, id, replacements = {}) {
    let source = JSON.stringify(read(from + template)).replaceAll('pyrion:' + template, 'pyrion:' + id);
    for (const [key, value] of Object.entries(replacements)) source = source.replaceAll(key, value);
    write(from + id, JSON.parse(source));
}

function block(name, textures, parent = 'cube_all') {
    write(assets + 'blockstates/' + name, {variants: {'': {model: 'pyrion:block/' + name}}});
    write(assets + 'models/block/' + name, {parent: 'minecraft:block/' + parent, textures});
    write(assets + 'models/item/' + name, {parent: 'pyrion:block/' + name});
    copy(data + 'loot_table/blocks/', 'shellstone', name);
}

function tag(name, entries) {
    const path = 'data/minecraft/tags/block/' + name;
    const doc = fs.existsSync(resources + path + '.json') ? read(path) : {replace: false, values: []};
    for (const entry of entries) {
        if (!doc.values.includes('pyrion:' + entry)) doc.values.push('pyrion:' + entry);
    }
    write(path, doc);
}

function recipe(name, ingredients, result, count, category) {
    write(data + 'recipe/' + name, {
        type: 'minecraft:crafting_shapeless', category,
        ingredients: ingredients.map(item => ({item: 'pyrion:' + item})), result: {id:result, count}
    });
    copy(data + 'advancement/recipes/', 'dye_from_cream_star', name, {'pyrion:cream_star':'pyrion:' + ingredients[0]});
}

const hash = (x,y) => (Math.imul(x + 97, 392921) ^ Math.imul(y + 11, 85463) ^ (x*y*71)) >>> 0;
const grains = (x,y) => hash(x, y) % 13 < 3 ? 1 : 0;
const sinter = [0xab8970,0xc3a78b,0xd7bea4,0xe6d3b8,0xeee3ce,0xffefd9];
const marl = [0x673328,0x7f3d2d,0x944938,0xa45439,0xb96543,0xd68454];
const veins = [0,0,1,1,1,0,0,-1,-1,0,0,1,0,0,-1,-1];
function chalk(x,y) {
    const plane = (y + veins[x] + 16) % 16;
    const ridge = [1,2,3,3,3,2,2,3,4,3,3,2,2,3,3,2][plane];
    return ridge + grains(x,y) - grains(x>>1,y>>1);
}

tile('sinter', sinter, chalk);
tile('red_shale', marl, (x,y) => {
    const layer = (y + (x > 8 && x < 14 ? 1 : 0) + 16) % 16;
    return [2,3,3,3,2,1,3,4,3,2,2,2,3,4,4,2][layer] + grains(x,y) - grains(x>>2,y);
});
const ochre = [0x875029,0xb36a26,0xe29926,0xf5bc38,0xffdc62,0xffed98];
tile('sulfur_crust', sinter.concat(ochre), (x,y) => {
    const nodule = Math.min(Math.hypot(x-4,y-10), Math.hypot(x-9,y-6), 1.45*Math.hypot(x-12,y-11));
    if (nodule > 3 + grains(x,y)) return chalk(x,y);
    return 6 + Math.max(0, 4 - Math.floor(nodule) + grains(x,y));
});
tile('steam_vent', [0x281d22,0x493133,0x825238,0xb9773a,0xe8af55].concat(sinter), (x,y) => {
    const distance = Math.hypot(x-7.5, y-7.5) + .6*veins[x];
    if (distance > 6) return 5 + chalk(x,y);
    return Math.max(0, Math.floor(distance) - 1 - grains(x,y));
});
for (const name of ['sinter','red_shale','sulfur_crust']) block(name, {all:'pyrion:block/' + name});
block('steam_vent', {top:'pyrion:block/steam_vent', side:'pyrion:block/sulfur_crust', bottom:'pyrion:block/red_shale'}, 'cube_bottom_top');
copy(data+'loot_table/blocks/', 'pearl_reef', 'sulfur_crust', {'pyrion:tide_pearl':'pyrion:sulfur_crystal'});

// Ring spacing is shared across all four remnants of the ancient canopy.
const relics = {
    sky_root: [0x352727,0x51352f,0x664531,0x835536,0x9f7545,0xc9a261,0xe4cb8b],
    stonewood: [0x4d2f32,0x69362b,0x88472d,0x9d5534,0xbb7747,0xe0a85e,0xf1cf94],
    frozen_wood: [0x283843,0x374555,0x495563,0x576573,0x73919e,0xa4c7cd,0xe0f3f4],
    reef_wood: [0x223738,0x324441,0x3e554b,0x536851,0x819270,0xbead83,0xf6d9b4]
};
for (const [id, palette] of Object.entries(relics)) {
    tile(id, palette, (x,y) => {
        const gap = (x + veins[y] + 16) % 16;
        if (id === 'frozen_wood' && (x + y*2) % 15 < 2) return 4 + hash(x,y)%3;
        if (id === 'reef_wood' && Math.hypot(x-9,y-6) < 2.4) return 6 - hash(x,y)%2;
        if (id === 'stonewood' && (y + veins[x]) % 9 === 1) return 4 + grains(x,y);
        const rib = [1,3,2,1,2,3,3,1,2,2,3,1,3,4,2,2][gap];
        return rib + grains(x,y) - grains(gap,y>>2);
    });
    tile(id + '_top', palette, (x,y) => {
        const radius = Math.hypot(x-6.75, y-7.5);
        if (Math.max(Math.abs(x-7.5),Math.abs(y-7.5)) === 7.5) return 1 + grains(x,y);
        if (x > 10 && y === ((x>>1)+3)) return 1;
        return [2,5,3,4,5,3,5,4,3,2][Math.floor(radius)] + grains(x,y);
    });
    for (const path of ['blockstates/', 'models/block/', 'models/item/']) {
        copy(assets + path, 'copperpine_log', id, {'pyrion:block/copperpine_log':'pyrion:block/' + id});
    }
    copy(data + 'loot_table/blocks/', 'shellstone', id);
}

tag('mineable/pickaxe',['sinter','red_shale','sulfur_crust','steam_vent','stonewood','frozen_wood','reef_wood']);
tag('mineable/axe',['sky_root']);
tag('logs',['sky_root']);

// Silhouettes are hand drawn at the same scale as the inventory sprites.
function sprite(name, colors, rows) {
    if (rows.length > 16 || rows.some(row => row.length > 16)) throw Error(name);
    tile(name, colors, (x,y) => {
        const pixel = rows[y + rows.length - 16]?.[x];
        return pixel && pixel !== '.' ? Number(pixel) : -1;
    }, 'item');
}
sprite('sulfur_crystal', [0x582e25,0x9e4923,0xcb7127,0xef9e28,0xffcc42,0xffee84,0xfff7cc], [
    '........00......',
    '.......0540.....',
    '......065330....',
    '...00.065320....',
    '..0540154320.00.',
    '..06421542200540',
    '..05421432005420',
    '.001422431054210',
    '053023143154220.',
    '05421325432210..',
    '.033245523110...',
    '..0113321100....',
    '....00000.......',
    '................'
]);
write(assets + 'models/item/sulfur_crystal', {parent:'minecraft:item/generated',textures:{layer0:'pyrion:item/sulfur_crystal'}});

function herb(id, dye, palette, pattern) {
    sprite(id, palette, pattern);
    write(assets + 'blockstates/' + id, {variants:{'':{model:'pyrion:block/' + id}}});
    write(assets + 'models/block/' + id, {parent:'minecraft:block/cross',render_type:'minecraft:cutout',textures:{cross:'pyrion:item/' + id}});
    write(assets + 'models/item/' + id, {parent:'minecraft:item/generated',textures:{layer0:'pyrion:item/' + id}});
    copy(data + 'loot_table/blocks/', 'shellstone', id);
    recipe('dye_from_' + id, [id], 'minecraft:' + dye + '_dye', 1, 'misc');
}
herb('sun_spike','orange',[0x3e3730,0x555538,0x998346,0xc06b28,0xe8812a,0xffba44,0xffe679], [
    '........5.......',
    '.......653......',
    '.......543......',
    '......65443.....',
    '.......543......',
    '....2..23....2..',
    '....21..2...21..',
    '....21..1..21...',
    '.32..20.1..21...',
    '..32121.1021.32.',
    '...22011121.21..',
    '....210101221...',
    '.....2110111....',
    '.......000......'
]);
herb('rime_bell','light_blue',[0x283d41,0x48675d,0x85aaa2,0x5b8ead,0x91c9db,0xc6e6eb,0xf9f9e5], [
    '......1222......',
    '.....14...2.....',
    '....1654..2.....',
    '....65543.12....',
    '....64.43.154...',
    '......2.1.6543..',
    '......2.1.5.33..',
    '..21..1.1.......',
    '...21.1.1.22....',
    '....211.121.....',
    '.....11011......',
    '......101.......',
    '.......0........'
]);
herb('dune_reed','brown',[0x483c30,0x776d3b,0x99974e,0xd0bc68,0x9d5f3a,0xce8054,0xf8be7b], [
    '.........6......',
    '........65......',
    '....6...64......',
    '....54..54..6...',
    '....64..2..65...',
    '.....1..2..54...',
    '.....1..2..2....',
    '...3.1.2...2....',
    '...32.12..2..3..',
    '....2.12..1.32..',
    '..3.2.11.21.2...',
    '...21111.112....',
    '....2111011.....',
    '.....11001......',
    '......0001......'
]);
herb('cloud_bloom','white',[0x4c353e,0x7e5546,0xb7854f,0xd2ac62,0xd2bdb6,0xf2e1d1,0xfffbed], [
    '..........66....',
    '.....6...6654...',
    '....665...543...',
    '...65654.2......',
    '....454.2.......',
    '......12....65..',
    '...3..11...554..',
    '...22..1..23....',
    '....21.1.2......',
    '.....2111.32....',
    '......11021.....',
    '......010.......'
]);

// Inlaid timber repeats a local silhouette on its four faces. The end grain stays plain.
function inlay(id, material, palette, design) {
    const name = id + '_inlay';
    tile(name, palette, (x,y) => {
        const rim = Math.min(x,15-x,y,15-y);
        if (rim === 0) return 0;
        if (rim === 1) return y < 8 ? 3 : 1;
        const motif = design[y-2][x-2];
        if (motif !== '.') return Number(motif);
        return x % 4 === 0 ? 1 : 2 + grains(x,y);
    });
    block(name,{side:'pyrion:block/'+name,end:'pyrion:block/'+id+'_planks'},'cube_column');
    tag('mineable/axe', [name]);
    recipe(name,[material, id+'_planks', id+'_planks', 'glow_amber'],'pyrion:'+name,2,'building');
}
inlay('windplum','wind_floss',[0x402632,0x5e3940,0x824653,0x935864,0xe09468,0xffdb94,0xfff0ca],[
    '............','.......4444.','.....45554..','....45654...','...4564.4...','...56454....',
    '..45654.....','..564.......','..54........','.4..........','............','............'
]);
inlay('snowcedar','frost_resin',[0x223038,0x344449,0x435861,0x5c7475,0x8cbcc2,0xbce1de,0xe6f7ec],[
    '.....4......','....464.....','....464.....','...45654....','....464.....','..4456544...',
    '...45654....','.445565544..','.....5......','.....5......','...44444....','............'
]);
inlay('brinewood','tide_pearl',[0x233838,0x385351,0x4a6a62,0x56786e,0x99c3b2,0xf3c887,0xfff4dc],[
    '............','.....44.....','...44..44...','..4..66..4..','.4..6655..4.','4.4.6555.4.4',
    '4.4..55..4.4','.4.4....4.4.','..4.4444.4..','...445544...','....5..5....','............'
]);
inlay('emberthorn','sulfur_crystal',[0x4c2722,0x743728,0x944c2d,0xb26534,0xde8534,0xffbf43,0xffe9a5],[
    '.....4......','....45...4..','....56..4...','..4.65.54...','..5454454...','..4545544...',
    '...45654....','....454.....','..44.4.44...','.4...4...4..','.....4......','............'
]);
