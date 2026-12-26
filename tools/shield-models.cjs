// The three shields share hand placement and a leather grip. Each cover has its own section profile.
const fs = require('node:fs');
const zlib = require('node:zlib');
const root = 'src/main/resources/assets/pyrion/';
const colors = {
    ...require('./field-pixels.cjs').ink
};
const steel = [
    '    kddd', '  kkvtvw', ' kwtsddd', ' kvdbmmb', ' ktdombg', ' ksvmbgt',
    ' ksmbgvs', ' ksmgwst', ' kdlgstd', ' kdmmbgs', '  ksbmog', '  kdsmrb',
    '   kdsgm', '    kdst', '     kds', '       k'
];
const drive = [
    '        ', '     kkk', '   kkwvv', '  kwvsij', '  kvijuo', ' kiujugw',
    ' kuidgvi', ' kvjiog+', ' ktijog+', ' ksjuguo', ' kviijug', '  kvijju',
    '  ksviju', '   kkvso', '     kkk', '        '
];
const forged = [
    '     kkk', '  kkkwhv', ' kwvvrrj', ' kvjrrvg', ' kvjrvgw', ' kvjgroi',
    ' kviijhg', ' ktijgh+', ' ktijgo+', '  kvijog', '  ksjrgv', '   kvjro',
    '    ksvr', '     ksv', '      ko', '       k'
];

function chunk(name, bytes) {
    const data = Buffer.alloc(bytes.length + 12);
    data.writeUInt32BE(bytes.length);
    data.write(name, 4);
    bytes.copy(data, 8);
    data.writeUInt32BE(zlib.crc32(data.subarray(4, -4)), data.length - 4);
    return data;
}

function paint(name, rows, charged) {
    const pixels = Buffer.alloc(32 * 97);
    const shade = {w:'v', v:'t', t:'s', h:'g', g:'o', s:'d', f:'r', o:'m'};
    const palette = {...colors, i:0x20243c, j:0x344070, u:0x6974a0, V:0xc9bdab, '+': charged ? 0xffeb9c : 0x77333d};
    if (name.startsWith('reinforced_')) {
        Object.assign(palette,{i:0x442934,j:0x733641,r:0xb94742,k:0x2c202a,
            o:0xac623d,g:0xd5974b,h:0xffce7d,w:0xffeac9,v:0xd5bfa6});
    }
    if (charged) palette.l = 0xff9356;
    function pixel(x, y, key) {
        pixels.writeUIntBE(palette[key], 1 + y*97 + x*3, 3);
    }
    for (let y = 0; y < 16; ++y) {
        for (let x = 0; x < 16; ++x) {
            const column = Math.min(x, 15-x);
            const key = rows[y][column].trim() || 'k';
            pixel(x, y, x >= 8 ? shade[key] || key : key);
            let wood = ['m','b','m','o'][x % 4];
            if ((x*31 + y*19) % 7 < 2) wood = 'm';
            if (y === 4 || y === 11) wood = column === 3 ? 'g' : 'b';
            if (column === rows[y].search(/\S/)) wood = 'd';
            pixel(16+x, y, wood);
        }
    }
    // Broad swatches keep narrow edge UVs readable at lower mip levels.
    ['d','s','m','g','k','b','o','v'].forEach((key, i) => {
        for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
            pixel(8*(i%4)+x, 16+8*Math.floor(i/4)+y, key);
        }
    });
    const header = Buffer.from([0,0,0,32,0,0,0,32,8,2,0,0,0]);
    const png = Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'), chunk('IHDR',header),
        chunk('IDAT',zlib.deflateSync(pixels)), chunk('IEND',Buffer.alloc(0))]);
    fs.writeFileSync(root+'textures/item/'+name+'.png', png);
}

const elements = [];
const face = uv => ({uv, texture:'#cover'});
function tone(color) {
    const index = 'dsmgkbov'.indexOf(color);
    const x = 4*(index%4), y = 8+4*Math.floor(index/4);
    return face([x+1,y+1,x+3,y+3]);
}
function section(x, y, width, height, back, front, edge, top, bottom) {
    const from = [x,16-y-height,back], to = [x+width,16-y,front];
    const u = x/2, v = y/2, right = (x+width)/2, low = (y+height)/2;
    const faces = {east:tone(edge), west:tone(edge)};
    if (front > 7.25) faces.south = face([u,v,right,low]);
    if (back === 7.25) faces.north = face([16-right,v,16-u,low]);
    if (back < 7.25) {
        faces.north = tone(edge);
        if (front < 7.25) faces.south = tone(edge);
    }
    if (top) faces.up = tone(top);
    if (bottom) faces.down = tone(bottom);
    elements.push({from,to,faces});
}

function blank(outline) {
    let row = 0;
    for (const [i,[inset,height]] of outline.entries()) {
        const above = outline[i-1]?.[0] ?? 8;
        const below = outline[i+1]?.[0] ?? 8;
        if (inset < 8) section(inset,row,16-2*inset,height,7.25,8.75,'d',above > inset && 'v',below > inset && 'k');
        row += height;
    }
    for (const y of [4,11]) section(7,y,2,1,5.2,7.25,'m','o','b');
    section(7.25,5,1.5,6,5.2,6.25,'b');
    for (const y of [5.6,9.9]) section(7.25,y,1.5,.5,5,5.2,'o','m','b');
}

blank([[4,1],[2,1],[1,8],[2,2],[3,1],[4,1],[5,1],[7,1]]);
for (const x of [1,14]) section(x,2,1,8,8.75,9,'s','v','d');
section(4,0,8,2,8.75,9,'s','v','d');
section(6,5,4,6,8.75,9.32,'m','g','b');
for (const x of [5,10]) section(x,6,1,4,8.75,9.22,'m','g','b');
section(7,6,2,4,9.32,9.82,'m','g','b');

function write(name, model) {
    fs.writeFileSync(root+'models/item/'+name+'.json', JSON.stringify(model, null, 2)+'\n');
}
const transform = (rotation,translation,scale) => ({rotation, translation, scale:[scale,scale,scale]});
// ShieldMotion pivots these resting transforms continuously during a block.
// Leave the reticle and the foot of a nearby enemy visible during a block.
const first = transform([14,151,-6],[-.5,-1.65,-3],.70);
const third = transform([90,84,0],[3,0,0],1.04);
write('shield_frame', {
    textures:{particle:'#cover'}, gui_light:'front', elements,
    display:{
        firstperson_righthand:first, firstperson_lefthand:first,
        thirdperson_righthand:third, thirdperson_lefthand:third,
        gui:transform([0,0,0],[0,0,0],.91),
        ground:transform([0,0,0],[0,3,0],.5),
        fixed:transform([0,180,0],[0,0,0],1)
    }
});
// An inset round shield with a floating lens held by four tapered tabs.
elements.length = 0;
blank([[8,1],[5,1],[3,1],[2,2],[1,6],[2,2],[3,1],[5,1],[8,1]]);
for (const x of [2,12]) section(x,6,2,4,8.75,9.06,'s','v','d');
for (const y of [2,12]) section(6,y,4,2,8.75,9.06,'s','v','d');
section(6,5,4,6,8.75,9.38,'m','g','b');
for (const x of [5,10]) section(x,6,1,4,8.75,9.17,'m','g','b');
section(7,6,2,4,9.38,9.94,'s','v','d');
write('shield_drive_frame', {parent:'pyrion:item/shield_frame', elements});

// A tapered heater shield. The centre boss sits below the pale folded rim.
elements.length = 0;
blank([[5,1],[2,1],[1,7],[2,2],[3,1],[4,1],[5,1],[6,1],[7,1]]);
section(5,0,6,2,8.75,9.06,'s','v','d');
for (const x of [1,13]) section(x,2,2,7,8.75,9.06,'s','v','d');
section(6,6,4,4,8.75,9.32,'m','g','b');
section(7,7,2,2,9.32,9.82,'s','v','d');
write('shield_forge_frame', {parent:'pyrion:item/shield_frame', elements});

const charged = {'pyrion:charged':1};
const override = (name,predicate) => ({predicate,model:'pyrion:item/'+name});
for (const name of ['pyrion_steel_shield','driven_shield','driven_shield_lit','reinforced_shield','reinforced_shield_lit']) {
    const base = name === 'pyrion_steel_shield';
    const redSteel = name.startsWith('reinforced_');
    paint(name, base ? steel : redSteel ? forged : drive, name.endsWith('_lit'));
    const parent = base ? 'shield_frame' : redSteel ? 'shield_forge_frame' : 'shield_drive_frame';
    const frame = {parent:'pyrion:item/'+parent,textures:{cover:'pyrion:item/'+name}};
    if (name === 'driven_shield') {
        const red = {'pyrion:reinforced':1};
        frame.overrides = [
            override('driven_shield_lit',charged),
            override('reinforced_shield',red),
            override('reinforced_shield_lit',{...red,...charged})
        ];
    }
    write(name,frame);
}
