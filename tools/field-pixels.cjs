// Single-pixel brush and RGBA writer for the field kit and the apothecary.
const fs = require('node:fs');
const zlib = require('node:zlib');
const root = 'src/main/resources/assets/pyrion/';
const ink = {
    k:0x302232, q:0x473140, d:0x564859, s:0x827888, t:0xa3989a, v:0xd4c5b7, w:0xffedca,
    b:0x542d2c, m:0x814332, o:0xb5683b, g:0xefae57, h:0xffdc8a,
    p:0x782439, r:0xb7374b, f:0xea5c52, l:0xff9256, a:0xf3d69d,
    i:0x38334e, j:0x59516e, u:0x9d91a5, n:0xede2c5
};

function chunk(type, bytes) {
    const part = Buffer.alloc(12 + bytes.length);
    part.writeUInt32BE(bytes.length);
    part.write(type, 4);
    bytes.copy(part, 8);
    part.writeUInt32BE(zlib.crc32(part.subarray(4, -4)), 8 + bytes.length);
    return part;
}

function writeTile(name, rows, palette = ink) {
    const header = Buffer.alloc(13);
    header.writeUInt32BE(16, 0);
    header.writeUInt32BE(16, 4);
    header[8] = 8;
    header[9] = 6;
    const data = Buffer.alloc(65 * 16);
    for (const [y, row] of rows.entries()) {
        for (const [x, key] of [...row].entries()) {
            if (key === ' ') continue;
            if (x > 15 || y > 15 || palette[key] == null) throw Error([name,x,y,key].join(' '));
            data.writeUInt32BE(palette[key] * 256 + 255, y * 65 + 1 + x * 4);
        }
    }
    const buffer = Buffer.concat([Buffer.from('89504e470d0a1a0a', 'hex'), chunk('IHDR', header),
        chunk('IDAT', zlib.deflateSync(data)), chunk('IEND', Buffer.alloc(0))]);
    fs.writeFileSync(root+'textures/'+name+'.png', buffer);
}

function grid() {
    return Array.from({length:16}, () => Array(16).fill(' '));
}

function stamp(sheet, x, y, strokes) {
    for (const [dy, row] of strokes.entries()) {
        for (const [dx, key] of [...row].entries()) {
            if (key !== ' ') sheet[y+dy][x+dx] = key === '.' ? ' ' : key;
        }
    }
}

function edge(sheet) {
    const result = sheet.map(row => [...row]);
    for (let y = 0; y < 16; y++) {
        for (let x = 0; x < 16; x++) {
            if (sheet[y][x] !== ' ') continue;
            if ([sheet[y][x-1],sheet[y][x+1],sheet[y-1]?.[x],sheet[y+1]?.[x]].some(k => k && k !== ' ')) {
                result[y][x] = 'k';
            }
        }
    }
    return result;
}
module.exports = {root, ink, grid, stamp, edge, writeTile};
