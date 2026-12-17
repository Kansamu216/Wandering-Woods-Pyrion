// Run from the project root. Both covers use the same stepped wooden blank and leather hand loop.
const fs = require('node:fs');
const zlib = require('node:zlib');
const root = 'src/main/resources/assets/pyrion/';
const colors = {
    k: 0x251d26, d: 0x403440, s: 0x645761, t: 0x90817c, v: 0xbeb09a, w: 0xf1dfbd,
    b: 0x46282a, m: 0x74402d, o: 0xa16339, g: 0xd99650, h: 0xffd884,
    r: 0x672736, f: 0xa0363c, l: 0xdc5852
};
const steel = [
    '    kddd', '  kkvtvw', ' kwtsddd', ' kvdbmrb', ' ktdombg', ' ksgmbgt',
    ' ksbbgvs', ' ksmgwst', ' kdbgstd', ' kdmmbgs', '  ksbmrg', '  kdsmrb',
    '   kdsgm', '    kdst', '     kds', '       k'
];
const drive = [
    '    kmmm', '  kkgvwh', ' khgmkdo', ' kgdrrmh', ' ktdfmgk', ' ksgogvt',
    ' ksmgwhg', ' kgmhw+l', ' kommhg+', ' kdfmgoh', '  kgfrmg', '  kdomrg',
    '   kdkgf', '    kdmg', '     kdg', '       k'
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
    const palette = {...colors, '+': charged ? 0xffeb9c : 0x77333d};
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

// Contiguous rows are one solid part. Only expose steps on the wider side of each join.
const outline = [[4,1],[2,1],[1,8],[2,2],[3,1],[4,1],[5,1],[7,1]];
let row = 0;
for (const [i,[inset,height]] of outline.entries()) {
    const above = outline[i-1]?.[0] ?? 8;
    const below = outline[i+1]?.[0] ?? 8;
    section(inset,row,16-2*inset,height,7.25,8.75,'d',above > inset && 'v',below > inset && 'k');
    row += height;
}
for (const x of [1,14]) section(x,2,1,8,8.75,9,'s','v','d');
section(4,0,8,2,8.75,9,'s','v','d');
section(6,5,4,6,8.75,9.32,'m','g','b');
for (const x of [5,10]) section(x,6,1,4,8.75,9.22,'m','g','b');
section(7,6,2,4,9.32,9.82,'m','g','b');
for (const y of [4,11]) section(7,y,2,1,5.2,7.25,'m','o','b');
section(7.25,5,1.5,6,5.2,6.25,'b');
for (const y of [5.6,9.9]) section(7.25,y,1.5,.5,5,5.2,'o','m','b');

function write(name, model) {
    fs.writeFileSync(root+'models/item/'+name+'.json', JSON.stringify(model, null, 2)+'\n');
}
const transform = (rotation,translation,scale) => ({rotation, translation, scale:[scale,scale,scale]});
function hands(raised) {
    const first = raised ? transform([6,172,0],[-5.2,2.3,-3],.82)
                         : transform([14,151,-6],[-1.4,-.7,-3],.78);
    const third = raised ? transform([36,150,0],[1.2,3.3,0],1.04)
                         : transform([90,84,0],[3,0,0],1.04);
    return {firstperson_righthand:first,firstperson_lefthand:first,
        thirdperson_righthand:third,thirdperson_lefthand:third};
}
write('shield_frame', {
    textures:{particle:'#cover'}, gui_light:'front', elements,
    display:{
        ...hands(false),
        gui:transform([0,0,0],[0,0,0],.91),
        ground:transform([0,0,0],[0,3,0],.5),
        fixed:transform([0,180,0],[0,0,0],1)
    }
});
// The drive cover adds paired brass spring housings and a V-shaped vent under the boss.
for (const x of [3,12]) section(x,4,1,5,8.75,9.24,'m','g','b');
for (const x of [4,11]) section(x,5,1,2,8.75,9.12,'m','g','b');
for (const x of [6,9]) section(x,11,1,1,8.75,9.12,'m','g','b');
section(7,12,2,1,8.75,9.12,'m','g','b');
write('shield_drive_frame', {parent:'pyrion:item/shield_frame', elements});
const raised = {'pyrion:blocking':1}, charged = {'pyrion:charged':1};
const override = (name,predicate) => ({predicate,model:'pyrion:item/'+name});
for (const name of ['pyrion_steel_shield','driven_shield','driven_shield_lit']) {
    paint(name, name === 'pyrion_steel_shield' ? steel : drive, name.endsWith('_lit'));
    const parent = name === 'pyrion_steel_shield' ? 'shield_frame' : 'shield_drive_frame';
    const frame = {parent:'pyrion:item/'+parent,textures:{cover:'pyrion:item/'+name}};
    const overrides = [override(name+'_raised',raised)];
    if (name === 'driven_shield') {
        overrides.push(override('driven_shield_lit',charged),override('driven_shield_lit_raised',{...raised,...charged}));
    }
    write(name,{...frame,overrides});
    write(name+'_raised',{...frame,display:hands(true)});
}
