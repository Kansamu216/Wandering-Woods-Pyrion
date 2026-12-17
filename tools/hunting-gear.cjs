// Run from the project root with Node 22+. Pass --preview to also inspect the animation frames.
const fs = require('node:fs');
const zlib = require('node:zlib');
const root = 'src/main/resources/assets/pyrion/';
const palette = {
    k: 0x322835, b: 0x46282a, m: 0x793e30, o: 0xa35c37, g: 0xd39556, h: 0xf6d294,
    d: 0x4c4249, s: 0x6e6265, t: 0x958687, v: 0xcbbbac, w: 0xfff1cf,
    r: 0x692837, f: 0xc3384d, l: 0xec626a, y: 0xbcb0a2, a: 0xf3d69d,
    // Inlaid glass, copper channel and the two ends of the live seam.
    C: 0x594456, G: 0xa86a46, L: 0x706377, H: 0xa5999a
};
const litPalette = {...palette, C: 0x902443, G: 0xd29452, L: 0xe44851, H: 0xffab6e};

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
        for (const [column, key] of [...strip].entries()) {
            if (key !== ' ') pixels[y+row][x+column] = key;
        }
    }
}

function spear(driven) {
    const pixels = grid();
    stamp(pixels, 0, 0, [
        '              kw',
        '            kkwk',
        '           kwvvk',
        '          kwvtk',
        '         kwvtk',
        '        kwvtk',
        '         ksk',
        '       khok',
        '      kfmk',
        '     klrk',
        '    kgmk',
        '   kokk',
        '  kgmk',
        ' khbk',
        'kgmk',
        ' kk'
    ]);
    if (driven) {
        stamp(pixels, 6, 1, [
            '       kwk',
            '     kwvHk',
            '   kkwvHsk',
            '  kkvwLdk',
            ' kGGHLCvkk',
            '  kCLGkk',
            ' kgdGk',
            'mGkk'
        ]);
        stamp(pixels, 1, 12, [' kGm','khC','GC']);
    } else {
        stamp(pixels, 7, 3, ['   kwvtk', ' kkwfsk', ' kwfrvkk', '  khokk', ' kgmk']);
    }
    return pixels;
}

// A row of the upper limb reflects to a column of the lower limb. Darken the underside.
function limb(pixels, rows) {
    const shade = {w:'v', v:'t', t:'s', h:'g', g:'o', o:'m', l:'f', H:'L', G:'o'};
    for (const [y, row] of rows.entries()) {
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

function bow(driven, phase) {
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
    if (driven) {
        limb(pixels, ['', '', '  kkk', '   wHGk', '    LCGk', '     hk']);
    } else {
        limb(pixels, ['', '', '', '   hfk', '    rk']);
    }
    if (phase === 3) stamp(pixels, 1, 1, ['wv','vh','  k']);
    return pixels;
}

function crossbow(driven, phase) {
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
        '       kmrfbk',
        '        kbbogk',
        '         kkghk',
        '           kk'
    ]);
    if (driven) {
        limb(pixels, ['', '     kk', '  kGGHCk','   wLCk','    Ldk','     Gk','      Hk','       Lmk','        CGk']);
        stamp(pixels, 10, 10, ['HLk', 'LCGk',' Gkk']);
    }
    if (phase === 4) arrow(pixels, 0, 10);
    if (phase === 5) {
        stamp(pixels, 0, 0, [
            'rrk', 'rlfk', 'kfvwk', ' kwhfk', '  kfgrk', '   krhk', '    kkg', '       a'
        ]);
    }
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
function depth(key) {
    if (key === 'y') return .23;
    if (key === 'a') return .39;
    if ('wvsdk'.includes(key)) return .55;
    if ('gGhHL'.includes(key)) return .86;
    return .72;
}

function modelParts(pixels) {
    const parts = [];
    const face = uv => ({texture:'#layer0', uv});
    for (const [y,row] of pixels.entries()) {
        let x = 0;
        while (x < 16) {
            if (row[x] === ' ') {
                ++x;
                continue;
            }
            const half = depth(row[x]);
            let end = x+1;
            while (end < 16 && row[end] !== ' ' && depth(row[end]) === half) ++end;
            const front = face([x,y,end,y+1]);
            const faces = {south:front, north:face([end,y,x,y+1]), up:front, down:front};
            if (x === 0 || row[x-1] === ' ' || depth(row[x-1]) < half) faces.west = face([x,y,x+1,y+1]);
            if (end === 16 || row[end] === ' ' || depth(row[end]) < half) faces.east = face([end-1,y,end,y+1]);
            parts.push({from:[x,15-y,8-half], to:[end,16-y,8+half], faces});
            x = end;
        }
    }
    return parts;
}

function transform(rotation, translation, size) {
    return {rotation, translation, scale:[size,size,size]};
}

function display(kind) {
    const hands = {
        spear: [
            transform([0,-88,19], [1.1,1.95,.8], .72),
            transform([0,88,19], [1.1,1.95,1.3], .72),
            transform([0,-90,47], [0,2.1,.4], .94),
            transform([0,90,47], [0,2.1,.4], .94)
        ],
        bow: [
            transform([0,-87,23], [1.1,2.9,1.1], .66),
            transform([0,87,-23], [1.1,2.9,1.1], .66),
            transform([-78,-98,-42], [-1,-1.85,2.25], .84),
            transform([-78,82,42], [-1,-1.85,2.25], .84)
        ],
        crossbow: [
            transform([-88,0,-54], [1.1,3,1.1], .66),
            transform([-88,0,36], [1.1,3,1.1], .66),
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

const frames = [[], [], []];
function texture(name, pixels, colors, row) {
    frames[row].push({pixels,colors});
    png(root+'textures/item/'+name+'.png', 16,16, (x,y) => colors[pixels[y][x]]);
    return {layer0:'pyrion:item/'+name, particle:'#layer0'};
}

// A depleted model has its own complete set of draw poses, including both loaded variants.
// The last matching override wins in the 1.21.1 renderer.
function equipment(kind, draw) {
    const poses = [['', {}]];
    if (kind !== 'spear') {
        poses.push(['_pulling_0', {pulling:1}], ['_pulling_1', {pulling:1,pull:.58}],
            ['_pulling_2', {pulling:1,pull:kind === 'bow' ? .9 : 1}]);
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
        }
        for (const [phase,[suffix]] of poses.entries()) {
            const pixels = draw(driven, phase);
            const name = id+suffix;
            const model = {
                gui_light:'front',
                display:display(kind),
                textures:texture(name, pixels, driven ? litPalette : palette, driven ? 2 : 0),
                elements:modelParts(pixels)
            };
            if (!driven) {
                if (!phase && overrides.length) model.overrides = overrides;
                write(name, model);
                continue;
            }
            // Share the solids between glass states without a parent/override cycle.
            const shape = name+'_shape';
            const parent = 'pyrion:item/'+shape;
            write(shape,model);
            write(name,phase ? {parent} : {parent,overrides});
            write(name+'_cold',{parent,textures:texture(name+'_cold',pixels,palette,1)});
        }
    }
}

equipment('spear', spear);
equipment('bow', bow);
equipment('crossbow', crossbow);
if (process.argv.includes('--preview')) preview(frames);
