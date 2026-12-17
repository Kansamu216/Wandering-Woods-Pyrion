// Run from the project root with node tools/horizon-trees.cjs.
const fs = require('node:fs');
const { tile } = require('./horizon-tile.cjs');
const resources = 'src/main/resources/';
const assets = 'assets/pyrion/';
const data = 'data/pyrion/';

const trees = {
    windplum: {
        bark: [0x432e3b,0x5b3c48,0x75505a,0x905f65,0xb9837b],
        cut: [0x764a53,0x985d64,0xb77370,0xc7847a,0xda9888,0xe8ae96],
        leaf: [0x432e40,0x5c3d51,0x75495d,0x91596b,0xab6975,0xd88e87],
        ribs: '0312124031230213',
        sway: [0,1,2,2,1,0,0,0],
        sprig: ['...45','..432','.341.','231..','1....'],
        sapling: [
            '................',
            '............fe..',
            '.........edecb..',
            '......feedcb..e.',
            '....edccbc3edcb.',
            '...dcb..23cbb...',
            '.......23..cc...',
            '...fed.23.......',
            '..edcb23...fe...',
            '...cb.13..edb...',
            '....1223aabb....',
            '.....13.........',
            '.....12.........',
            '.....12.........',
            '....1321........',
            '...11..21.......'
        ]
    },
    snowcedar: {
        bark: [0x49433e,0x635448,0x806b56,0x9c856d,0xb49d84],
        cut: [0x8c7357,0xad906f,0xc2ac88,0xd3bd9a,0xe2d0b0,0xf3e3c6],
        leaf: [0x25393a,0x304946,0x3b5952,0x507268,0x6d8b7d,0x9eb5a8],
        ribs: '1023121234023123',
        sway: [0,0,0,0,0,0,0,0],
        sprig: ['..4..','.352.','3.3.2','.322.','2.1.1'],
        sapling: [
            '.......f........',
            '.......e........',
            '......ded.......',
            '.....dbcbc......',
            '.......d........',
            '.....edcde......',
            '....dcbbccd.....',
            '...cb..3..bc....',
            '......ede.......',
            '....eecbbee.....',
            '...ddbbabccd....',
            '..dbb..23.bbc...',
            '.c..b..12...bc..',
            '.......13.......',
            '......213.......',
            '.....11.21......'
        ]
    },
    brinewood: {
        bark: [0x223a3a,0x354f4c,0x476359,0x627b69,0x91a58b],
        cut: [0x3b5654,0x4c6a67,0x61827a,0x76988b,0x8fab98,0xaac2ac],
        leaf: [0x173934,0x235346,0x317054,0x4a8a60,0x71a66c,0xadc67a],
        ribs: '0210231432023132',
        sway: [0,-1,-1,0,1,1,0,0],
        sprig: ['.454.','43232','32121','.211.','..1..'],
        sapling: [
            '................',
            '......fef.......',
            '....fedcdeee....',
            '..fedccbccefe...',
            '.eccba332bbccd..',
            '.db..1.23..2bbd.',
            '.b...2123.11..b.',
            '......1231......',
            '.......23.......',
            '......123.......',
            '.....12131......',
            '....12.12.31....',
            '...12..13..31...',
            '...1...13...2...',
            '..12..12....21..',
            '.11..11.21...11.'
        ]
    },
    emberthorn: {
        bark: [0x291d22,0x42282a,0x60332a,0x8c4831,0xc96c3b],
        cut: [0x572c27,0x743627,0x964428,0xaf592f,0xc76d37,0xe18a47],
        leaf: [0x512728,0x76302a,0x993e28,0xb8532b,0xd77537,0xec9e4e],
        ribs: '1022131023103212',
        sway: [0,0,-1,-1,0,0,1,1],
        sprig: ['.5..4','.42.3','..32.','2312.','..1..'],
        sapling: [
            '................',
            '................',
            '............f...',
            '..........e.d.e.',
            '...f...2..dcdeb.',
            '.e.dde.1...bc...',
            '..edcc..1.12....',
            '...bb...112..3..',
            '....21...12.1...',
            '...1.21..121....',
            '......2112......',
            '....3..12.......',
            '.....1113.......',
            '.......12.......',
            '......1231......',
            '.....11..21.....'
        ]
    }
};

function textures(id, tree, seed) {
    const {bark, cut, leaf, ribs, sway, sapling, sprig} = tree;
    function fleck(x, y) {
        const hash = Math.imul(37 * x + 137 * y + 997 * seed + 1, 0x45d9f3b);
        return (hash ^ (hash >>> 13)) >>> 0;
    }
    tile(id + '_log', bark, (x, y) => {
        const ridge = (x + sway[y >> 1]) & 15;
        const grain = +ribs[ridge];
        const mark = fleck(ridge, (y + ridge) >> 2);
        if (grain === 0) return mark % 4 === 0 ? 1 : 0;
        if (mark % 5 === 0) return grain - 1;
        if (fleck(x, y) % 9 === 0) return Math.min(4, grain + 1);
        return grain;
    });
    tile(id + '_log_top', bark.concat(cut), (x, y) => {
        const edge = Math.min(x, y, 15 - x, 15 - y);
        if (edge === 0 || (edge === 1 && fleck(x, y) % 4)) return 1 + fleck(x, y) % 2;
        const dx = Math.abs(x - 7 - (seed & 1));
        const dy = Math.abs(y - 7 - (seed >> 1));
        const radius = Math.max(dx, dy) + (Math.min(dx, dy) >= 4 ? 1 : 0);
        if (dx === 0 && y > 10 + seed) return 5;
        return 5 + [1,3,2,4,3,5,4,3,3,3][radius];
    });
    tile(id + '_planks', cut, (x, y) => {
        const row = y >> 2;
        const joint = (x + row * 7 + seed * 3) & 15;
        const wave = fleck(joint >> 2, y) % 4;
        if (y % 4 === 3) return wave === 0 ? 1 : 0;
        if (joint === 0) return 1;
        if (joint === 1 || y % 4 === 0) return wave === 0 ? 5 : 4;
        if (row === seed && joint >= 6 && joint <= 9) return y % 4 === 1 ? 1 : 4;
        return wave === 0 || (row + seed) % 3 === 1 ? 2 : 3;
    });
    // Overlapping sprays wrap around all four edges. The open veins expose the sky.
    const layer = new Int8Array(256).fill(-1);
    for (let row = 0; row < 4; row++) {
        for (let column = 0; column < 4; column++) {
            const hash = fleck(column, row);
            const left = column * 4 + row * 2 + hash % 2;
            const top = row * 4 + (hash >> 4 & 1);
            for (let y = 0; y < 5; y++) {
                for (let x = 0; x < 5; x++) {
                    const tone = sprig[y][hash % 3 === 0 ? 4 - x : x];
                    if (tone === '.') continue;
                    const pixel = ((top + y) & 15) * 16 + ((left + x) & 15);
                    layer[pixel] = Math.max(0, +tone - (hash % 4 === 1 ? 0 : 1));
                }
            }
        }
    }
    tile(id + '_leaves', leaf, (x, y) => {
        const tone = layer[y * 16 + x];
        if (tone >= 0) return tone;
        return fleck(x, y) % 2 ? -1 : 1;
    });
    tile(id + '_sapling', bark.concat(leaf), (x, y) => {
        const ink = sapling[y][x];
        if (ink === '.') return -1;
        return ink >= 'a' ? 5 + ink.charCodeAt(0) - 97 : +ink;
    });
}

function copyTemplate(path, species) {
    const template = fs.readFileSync(resources + path, 'utf8');
    fs.writeFileSync(resources + path.replaceAll('copperpine', species), template.replaceAll('copperpine', species));
}

function extendTag(tag, ...parts) {
    const path = resources + 'data/minecraft/tags/' + tag + '.json';
    const contents = JSON.parse(fs.readFileSync(path, 'utf8'));
    for (const species of Object.keys(trees)) {
        for (const part of parts) {
            const value = 'pyrion:' + species + '_' + part;
            if (!contents.values.includes(value)) contents.values.push(value);
        }
    }
    fs.writeFileSync(path, JSON.stringify(contents, null, 2) + '\n');
}

Object.keys(trees).forEach((id, index) => {
    textures(id, trees[id], index);
    for (const part of ['log', 'planks', 'leaves', 'sapling']) {
        for (const dir of [assets + 'blockstates', assets + 'models/block', assets + 'models/item', data + 'loot_table/blocks']) {
            copyTemplate(dir + '/copperpine_' + part + '.json', id);
        }
    }
    copyTemplate(data + 'recipe/copperpine_planks.json', id);
    copyTemplate(data + 'advancement/recipes/workshop/copperpine_planks.json', id);
    copyTemplate(data + 'worldgen/configured_feature/copperpine.json', id);
});
for (const kind of ['block/', 'item/']) {
    extendTag(kind + 'logs_that_burn', 'log');
    extendTag(kind + 'planks', 'planks');
    extendTag(kind + 'leaves', 'leaves');
    extendTag(kind + 'saplings', 'sapling');
}
extendTag('block/mineable/axe', 'log', 'planks');
extendTag('block/mineable/hoe', 'leaves');
