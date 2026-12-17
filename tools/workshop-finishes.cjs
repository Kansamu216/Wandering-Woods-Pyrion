// Native 16 px tiles shared by item models, static shells and moving parts.
module.exports = function workshopFinishes(draw, grain) {
    function tile(name, colors, sample) {
        draw('forge/' + name, colors, sample);
    }

    // Long fibers sweep around the grain. Keep the ends level at tile joins.
    function timber(name, colors, vertical = false) {
        tile(name, colors, (x, y) => {
            const u = vertical ? y : x;
            const v = vertical ? x : y;
            const bend = u >= 5 && u <= 11 && v >= 4 && v <= 9 ? 1 : 0;
            const row = (v + bend) % 16;
            if (row === 5 && u > 6 && u < 10) return 0;
            if (row === 6 && u > 5 && u < 11) return 4;
            const fiber = [2, 3, 1, 2, 2, 1, 3, 2, 3, 2, 1, 2, 3, 3, 2, 1][row];
            return grain(u >> 2, row + 9) % 5 === 1 ? fiber - 1 : fiber;
        });
    }
    timber('wood', [0x4a3028,0x613c2b,0x704931,0x805637,0x946642]);
    timber('bark', [0x281f22,0x33282a,0x3c2e2a,0x49362c,0x5c4532], true);
    timber('mill_oak', [0x50382d,0x694936,0x79573e,0x886547,0xa98359]);
    timber('ironwood', [0x272229,0x342b2d,0x433535,0x4e413d,0x614e47]);
    timber('willow_beam', [0x685944,0x8b7556,0x9c8966,0xad9975,0xbeac86]);

    // Stagger the small planes of the hammer marks so they read as metal in shadow.
    function hammered(name, colors) {
        tile(name, colors, (x,y) => {
            const row = y >> 1;
            const column = ((x + (row % 2) * 2) % 16) >> 2;
            const face = grain(column + 7, row + 13) % 9;
            if (face === 0 && (y & 1)) return 0;
            if (face === 5 && !(y & 1)) return 4;
            return face < 3 ? 1 : face < 7 ? 2 : 3;
        });
    }
    hammered('indigo', [0x20222e,0x292c39,0x303340,0x393c48,0x454653]);
    hammered('steel_edge', [0x424550,0x565b65,0x646a74,0x737984,0x898b90]);
    hammered('pewter', [0x55534e,0x706d65,0x838078,0x959184,0xb0a897]);
    hammered('copper', [0x68432e,0x875738,0x9f6c44,0xb07f50,0xc39661]);
    hammered('still_grain', [0xd5d2cc,0xe2ded8,0xeeeae2,0xf8f6f1,0xfffefb]);

    // Kiln slip pools along the rim, with a few longer brush strokes in the body.
    tile('ivory_slip', [0xbb9062,0xd2ae79,0xe0c18e,0xe9ce9f,0xf0d8ad], (x,y) => {
        if (y === 0) return x % 9 < 3 ? 2 : 1;
        if (y === 1 && (x === 3 || x === 12)) return 1;
        if (y === 6) return x % 11 < 4 ? 1 : 2;
        if (y === 15) return 0;
        return [2,3,3,3,4][grain(x >> 2, y + 2) % 5];
    });
    tile('porcelain', [0xc2ad8a,0xe0ceb0,0xf0e0bf], (x,y) => {
        if (y % 8 === 0) return 2;
        return grain(x >> 2, y) % 7 === 1 ? 0 : 1;
    });
    tile('clay', [0x512f29,0x754034,0x8b4e39,0x995b40,0xae714c], (x,y) => {
        const u = (x + (y & 4 ? 4 : 0)) % 8;
        if (y % 4 === 3 || u === 0) return 0;
        if (y % 4 === 0) return u < 5 ? 4 : 3;
        return 1 + grain(u >> 1, y >> 1) % 3;
    });
    tile('fired', [0x723c2b,0x945139,0xaa6443,0xbd7952,0xd09466], (x,y) => {
        const streak = grain((x + 2) >> 2, y + 5) % 11;
        if (y === 0 || y === 8) return streak < 4 ? 4 : 3;
        if (y === 7 || y === 15) return 0;
        return streak < 3 ? 1 : streak < 9 ? 2 : 3;
    });

    // Broken twill without a dark line through the middle of each joined sail.
    function twill(name, colors) {
        tile(name, colors, (x,y) => {
            const warp = grain(x + 3, (y >> 2) + 7) % 13;
            if (warp === 0) return 0;
            if (warp === 1) return 3;
            return (x + y + (y >> 2)) % 4 < 2 ? 1 : 2;
        });
    }
    twill('mill_linen', [0xc9b792,0xdbc9a6,0xe2d1b1,0xefdfc1]);
    twill('mill_sage', [0x3b4f40,0x54694f,0x607657,0x768963]);
    twill('mill_wine', [0x5b3233,0x793f39,0x894b40,0xa05c46]);
    twill('mill_hemp', [0x977044,0xb78a51,0xc3985b,0xd8b075]);
    tile('lashing', [0x59402f,0x815b3a,0x9d754d,0xc09a6c], (x,y) => {
        const turn = (x + y * 2) % 8;
        return [0,1,2,3,2,2,1,1][turn];
    });

    // Glazed staves on the vessel, including the one-block item. No horizontal seams.
    tile('vessel_glaze', [0x4a5d55,0x5a7064,0x677e70,0x728b78,0x829781], (x,y) => {
        const pool = grain((x + (y >> 3)) >> 1, (y >> 2) + 4) % 11;
        if (x === 0) return pool < 3 ? 0 : 1;
        if (x === 1) return pool < 5 ? 4 : 3;
        if (x === 7 && y > 4 && y < 10) return 3;
        return pool < 2 ? 1 : pool < 9 ? 2 : 3;
    });
};
