const fs = require('node:fs');
const zlib = require('node:zlib');

function chunk(name, bytes) {
    const block = Buffer.alloc(bytes.length + 12);
    block.writeUInt32BE(bytes.length);
    block.write(name, 4);
    bytes.copy(block, 8);
    block.writeUInt32BE(zlib.crc32(block.subarray(4, -4)), block.length - 4);
    return block;
}

function tile(name, colors, sample, folder = 'block', size = 16) {
    const stride = size * 4 + 1;
    const pixels = Buffer.alloc(stride * size);
    for (let y = 0; y < size; y++) {
        for (let x = 0; x < size; x++) {
            const ink = sample(x, y);
            if (ink < 0) continue;
            const offset = y * stride + x * 4 + 1;
            pixels.writeUIntBE(colors[ink], offset, 3);
            pixels[offset + 3] = 255;
        }
    }
    const header = Buffer.from([0,0,0,16,0,0,0,16,8,6,0,0,0]);
    header.writeUInt32BE(size, 0);
    header.writeUInt32BE(size, 4);
    fs.writeFileSync('src/main/resources/assets/pyrion/textures/' + folder + '/' + name + '.png', Buffer.concat([
        Buffer.from('89504e470d0a1a0a', 'hex'), chunk('IHDR', header),
        chunk('IDAT', zlib.deflateSync(pixels)), chunk('IEND', Buffer.alloc(0))
    ]));
}

module.exports = { tile };
