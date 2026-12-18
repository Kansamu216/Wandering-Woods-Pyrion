// Run from the project root with Node 22+. Pass --preview to also inspect the animation frames.
const fs = require('node:fs');
const zlib = require('node:zlib');
const root = 'src/main/resources/assets/pyrion/';
const palette = {
    ...require('./field-pixels.cjs').ink, y:0xd5be9a,
    // Inlaid glass, copper channel and the two ends of the live seam.
    C: 0x594456, G: 0xa86a46, L: 0x706377, H: 0xa5999a
};
const indigo = {...palette, i:0x20243c, j:0x344070, u:0x6974a0, V:0xdecfbc};
const litPalette = {...indigo, C:0x902443, G:0xd29452, L:0xe44851, H:0xffab6e};
const redSteel = {...palette, i:0x432632, j:0x893645, u:0xc94e46,
    C:0x542532, G:0xd29452, H:0x95414a, L:0x67313f};
const hotSteel = {...redSteel, H:0xffdc75, L:0xff7335, C:0xb33838};

function chunk(name, content) {
    const data = Buffer.alloc(12 + content.length);
    data.writeUInt32BE(content.length);
    data.write(name, 4);
    content.copy(data, 8);
    data.writeUInt32BE(zlib.crc32(data.subarray(4, -4)), data.length - 4);
    return data;
}

function png(file, width, height, colorAt) {
    const header = Buffer.alloc(13);
    header.writeUInt32BE(width);
    header.writeUInt32BE(height, 4);
    header[8] = 8;
    header[9] = 6;
    const stride = 1 + width * 4;
    const pixels = Buffer.alloc(stride * height);
    for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
            const color = colorAt(x, y);
            if (color !== undefined) pixels.writeUInt32BE(color * 256 + 255, stride * y + 1 + x * 4);
        }
    }
    fs.writeFileSync(file, Buffer.concat([Buffer.from('89504e470d0a1a0a', 'hex'),
        chunk('IHDR', header), chunk('IDAT', zlib.deflateSync(pixels)), chunk('IEND', Buffer.alloc(0))]));
}

function grid() {
    return Array.from({length:16}, () => Array(16).fill(' '));
}

function stamp(pixels, x, y, rows) {
    for (const [row, strip] of rows.entries()) {
        if (x + strip.length > pixels.length || y + row >= pixels.length) throw Error('Stamp outside item bounds');
        for (const [column, key] of [...strip].entries()) {
            if (key !== ' ') pixels[y+row][x+column] = key;
        }
    }
}

// Keep the entire shaft on one centreline. The three heads are a bodkin,
// a winged stop and a pennoned lance.
function spear(tier) {
    const pixels = grid();
    const shafts = {steel:'gomoomgom',drive:'vgjuujguj',forge:'hgmomujgm'};
    for (const [x,key] of [...shafts[tier]].entries()) pixels[14-x][x+1] = key;
    const heads = {
        steel:[
            '         w',
            '        wv',
            '      wvt',
            '     wvt',
            '     vs',
            '    hg',
            '   rf',
            '   b'
        ],
        drive:[
            '         w',
            '       wvv',
            '      wvjt',
            '  v  wvuj',
            '  hggvHj',
            '   goLghh',
            '   jg  gt',
            '  uj'
        ],
        forge:[
            '         w',
            '        wv',
            '      wvhv',
            '     wgut',
            '    whuj',
            '   whLt',
            '   gH',
            '  gh',
            '  m'
        ]
    };
    stamp(pixels,6,0,heads[tier]);
    if (tier === 'forge') {
        stamp(pixels,9,6,[
            'g',
            ' irf',
            '  prf',
            '   rf',
            '  pf',
            ' rp'
        ]);
    }
    if (tier !== 'steel') {
        pixels[13][3] = tier === 'drive' ? 'i' : 'b';
        pixels[12][4] = tier === 'drive' ? 'j' : 'm';
        pixels[14][2] = 'b';
    }
    return require('./field-pixels.cjs').edge(pixels);
}

// A row of the upper limb reflects to a column of the lower limb. Darken the underside.
function limb(pixels, rows) {
    const shade = {w:'v', v:'t', t:'s', h:'g', g:'o', o:'m', l:'f', H:'L', G:'o'};
    for (const [y, row] of rows.entries()) {
        if (row.length > pixels.length) throw Error('Limb outside item bounds');
        for (let x = y; x < row.length; x++) {
            const key = row[x];
            if (key === ' ') continue;
            pixels[y][x] = key;
            if (x !== y) pixels[x][y] = shade[key] ?? key;
        }
    }
}

function thread(pixels, endX, endY, pull) {
    const count = Math.max(endX-pull, pull-endY);
    for (let step = 0; step <= count; step++) {
        const x = pull + Math.round(step*(endX-pull)/count);
        const y = pull - Math.round(step*(pull-endY)/count);
        pixels[y][x] = pixels[x][y] = 'y';
    }
}

function arrow(pixels, tip, tail) {
    for (let i = tip; i <= tail; i++) pixels[i][i] = 'a';
    stamp(pixels, tip, tip, ['wv', 'vsk', ' ka']);
    stamp(pixels, tail-1, tail-1, ['gf', 'fr']);
}

function bow(phase) {
    const pixels = grid();
    // As tension rises the tips sweep back, while the wrapped grip stays in place.
    const ends = [
        ['       kkkk  kk','     kkwvvskkhk','    kwskkkgok','   kgmk', '    bk'],
        ['        kkkk','     kkkwvvtkkk','    kwtokkkkghk','   kgmk     kk', '    bk'],
        ['','      kkkkk','    kkwvvttkk','   kgokkksvgkkk','    bk   kkkghk','            kk'],
        ['','','     kkkkk','   kgwvvttk','    bokkkvsk kk','     k   kvgghk','          kkkk']
    ];
    const [x, y, pull] = [[13,1,7],[13,2,9],[13,4,11],[13,5,13]][phase];
    thread(pixels, x, y, pull);
    if (phase) arrow(pixels, Math.min(phase-1, 1), pull);
    limb(pixels, ends[phase]);
    limb(pixels, ['', '', '', '   hak', '    mk']);
    if (phase === 3) stamp(pixels, 1, 1, ['wv','vh','  k']);
    return pixels;
}

function crossbow(phase) {
    const pixels = grid();
    const draw = Math.min(3, phase);
    const ends = [
        ['     kkkkk','    khgvwtkk','    kobkkksvk','   kgk     kgok','    k       khk'],
        ['      kkk','     khgvtkk','    kgmkkkvtkk','   kgbk   ksgk','    kk     kkok','            khk'],
        ['','     kkkkk','    khgvwtkk','   kgbkkksvtk','    kk    ksgk','           kgok','            khk'],
        ['','     kkkk','    khgvwkk','   kgbkkkvtk','    kk   kvsk','          ksgkk','           kghk','             k']
    ];
    thread(pixels, 13, [4,5,6,6][draw], [9,10,11,12][draw]);
    limb(pixels, ends[draw]);
    stamp(pixels, 2, 2, [
        ' kkk',
        'kwggk',
        'kgvsmk',
        ' kmsvsk',
        '  ksvvsk',
        '   ksvtmk',
        '    ksmgok',
        '     kmhomk',
        '      komfbk',
        '       kmaobk',
        '        kbbogk',
        '         kkghk',
        '           kk'
    ]);
    loadBolt(pixels, phase);
    return pixels;
}

function loadBolt(pixels, phase) {
    if (phase === 4) arrow(pixels, 0, 10);
    if (phase === 5) {
        stamp(pixels, 0, 0, [
            'rrk', 'rlfk', 'kfvwk', ' kwhfk', '  kfgrk', '   krhk', '    kkg', '       a'
        ]);
    }
}

const bows = {
    drive:{
        // Upturned ivory tips, a divided limb and a brass loop at the rest.
        tips:[[14,0,7],[14,1,9],[14,3,11],[14,5,13]],
        arms:[
            ['             kwk','     kkkk   kvk','    kwvVHkkkgk','   kwjikkLGik','    vkk  kkk'],
            ['','      kkk    kwk','    kkwvHkk kvk','   kwjikkLGigk','    vkk  kkkk'],
            ['','','     kkkkk','   kwwvVHkk  kwk','    vkkkkLGigvk','          kkkk'],
            ['','','','   kwwvkk','    vkkVHkk','       kkLGikkwk','          kkgvk']
        ],
        grip:['','','  khkk','   HLgk','    iGk','     kk']
    },
    forge:{
        // Each draw pose extends the H/L inlay towards both brass nocks.
        tips:[[14,2,8],[14,3,10],[14,4,12],[14,6,13]],
        arms:[
            ['        kkkk','     kkkwhhgk k','    kwuffuujghhk','   kgjiikkkkiok','    kkk'],
            ['','       kkkkk','    kkwhhufgkkk','   kgLHfujjjghhk','    jkkkkkkkiok','     k'],
            ['','', '      kkkkk','   kkgLLHHffgkk','    jujjjjjuohhk','     kkkkkkkkok'],
            ['','','','   kkkkkk','    wvvufgkk','     LLLHHHgkkk','      kkkkijgHHk','          kkkok']
        ],
        grip:['','  kk','  hHkk','   Lgik','    mk']
    }
};
function recurvedBow(tier,phase) {
    const pixels = grid();
    const design = bows[tier];
    const [x,y,pull] = design.tips[phase];
    thread(pixels,x,y,pull);
    limb(pixels,design.arms[phase]);
    limb(pixels,design.grip);
    if (phase) arrow(pixels,Math.min(1,phase-1),pull);
    return pixels;
}

// Leave the two triangles between the stock, string and bent limbs open.
const crossbows = {
    drive:{
        tips:[[14,2,8],[14,3,10],[14,4,11],[14,5,12]],
        arms:[
            ['          kkk','       kkkwvgk','     kkwvuijogk','    kgvujkkkkhk','    Gikk     k'],
            ['','        kkkkk','      kkwvuvgk','    kghLHjjjogk','    Gikkkkkkkhk','             k'],
            ['','','       kkkkk','     kkwvuvvgk','    GhvLLHHjogk','     ikkkkkkkhk','             k'],
            ['','','','      kkkkk','    kgwLLLHHgk','    GjjjkkkkgHk','     kkk    khk']
        ],
        stock:[
            '  kk',' kwvk','kvHLgk',' kGjivk','  kgjuvk','   kijuik','    kijugk',
            '     kgHLgk','      kGomk','       kiujk','        kijuik','         kighk','          kgvk','           kk'
        ]
    },
    forge:{
        tips:[[14,4,9],[14,5,10],[14,6,11],[14,7,12]],
        arms:[
            ['     kkkkk','   kkwvhgukk','   kguujjufgk','    jikkkkijghk','     k    kkgoHk','            kkk'],
            ['      kkk','    kkwvhgk','   kguLHjufgk','    jikkkjijgk','     k    kkkghk','            koHk','             kk'],
            ['','     kkkkk','   kgwvvhguk','    ijLLHHufgk','     kkkkkiigk','          kkkghk','            koHk','             kk'],
            ['','','    kkkkk','   kgwvhguukk','    ijLLLHHHgk','     kkkkkiigk','          kkkghk','            koHk']
        ],
        stock:[
            ' kk','kwhgk','khjuk',' kgvugk','  kgvjgk','   kgvjgk','    kghHik',
            '     kiLujk','      kgHhkk','       kjjmgk','        kjujgkk','         kgjugk',
            '          kwhk','           kk'
        ]
    }
};

function arbalest(tier,phase) {
    const pixels = grid();
    const design = crossbows[tier];
    const draw = Math.min(phase,3);
    thread(pixels,...design.tips[draw]);
    limb(pixels,design.arms[draw]);
    const start = tier === 'drive' ? 2 : 1;
    stamp(pixels,start,start,design.stock);
    loadBolt(pixels,phase);
    return pixels;
}

function preview(rows) {
    const gap = 20;
    const scale = 5;
    fs.mkdirSync('build', {recursive:true});
    png('build/hunting-gear.png', rows[0].length*gap*scale, rows.length*gap*scale, (px, py) => {
        const x = Math.floor(px/scale), y = Math.floor(py/scale);
        const frame = rows[Math.floor(y/gap)][Math.floor(x/gap)];
        const key = frame.pixels[y%gap-2]?.[x%gap-2];
        if (x%gap === 19 || y%gap === 19) return 0x28232a;
        return frame.colors[key] ?? 0x989490;
    });
}

// Use rows of adjoining solids. String and shafts stay fine even along the edge of the model.
const {geometry, handViews} = require('./held-weapons.cjs');

function transform(rotation, translation, size) {
    return {rotation, translation, scale:[size,size,size]};
}

function display(kind, phase) {
    // Charging lowers the hand, while a loaded stock moves to the centre of the view.
    const pulling = phase >= 1 && phase <= 3;
    const crossbowHeight = pulling ? 6.4 : (phase === 0 ? 4.6 : 5.7);
    const crossbowTilt = pulling ? -66 : -88;
    const hands = {
        spear: [
            transform([0,-88,19], [1.1,1.95,.8], .72),
            transform([0,92,-19], [1.1,1.95,.8], .72),
            transform([0,-90,47], [0,4.4,.4], 1.08),
            transform([0,90,-47], [0,4.4,.4], 1.08)
        ],
        bow: [
            transform([0,-87,23], [1.1,2.9,1.1], .66),
            transform([0,87,-23], [1.1,2.9,1.1], .66),
            transform([-78,-98,-42], [-1,-1.85,2.25], .84),
            transform([-78,82,42], [-1,-1.85,2.25], .84)
        ],
        crossbow: [
            transform([crossbowTilt,0,-54], [1.1,crossbowHeight,1.1], .66),
            transform([crossbowTilt,0,36], [1.1,crossbowHeight,1.1], .66),
            transform([-90,0,-58], [1.95,.1,-2.8], .84),
            transform([-90,0,32], [1.95,.1,-2.8], .84)
        ]
    }[kind];
    return {
        firstperson_righthand:hands[0], firstperson_lefthand:hands[1],
        thirdperson_righthand:hands[2], thirdperson_lefthand:hands[3],
        gui:transform([0,0,0],[0,0,0],.94),
        ground:transform([0,0,0],[0,2,0],.5),
        fixed:transform([0,180,0],[0,0,0],.95)
    };
}

function write(name, model) {
    const {elements, ...fields} = model;
    let text = JSON.stringify(fields, null, 2);
    if (elements) {
        const rows = elements.map(part => JSON.stringify(part));
        text = text.slice(0,-2)+',\n  "elements": [\n    '+rows.join(',\n    ')+'\n  ]\n}';
    }
    fs.writeFileSync(root+'models/item/'+name+'.json', text+'\n');
}

const frames = [[], [], [], [], []];
function texture(name, pixels, colors, row) {
    frames[row].push({pixels,colors});
    png(root+'textures/item/'+name+'.png', 16,16, (x,y) => colors[pixels[y][x]]);
    return {layer0:'pyrion:item/'+name, particle:'#layer0'};
}

// A depleted model has its own complete set of draw poses, including both loaded variants.
// The last matching override wins in the 1.21.1 renderer.
function equipment(kind, draw, upgraded) {
    const poses = [['', {}]];
    if (kind !== 'spear') {
        poses.push(['_pulling_0', {pulling:1}], ['_pulling_1', {pulling:1,pull:.58}],
            ['_pulling_2', {pulling:1,pull:1}]);
    }
    if (kind === 'crossbow') {
        poses.push(['_arrow', {charged:1}], ['_firework', {charged:1,firework:1}]);
    }
    for (const driven of [false,true]) {
        const id = (driven ? 'driven_' : 'pyrion_steel_') + kind;
        const overrides = poses.slice(1).map(([suffix,predicate]) => ({predicate, model:'pyrion:item/'+id+suffix}));
        if (driven) {
            for (const [suffix,predicate] of poses) {
                overrides.push({predicate:{...predicate,'pyrion:depleted':1}, model:'pyrion:item/'+id+suffix+'_cold'});
            }
            for (const empty of [false,true]) {
                for (const [suffix,predicate] of poses) {
                    const state = {...predicate,'pyrion:reinforced':1};
                    if (empty) state['pyrion:depleted'] = 1;
                    const name = 'reinforced_'+kind+suffix+(empty?'_cold':'');
                    overrides.push({predicate:state,model:'pyrion:item/'+name});
                }
            }
        }
        for (const [phase,[suffix]] of poses.entries()) {
            const pixels = driven ? upgraded('drive',phase) : draw(phase);
            const name = id+suffix;
            function variant(id, tier, art, charged, empty) {
                const shape = id+'_shape';
                const poses = display(kind, phase);
                const textures = texture(id,art,charged,tier==='steel'?0:tier==='drive'?2:4);
                write(shape, {
                    display:poses, textures, elements:geometry(art)
                });
                function item(layers) {
                    const hand = {parent:'pyrion:item/'+shape,textures:layers};
                    const {gui,ground,fixed} = poses;
                    return {
                        loader:'neoforge:separate_transforms',gui_light:'front',
                        textures:{particle:layers.layer0},
                        base:{parent:'minecraft:item/generated',textures:layers,display:{gui,ground,fixed}},
                        perspectives:Object.fromEntries(handViews.map(view=>[view,hand]))
                    };
                }
                const base = item(textures);
                if (tier !== 'forge' && !phase && overrides.length) base.overrides = overrides;
                write(id,base);
                if (empty) {
                    const unlit = texture(id+'_cold',art,empty,tier==='drive'?1:3);
                    write(id+'_cold',item(unlit));
                }
            }
            if (driven) {
                variant(name,'drive',pixels,litPalette,indigo);
                variant('reinforced_'+kind+suffix,'forge',upgraded('forge',phase),hotSteel,redSteel);
            } else {
                variant(name,'steel',pixels,palette);
            }
        }
    }
}

equipment('spear', () => spear('steel'), spear);
equipment('bow', bow, recurvedBow);
equipment('crossbow', crossbow, arbalest);
if (process.argv.includes('--preview')) preview(frames);
