// Pixel source for the driven armour. Run with node tools/driven-armor.cjs.
const fs = require('node:fs');
const path = require('node:path');
const zlib = require('node:zlib');
const root = path.join(__dirname, '../src/main/resources/assets/pyrion');

function chunk(type, data) {
    const result = Buffer.alloc(data.length + 12);
    result.writeUInt32BE(data.length);
    result.write(type, 4);
    data.copy(result, 8);
    result.writeUInt32BE(zlib.crc32(result.subarray(4, -4)), result.length - 4);
    return result;
}

function texture(name, width, height, pixel) {
    const header = Buffer.from([0,0,0,width,0,0,0,height,8,6,0,0,0]);
    const stride = 1 + width * 4;
    const rows = Buffer.alloc(stride * height);
    for (let y = 0; y < height; y++) {
        for (let x = 0; x < width; x++) {
            const color = pixel(x, y);
            if (color) rows.writeUInt32BE(parseInt(color + 'ff', 16), y * stride + x * 4 + 1);
        }
    }
    fs.writeFileSync(path.join(root, 'textures', name + '.png'), Buffer.concat([
        Buffer.from('89504e470d0a1a0a', 'hex'), chunk('IHDR', header),
        chunk('IDAT', zlib.deflateSync(rows)), chunk('IEND', Buffer.alloc(0))
    ]));
}

// Dark to light. Order matches DrivenArmorModels.Finish. Grain is drawn in short
// strokes so that even a one-pixel trim picks up a few breaks in its colour.
const finishes = [
    ['1d233b','283452','394868','516184'], // blued iron
    ['35425f','4a6184','6683a1','92abc1'], // steel
    ['101424','191b30','26283d','33304a'], // lining
    ['72859e','9fbbce','c5d9df','edf4eb'], // silver
    ['804929','b97439','d79549','f4bc6f'], // brass
    ['cd8141','f5b450','ffe596','fff4b7'], // polished edge
    ['2a1924','482830','61372e','774536'], // hide
    ['512531','803f36','a65d3d','be7648'], // bindings
    ['212541','2a315c','374473','51578a'], // indigo cloth
    ['521b35','822441','a93648','cd504d'], // madder
    ['bc2527','ed4026','ff622b','ff9641'], // ruby
    ['f8872a','ffb137','ffd966','fff49d'], // fire
    ['942638','b7353d','d55242','f2764d'], // folded scarf
    ['303043','444d67','566681','7e8d9e'], // toe caps
    ['872036','ec9e50','ffd786','f5b96d'], // woven hem
    ['161321','272031','503844','7c4837']  // heel vent
];
const strokes = [
    '3322211222111122', '2211112122110211', '1121122211111011', '1112221111001112',
    '0222111101122211', '1111101112211110', '1211012211110012', '1011111101112211'
];
texture('models/armor/driven', 160, 64, (u, v) => {
    const index = Math.floor(u / 40) + Math.floor(v / 16) * 4;
    const x = u % 40, y = v % 16;
    let tone = Number(strokes[y % 8][(x + index * 3) % 16]);
    if (index === 8 || index === 9) tone = (x + 2*y) % 5 < 2 ? 2 : 1;
    if (index === 14) tone = (x + y) % 3 === 1 ? 1 : 2;
    if (index === 15) tone = y % 2 === 0 ? 0 : 2;
    return finishes[index][tone];
});

const colors = {
    X:'171525', k:'212540', a:'344370', s:'506891', l:'89a3c2', w:'cfdfec',
    b:'5b302b', c:'a15836', g:'dc9138', y:'ffcf70', r:'7a243a', R:'b53648',
    f:'ec5941', h:'fff6b8'
};
const icons = {
    helmet: [
        '................',
        '.....XXXXXX.....',
        '...XXllssaaXX...',
        '..XlsaaaakkasX..',
        '..XsakkXXXkgyX..',
        '..XakXX...XcgX..',
        '..XakX.....XkX..',
        '..XskX.....XaX..',
        '..XgkX.....XcX..',
        '..XakX...XXRrX..',
        '..XrRXXXXRfrXX..',
        '..XfRffRRrrX....',
        '...XrRRrrXX.....',
        '....XXXXX.......',
        '................',
        '................'
    ],
    chestplate: [
        '................',
        '...XXX....XXX...',
        '..XwlXrXXrXwlX..',
        '.XlsarRRRfcassX.',
        '.XwllffRryglssX.',
        '.XaaXrrrghXakX..',
        '..XXlsacbkXXX...',
        '...XwlcbsllX....',
        '...XacbkkaaX....',
        '...XcbsllssX....',
        '...XbkaaaakX....',
        '...XalsssskX....',
        '....XaaaaaX.....',
        '.....XXXXX......',
        '................',
        '................'
    ],
    leggings: [
        '................',
        '................',
        '..XXXXXXXXXXXX..',
        '..XccbgygbbbbX..',
        '..XbgbaakrRraX..',
        '..XbbXslXrRsaX..',
        '..XssaXXRrfakX..',
        '..XllsXXrgXlsX..',
        '..XkakX.XrXakX..',
        '..XssaX.XXaskX..',
        '..XwakX..XlakX..',
        '..XaaX....XaaX..',
        '..XXX......XXX..',
        '................',
        '................',
        '................'
    ],
    boots: [
        '................',
        '................',
        '...XXXXX..XXXXX.',
        '...XccbX..XccbX.',
        '...XwlbX..XwlbX.',
        '...XwlgX..XwlgX.',
        '...XslfX..XslfX.',
        '...XaacX..XaacX.',
        '..XlsXkX.XlsXkX.',
        '.XlsaXkXXlsaXkX.',
        '.XsakkXXXsakkXX.',
        '.XaaaX..XaaaX...',
        '.XXXX...XXXX....',
        '................',
        '................',
        '................'
    ]
};
for (const [piece, rows] of Object.entries(icons)) {
    if (rows.length !== 16 || rows.some(row => row.length !== 16 || [...row].some(p => p !== '.' && !colors[p]))) {
        throw Error(`Invalid sprite ${piece}`);
    }
    texture(`item/driven_${piece}`, 16, 16, (x, y) => colors[rows[y][x]]);
}
