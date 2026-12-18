// Pixel source for the three armour sets. Run with node tools/driven-armor.cjs.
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

// The first row of each swatch also shades thin, fractional-depth bevels.
// Keep the 40 × 20 cell layout in sync with the model builders.
const steel = [
    ['586178','828598','a3a6b6','bdbec7'], // shadow steel
    ['8991a4','b7bdc6','deddd4','fff0d7'], // plate
    ['251c2c','312333','493748','654b51'], // lining
    ['a6a2a5','dcd5c2','f7e4c4','fff5dc'], // honed edge
    ['4b2a2d','663b34','854933','a95f39'], // oiled leather
    ['723b31','985132','b76c41','d9975b'], // strap
    ['ad805b','d6b791','f1d5aa','ffebc4'], // windweave
    ['312333','432e31','624235','825336']  // boot sole
];
const driven = [
    ['1d2037','2b3151','414e75','627197'], // tempered steel
    ['303557','4c5c8a','6d7da6','98a2bf'], // plate
    steel[2], steel[3],
    steel[4], steel[5], steel[6],
    ['201826','302233','523744','774638'], // exhaust
    ['713937','a55636','c57a41','df9d51'], // aged brass
    ['b5683b','d38c46','efae57','ffdb86'], // burnished bevel
    ['191a2e','20223e','2e3151','444c72'], // undercoat
    ['8d8185','c1ac97','d9cab3','eed9b3'], // mantle
    ['8d263f','b43141','dc4541','ff7950'], // garnet
    ['dc4541','ff784b','ff9c52','ffcf7d'], // hot ports
    ['c9bba0','f0dfbb','ffeccc','fff9df'], // folded ivory scarf
    ['413342','67596c','8b7f8d','ada1a0'], // toe cap
    ['773731','a84a38','c76642','e39361'], // red enamel
    ['dca568','f7dca6','ffecc0','fff1d1'], // glint
    ['503037','6e3831','8c4236','b55f42'], // oxblood leather
    ['bc523a','ef7145','ff9354','ffd587'], // amplify
    ['8d345f','cc497d','f368ab','ffb1d8'], // spread
    ['358878','45b89a','68edb3','bcffd5'], // chain
    ['27539b','3473b9','519ffb','ace1ff'], // tide
    ['623998','9454da','b68aff','e6c6ff'], // flight
    ['a66426','cc9325','ffca42','ffea92'], // warmth
    ['912339','be2534','fd3940','ff8a67'], // fire
    ['19262b','253538','374845','516355'], // pine green undercoat
    ['56505a','85776d','b4997a','d3b789'], // brushed bronze
    ['a66b43','d29552','edc580','ffe1a1'], // polished lip
    ['813e34','ae533f','d9754d','eda367']  // hammered copper
];
function atlas(name, finishes) {
    texture('models/armor/' + name, 160, Math.ceil(finishes.length / 4) * 20, (u, v) => {
        const index = Math.floor(u / 40) + Math.floor(v / 20) * 4;
        if (index >= finishes.length) return null;
        const x = u % 40, y = v % 20;
        if (index >= 19 && index <= 25) return finishes[index][x === 0 ? 2 : 1];
        const sheen = (x + Math.floor(y / 2) + 2 * index) % 13;
        let tone = sheen < 2 ? 2 : sheen < 9 ? 1 : 0;
        if (y === 0 || y === 9) tone = sheen < 4 ? 3 : 2;
        if (index === 3 || index === 6 || index === 9) {
            tone = sheen < 4 ? 3 : sheen < 9 ? 2 : 1;
        }
        if (index === 7) tone = y % 2 ? 2 : 0;
        return finishes[index][tone];
    });
}
atlas('pyrion_steel_layer_1', steel);
atlas('pyrion_steel_layer_2', steel);
atlas('driven', driven);

const colors = {
    X:'291d2b', k:'433449', a:'615568', s:'827887', l:'ada2a3', w:'d6c8b5', h:'ffe8c0',
    b:'63362f', c:'995131', t:'c6824c', g:'ce783c', y:'efae57', r:'852640', R:'c04151',
    f:'ff8650', p:'ffce83', e:'e25239', n:'22243c', v:'344575', u:'556ba0', d:'8b9cc2',
    m:'253538', z:'43554c', o:'923c32', T:'bf5839', G:'dfa357', W:'ffe4ab', L:'ffcf76', F:'ff794e'
};
// Paired silhouettes share their bounds so mixed sets line up on the hotbar.
const icons = {
    pyrion_steel_helmet: [
        '.....XXXXXX.....',
        '...XXwhhwwlXX...',
        '..XhwwwwlllsaX..',
        '.XwwllllssslwaX.',
        '.XwlshhhwwwllaX.',
        '.XshllaaaaaaskX.',
        '.XsaXkkkkkkXasX.',
        '.XskX......XklX.',
        '.XtcX......XcsX.',
        '.XhcX......XbbX.',
        '.XbsX......XsaX.',
        '..XX........XX..'
    ],
    driven_helmet: [
        '....XXXXXXXX....',
        '..XXdduuuuvvXX..',
        '.XddduuuuvvvvnX.',
        '.XuuuvvvvvvgynX.',
        '.XhhwwwlllgLFgX.',
        '.XvvnnnnnnngvnX.',
        '.XvnX......XnvX.',
        '.XunX......XnuX.',
        '.XdnX......XnvX.',
        '.XgtX......XcgX.',
        '..XX........XX..'
    ],
    pyrion_steel_chestplate: [
        '..XXX......XXX..',
        '.XhwlX....XlwkX.',
        'XwlsstXXXXthslkX',
        'XlssbwhlltcbssaX',
        'XwwlaklshtkswwsX',
        'XaskXlsctsaXakkX',
        '.XX.XwhbcllX.XX.',
        '....XscwssaX....',
        '....XcbasakX....',
        '....XwllssaX....',
        '....XsaakkbX....',
        '....XthtcbcX....',
        '....XbbbaakX....',
        '.....XXXXXX.....'
    ],
    driven_chestplate: [
        '..XXX......XXX..',
        '.XhwXX....XXudX.',
        'XhwwwhXXXXhvvvnX',
        'XwwlllhhhwgygnnX',
        'XllswwwwlFLyXvnX',
        'XgtXullwwggwXkgX',
        '.XXnduuuvnwlX.X.',
        '...XuuuvvnhlX...',
        '...XuvvvvnwlX...',
        '...XvvnnnntsX...',
        '...XgttgttccX...',
        '...XnvvnnnnnX...',
        '....XXXXXXXX....'
    ],
    pyrion_steel_leggings: [
        '..XXXXXXXXXXXX..',
        '..XthtclwtctcX..',
        '..XcbbcascbbcX..',
        '..XwlsskkaslsX..',
        '..XlssaXXkalsX..',
        '..XasaX..XsakX..',
        '..XwhcX..XwhcX..',
        '..XtbcX..XtbcX..',
        '..XbkaX..XbkaX..',
        '..XwlsX..XlssX..',
        '..XlsaX..XsaaX..',
        '..XaskX..XakkX..',
        '..XkkX....XkkX..',
        '...XX......XX...'
    ],
    driven_leggings: [
        '..XXXXXXXXXXXX..',
        '..XttcFLgcttcX..',
        '..XbbccochwwlX..',
        '..XduuuvvhwwlX..',
        '..XuuvvnXwwlsX..',
        '..XvvnX..XwlsX..',
        '..XduuX..XwtcX..',
        '..XuvvX..XwwlX..',
        '..XnnnX..XnnnX..',
        '..XduvX..XduvX..',
        '..XuvnX..XuvnX..',
        '..XgtnX..XgtnX..',
        '..XnnX....XnnX..',
        '...XX......XX...'
    ],
    pyrion_steel_boots: [
        '...XXXXX..XXXXX.',
        '...XthcX..XthcX.',
        '...XcbtX..XcbtX.',
        '...XwlbX..XwlbX.',
        '...XlscX..XlscX.',
        '...XsabX..XsabX.',
        '...XctcX..XctcX.',
        '..XwlsbX.XwlsbX.',
        '.XhlsakXXhlsakX.',
        'XwlsakkXwlsakkX.',
        'XsakkbXXsakkbXX.',
        'XbbbbX.XbbbbX...',
        '.XXXX...XXXX....'
    ],
    driven_boots: [
        '...XXXXXX.XXXXX.',
        '...XhwwlX.XwwlX.',
        '...XuvvnX.XuvnX.',
        '...XduvnX.XdvnX.',
        '...XuvvnX.XuvnX.',
        '...XFLcnX.XLFnX.',
        '..XuvvnX.XuvvnX.',
        '.XduuvnXXduuvnX.',
        'XhwlvnnXhwlvnnX.',
        'XvunnnXXvunnnXX.',
        'XnnnnX.XnnnnX...',
        '.XXXX...XXXX....'
    ],
    reinforced_helmet: [
        '.....XXXXXX.....',
        '...XXwwhhwlXX...',
        '..XhwllwwlsaX...',
        '..XwlsaGGlsaXX..',
        '.XTTToGLFGoooTX.',
        'XhWWGGygtygggttX',
        '.XksaXXXXXXaskX.',
        '.XtlX......XstX.',
        '.XwGX......XltX.',
        '.XGoX......XGoX.',
        '.XoX........XoX.',
        '..X..........X..'
    ],
    reinforced_chestplate: [
        '..XXX......XXX..',
        '.XhwwX....XwwlX.',
        'XhwwllXXXXwllsaX',
        'XwlsGToooTGGssaX',
        'XGttXTTTTooXGttX',
        'XTooXwTGGoTXTooX',
        '.XXXwllLFllsXXX.',
        '...XhwwlwllsX...',
        '...XwllsssskX...',
        '...XGGttttccX...',
        '...XzzmmmmmmX...',
        '...XTTooToooX...',
        '....XXXXXXXX....'
    ],
    reinforced_leggings: [
        '..XXXXXXXXXXXX..',
        '..XToooGoTooTX..',
        '..XbbtGLFctbbX..',
        '.XwllszmmzlllsX.',
        '.XhwwlmXXmwllsX.',
        '.XGtttX..XGtttX.',
        '.XTTooX..XTTooX.',
        '.XGttcX..XGttcX.',
        '..XzzmX..XzzmX..',
        '..XwlsX..XwlsX..',
        '..XGGtX..XGGtX..',
        '..XmmmX..XmmmX..',
        '...XXX....XXX...'
    ],
    reinforced_boots: [
        '...XXXXX..XXXXX.',
        '..XhWGtX.XhWGtX.',
        '..XTTToX.XTTToX.',
        '..XzmmkX.XzmmkX.',
        '..XwlsmX.XwlsmX.',
        '..XFLtmX.XFLtmX.',
        '..XTTomX.XTTomX.',
        '.XhwlomXXhwlomX.',
        'XhwwlsmXhwwlsmX.',
        'XGttcmXXGttcmXX.',
        'XmmmmX.XmmmmX...',
        '.XXXX...XXXX....'
    ]
};
for (const [piece, rows] of Object.entries(icons)) {
    if (rows.length > 16 || rows.some(row => row.length !== 16 || [...row].some(p => p !== '.' && !colors[p]))) {
        throw Error('Invalid sprite ' + piece);
    }
    const top = Math.floor((16 - rows.length) / 2);
    const steelPiece = piece.startsWith('pyrion_steel_');
    for (const suffix of steelPiece ? [''] : ['', '_cold']) {
        const name = piece + suffix;
        const palette = suffix ? {...colors, L:'867781', F:'4d3945'} : colors;
        texture('item/' + name, 16, 16, (x, y) => palette[rows[y - top]?.[x]]);
        const model = {parent: 'minecraft:item/generated', textures: {layer0: 'pyrion:item/' + name}};
        if (piece.startsWith('driven_') && !suffix) {
            const reinforced = 'pyrion:item/' + piece.replace('driven_', 'reinforced_');
            model.overrides = [
                {predicate: {'pyrion:depleted': 1}, model: 'pyrion:item/' + piece + '_cold'},
                {predicate: {'pyrion:reinforced': 1}, model: reinforced},
                {predicate: {'pyrion:reinforced': 1, 'pyrion:depleted': 1}, model: reinforced + '_cold'}
            ];
        }
        const file = path.join(root, 'models/item', name + '.json');
        fs.writeFileSync(file, JSON.stringify(model, null, 2) + '\n');
    }
}
