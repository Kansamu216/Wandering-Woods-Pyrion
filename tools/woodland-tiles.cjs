// Pixel patterns for bark, foliage, strata and ore. Run after the original
// worldgen generators with node tools/woodland-tiles.cjs from the repo root.
const { tile } = require('./horizon-tile.cjs');
const ink = '0123456789abcdefghijkl';
const parse = colors => colors.split(' ').map(shade => parseInt(shade, 16));
const wrap = coordinate => coordinate & 15;
const names = new Set();

function paint(name, palette, base, marks = []) {
    if (names.has(name)) throw Error('Duplicate tile ' + name);
    names.add(name);
    const colors = parse(palette);
    const grid = Array.from({length: 16}, (_, y) =>
        Array.from({length: 16}, (_, x) => base(x, y)));
    for (const [x, y, shape] of marks) {
        shape.split('/').forEach((line, dy) => {
            [...line].forEach((symbol, dx) => {
                if (symbol === '.') return;
                if (!ink.includes(symbol) && symbol !== '-') throw Error('Unknown stroke ' + symbol);
                grid[wrap(y + dy)][wrap(x + dx)] = ink.indexOf(symbol);
            });
        });
    }
    tile(name, colors, (x, y) => {
        const shade = grid[y][x];
        if (!Number.isInteger(shade) || shade >= colors.length) throw Error(name + ' invalid shade ' + shade);
        return shade;
    });
}

// The two bands meet at the texture seam. Knot, scale and knot-hole stamps
// interrupt the long fibres at different depths on each species.
const knot = '.321./31021/30121/.201./..1';
const scar = '10./.10/.30/.31/..1';
const scale = '4321/3321/2210/110.';
const rind = '321./.31./.20./..1.';
const lichen = '.87.7/8767./.76../.6...';
const split = '.0/10/20/10/.0/.1';
const root = '.2143/..143/..132/.031./.02../.1...';
function bark(name, colors, ribs, sway, details) {
    paint(name, colors, (x, y) => {
        const offset = y < 8 ? sway[y] : sway[15-y];
        const fibre = wrap(x + offset);
        const row = wrap(y + fibre * 5);
        const tone = Number(ribs[fibre]);
        if (row < 4 && tone > 1) return tone - 1;
        if (row >= 13 && tone < 4) return tone + 1;
        return tone;
    }, details);
}

const cloudBark = '241b17 36251c 422e21 513926 664a32 886643 444422 606a29 8a9038';
bark('bannerfig_log','35222a 553039 704335 945539 b9784d','2133201324311321',
    [0,0,0,1,1,2,2,1], [[2,2,root],[9,9,scar],[12,1,'4/4/3/23']]);
bark('cloudcrown_log',cloudBark,'1233210233124321',[0,0,0,0,0,0,0,0],
    [[4,1,scar],[10,11,rind],[0,5,'32/42/41/31/.1']]);
bark('cloudcrown_log_furrow',cloudBark,'1233201433211321',[0,0,0,1,1,1,0,0],
    [[9,7,root],[3,12,split]]);
bark('cloudcrown_log_lichen',cloudBark,'1233210233124321',[0,0,0,0,0,0,0,0],
    [[8,3,lichen],[5,5,lichen],[1,9,'..7/876/67./6..'],[11,12,scar]]);
bark('cloudcrown_log_ridge',cloudBark,'1233210233124321',[0,0,0,0,1,1,1,1],
    [[7,5,knot],[3,8,rind],[13,1,'4/54/43/3']]);
bark('cloudcrown_log_split',cloudBark,'1233210233124321',[0,0,0,0,0,0,0,0],
    [[4,0,split],[3,5,'..0/..0/401/30/30/21'],[11,10,rind]]);
bark('brinewood_log','223a3a 354f4c 476359 627b69 91a58b 9cae86 64888a 92bba9 bde4c5',
    '1221032234121321',[0,0,1,1,1,0,0,0],[[3,8,knot],[10,0,root],[12,11,'87./76./.6']]);
bark('copperpine_log','381e23 582820 813924 a84b26 ca682e e79244',
    '1221033122133210',[0,0,0,0,0,0,0,0],
    [[1,1,scale],[6,15,scale],[11,2,scale],[4,5,scale],[9,6,scale],
     [14,7,scale],[1,10,scale],[6,10,scale],[11,12,scale],[7,3,'55/3.']]);
bark('emberthorn_log','291d22 42282a 60332a 8c4831 c96c3b e99542',
    '2101231223102231',[0,0,0,-1,-1,-1,-1,0],
    [[2,8,split],[10,1,'0.../14../.14./.05./.14./.0..'],[5,3,scar],[13,11,rind]]);
bark('honeyplum_log','512c34 805048 a56e58 c8956d e3b884 f6c998',
    '2132013213421123',[0,0,1,1,1,2,2,2],[[4,3,knot],[11,11,'421/.01/.11'],[0,10,scar]]);
bark('inkplume_log','221b2e 33253e 493448 644863 82627d aa8198',
    '0321221032123012',[0,0,0,0,0,0,0,0],[[4,1,root],[11,6,'04/14/13/12/22/31/21/11'],[8,9,scar]]);
bark('jadevein_log','211e29 362836 49333b 644448 87503d c77836 f2ae51',
    '3210232112342101',[0,0,0,0,0,-1,-1,-1],
    [[3,2,'04/15/.6/.5/.4/.1'],[10,8,'210./.15./..14/..05/..04/..1.'],[6,11,rind]]);
bark('redheart_log','674533 936544 b98c60 d7b98d f2dab3 f8e5c1',
    '2321432313432132',[0,0,1,1,2,2,2,2],[[3,10,'4312/.31./.21./..1.'],[8,3,knot],[12,9,'.4/43/43/32']]);
bark('silverwillow_log','40574f 637d6e 8ca28c b3c2a8 d2ddc2 e4ecd7',
    '1322341232234312',[0,0,0,0,0,0,0,0],
    [[10,3,'..3/232/10./2..'],[0,8,'321.1/10.2./234..'],[6,12,'121/44.'],[4,3,'1/1/2']]);
bark('snowcedar_log','453e3b 635448 806b56 9c856d b49d84 d1c4b5',
    '2103221341221323',[0,0,0,0,0,0,-1,-1],[[3,3,split],[9,9,knot],[12,0,rind],[1,10,'.4/43/31']]);
bark('windplum_log','432e3b 5b3c48 75505a 905f65 b9837b e39999',
    '3102313212321042',[0,0,1,1,2,2,2,1],[[11,4,scar],[5,9,root],[2,1,'3./42/31/.1']]);

// End-grain rings have a broad flat side and stepped corners. A ray
// points back toward the pith and dries out short of the opposite rind.
function heartwood(name, palette, xShift, zShift, marks) {
    paint(name + '_top', palette, (x, y) => {
        const edge = Math.min(x, y, 15-x, 15-y);
        if (!edge) return (x * 3 + y * 13) % 7 < 3 ? 0 : 1;
        if (edge === 1 && Math.max(x, y) - Math.min(x, y) > 10) return 1;
        const dx = Math.abs(x - 7.5 + xShift);
        const dy = Math.abs(y - 7.5 + zShift);
        const step = Math.min(dx, dy) > 3 ? 1 : 0;
        const radius = Math.floor(Math.max(dx, dy) + step);
        if (radius > 6) return 2;
        return [1,3,4,2,3,4,2][radius];
    }, marks);
}
heartwood('bannerfig_log','553039 704335 995439 bf774d d99e6c',0,.25,[[3,1,'1/11/.2'],[11,11,'1/21/.11']]);
heartwood('brinewood_log','354f4c 3b5654 55726d 76988b 9ebaa9',.6,0,[[10,1,'1/1/21'],[1,11,'2211']]);
heartwood('cloudcrown_log','36241c 59351f 875735 a97341 c1905c',-.65,0,[[1,4,'11./.12'],[10,11,'12./.1./.11']]);
heartwood('copperpine_log','542722 8c4025 b86532 dc9246 f3b964',0,-.6,[[1,10,'..11/11'],[12,2,'.1/1/2']]);
heartwood('emberthorn_log','42282a 6c3426 8c432a b95d2b e18a47',0,0,[[2,2,'11/.11/..2'],[11,10,'.2/..11/..1']]);
heartwood('honeyplum_log','784336 a46349 c1875f e0a970 f7d597',-.6,-.6,[[4,1,'1/1/.12'],[11,12,'12./.11']]);
heartwood('inkplume_log','221b2e 38263e 543d56 725273 986f92',.6,.25,[[2,11,'..21/.11/1'],[10,1,'.1/11/1']]);
heartwood('jadevein_log','362836 54353d 814e42 aa704e cd8e55',-.6,0,[[4,1,'1/1/21'],[12,9,'211']]);
heartwood('redheart_log','75523d 915837 b6723f d69559 f2c489',.25,.65,[[1,5,'11/.21'],[8,10,'2/1/11/.1/.1']]);
heartwood('silverwillow_log','52635b 718374 97ac97 b3c2a8 dce5ca',0,0,[[11,1,'1/1/1'],[1,11,'..12/11']]);
heartwood('snowcedar_log','635448 8c7357 b49872 d3bd9a f3e3c6',0,-.6,[[11,2,'.1/1/12'],[1,11,'..2/111']]);
heartwood('windplum_log','5b3c48 764a53 a66268 d18a81 edb699',-.65,.25,[[1,3,'11/.12'],[9,12,'1/11/.1']]);

// Tile the small leaf sprays across all four seams. Open spaces between
// the shadows let light through without punching a grid of single pinholes.
const broad = '..43./.5432/43221/3211./.1...';
const tufts = '.43.3/43232/3212./11...';
const feather = '....45/..4432/.4321./321.../1.....';
const needles = '..4../.432./23.32/2.2.1/.11..';
const drop = '.4./432/32./.3./.21/.1.';
const fans = '..54./.3432/43221/.221./..1..';
const thorns = '4...5/32.43/.343./.21../.1...';
const spray = '453.4/32332/1.21./..1..';
const patches = [
    [[0,0],[5,1],[11,15],[2,5],[8,5],[13,4],[0,10],[6,11],[12,10]],
    [[1,14],[4,1],[10,0],[14,4],[3,6],[8,4],[12,10],[7,9],[2,11],[7,13]],
    [[0,2],[6,15],[11,1],[4,5],[10,6],[15,7],[3,10],[9,11],[14,12]],
    [[1,15],[5,2],[10,1],[13,5],[7,6],[2,5],[0,10],[5,12],[10,11]]
];
const shade = [
    '21122011-11-1210','1--0121210-01221','0-0101-10110-011','112101-11221000-',
    '2111-11220111000','110--10110011011','-0112121-0122111','-10120110000111-',
    '001-1110111-0100','12100110121-0211','110--02110201121','1011-01201100121',
    '20111-012010--10','11-01001110-0121','2001121-02112110','2210110-001-0011'
];
function leaves(name, palette, pattern, main, small, marks = []) {
    const clusters = patches[pattern].map(([x, y], i) => [x, y, i % 3 === 1 ? small : main]);
    paint(name, palette, (x,y) => ink.indexOf(shade[wrap(y + 3 * pattern)][wrap(x + pattern)]), clusters.concat(marks));
}
const green = '143324 1e4626 2b5b28 3a7328 508a2b 78ae3b';
leaves('cloudcrown_leaves',green,0,tufts,broad);
leaves('cloudcrown_leaves_bud',green,1,broad,spray,[[3,9,'5./43'],[10,1,'54/32']]);
leaves('cloudcrown_leaves_shade',green,2,tufts,drop,[[4,1,'111/011/1-0'],[0,7,'-1/10']]);
leaves('cloudcrown_leaves_spray',green,3,spray,tufts);
leaves('bannerfig_leaves','173528 23462d 376239 507d3d 76a34c a4bb56',1,broad,drop);
leaves('brinewood_leaves','173934 235346 317054 4a8a60 71a66c adc67a',2,fans,tufts);
leaves('copperpine_leaves','21372f 2f483a 415945 617248 8d924f b1a960',3,needles,feather);
leaves('emberthorn_leaves','512728 76302a 993e28 b8532b d77537 ec9e4e',0,thorns,feather);
leaves('honeyplum_leaves','63313b 92363d b94b3e d96340 ea8643 f5ad58',3,fans,broad,
    [[11,8,'54/32'],[3,6,'.5/44/32']]);
leaves('honeyplum_leaves_flush','573f2f 864b33 b6613e d58c53 efa867 ffc577',2,fans,broad);
leaves('inkplume_leaves','1e2637 30354f 464764 5d5174 785f8a 96759a',1,feather,spray);
leaves('jadevein_leaves','212636 30394a 414e59 525f68 768359 abaa65',2,drop,feather);
leaves('redheart_leaves','4a4729 68612e 918136 b49a40 d5b454 edce72',0,feather,fans);
leaves('silverwillow_leaves','243d32 324b36 486441 68885a 94af78 bdd09b',3,drop,tufts);
leaves('silverwillow_leaves_flush','26382a 304633 526735 78933e aabd55 d6d67c',1,drop,broad);
leaves('snowcedar_leaves','25393a 304946 3b5952 507268 6d8b7d 9eb5a8',1,needles,spray,
    [[4,4,'54/43/2.'],[11,9,'554/432']]);
leaves('windplum_leaves','432e40 5c3d51 75495d 91596b ab6975 d88e87',2,feather,thorns);

// Rough block fractures, bedding planes and mineral veins share one
// coordinate system so adjoining host rock and deposits read as a seam.
const fractures = [
    '2332323443322332','2244433223212233','3333322112332334','3442213222233223',
    '3322133444333322','2212333343324433','3222333222223322','4433222112332223',
    '3322233444333322','2233443333223443','3323222221133333','2332211233222322',
    '2222333334433322','3444432323333443','3333222122333332','2222112223222212'
];
const strata = [
    '2221233232332332','3332333444443333','2221222333332222','1111112222111111',
    '2333222322322222','3333444333444433','4423333222233334','3223322221222233',
    '1222112222111121','2333443223332332','3333334434443443','3433223333333333',
    '2222222211222222','2112111112211112','3223233333332322','3334443332233333'
];
function rock(name, palette, pattern, offset, marks) {
    paint(name, palette, (x,y) => Number(pattern[wrap(y + 3 * offset)][wrap(x + 5 * offset)]), marks);
}
const creek = '344c4f 405e5e 4c6968 587875 658582 78948a 8ea599';
const slate = '373444 464155 534e63 605a6c 6c6778 7d7584 918690';
const calcite = 'ab8970 c3a78b d7bea4 e6d3b8 eee3ce ffefd9';
const ice = '5c8dbb 76aacc 87bed8 94d2e2 b6e2e8 d3f3f0 f3feee';
const sea = '1d5065 22667a 30798a 409397 61adab';
const ledge = '..4445/432211/2110..';
const lip = '.4554/3221./111..';
const line = '...121/111...';
const chip = '.44/211';
rock('creekstone',creek,fractures,0,[[8,1,lip],[0,7,ledge],[12,11,chip],[4,12,'443/32.']]);
rock('creekstone_1',creek,fractures,1,[[1,4,chip],[6,9,ledge],[12,2,'12./.12/..1']]);
rock('creekstone_2',creek,fractures,2,[[11,7,lip],[4,14,line],[4,5,chip]]);
rock('dusk_slate',slate,strata,0,[[1,8,line],[6,11,ledge],[11,3,line]]);
rock('dusk_slate_1',slate,strata,1,[[9,9,line],[12,13,chip],[2,4,'44..../22444./.12211']]);
rock('dusk_slate_2',slate,strata,2,[[12,4,chip],[1,13,lip],[4,8,line]]);
rock('tide_stone',sea,fractures,3,[[1,1,chip],[3,10,'...43./.43211/321...'],[12,4,'34./221/10.']]);
rock('sinter',calcite,fractures,2,[[1,3,'..4543/453.../3.....'],[9,13,'..54/44../2...'],[7,9,'444/322']]);
rock('wind_tuff','926c53 ab815e ba936a c6a575 dbbf8f e0ca9e',fractures,2,
    [[0,8,chip],[11,5,'211/12./.4.'],[5,11,'11./.44'],[4,2,'.12/21./.4.']]);
rock('frost_gneiss','405068 4c5c73 586c81 677b90 798ca1 8fa4b4 b8cad0',strata,1,
    [[4,0,'...5/..54/.44./43..'],[11,1,chip],[7,7,'...45../..453../34.....'],[11,11,ledge]]);
rock('red_shale','673328 7f3d2d 944938 a45439 b96543 d68454',strata,0,
    [[3,3,line],[9,12,'......23/45555433/32332222'],[2,8,chip],[11,4,lip]]);
rock('shellstone','bca689 cab493 d7c2a4 e2cdaf ebd8ba f7e7c6',fractures,0,
    [[2,3,'.555./52145/45314/.4431/..11.'],[11,10,'.54/543/12.'],[8,1,'44/1.']]);

const iceBand = '...4565544..../.445544345543./34343322233454';
rock('banded_ice',ice,strata,0,[[1,2,iceBand],[8,11,iceBand],[4,8,'..5/.4./4..']]);
rock('resin_ice',ice + ' 4c4558 80493a b65b2d e89231 ffca56 fff0b0',strata,0,
    [[1,2,iceBand],[8,11,iceBand],[5,3,'...9../..ba9./.cbba7/.cbaa8/baa998/ba9987/99887./8877../77....'],
     [10,1,'cb/a97/87'],[12,10,'..5/.b97/.a87/587.'],[1,11,'..4/.54/5..']]);
rock('sulfur_crust',calcite + ' 975524 c27521 e9a522 f8c33c ffe271 fff3a6',fractures,2,
    [[1,6,'..ba/.ba8/ba97/a876/76..'],[5,4,'..ab/.ab9/.b98/a987/8876/76..'],
     [8,7,'..ba./.ba97/aa876/987../67...'],[12,2,'ba/987/76'],[4,12,'ba9/876/6..']]);
rock('pearl_reef',sea + ' 1c354d 553e66 8d5c83 c7859b f6b49c 98caee ffe9c8 fffff6',fractures,3,
    [[2,2,'8...9...98../975.86..75.9/.85.75.86.87/.76.55.75.7./.897778..86./.77bccb877../86bcbbba67../.78bbaaa68../..77aaa5778./..8655576.../.98.776.79../....65...8..']]);

// High-contrast gold tips sit on warm red facets. Ordinary ore leaves
// stone between shards. Rich ore is a single branching crystal cluster.
const fiery = '36222f 602439 88243e b92d4e e84958 fc7867 ffa276 ffda98 fff4ce';
const shard = '..e7/.fd9/.dba/cba8/a987/87..';
const spark = '.e7/fb9/ca8/87.';
const flake = 'ec/b9/8.';
const gray = '545359 616165 6c6c70 797879 838284 97968e a8a698';
const dark = '21222c 2b2b37 373743 43414c 4b4b56 56545c 605d66';
rock('pyrion_ore',gray + ' ' + fiery,fractures,0,[[1,9,spark],[5,4,shard],[11,1,spark],[11,11,flake],[1,2,chip]]);
rock('pyrion_ore_1',gray + ' ' + fiery,fractures,1,[[2,2,spark],[1,11,flake],[6,8,spark],[9,2,shard],[13,12,chip]]);
rock('pyrion_ore_2',gray + ' ' + fiery,fractures,2,[[2,7,shard],[6,4,spark],[11,9,spark],[12,1,flake],[3,1,chip]]);
const lode = '..e7.....e7/.fd9....fd9/.cb9...dc98/.ba8..cb97./.ba..eb97../..b9dc97.../..ecb97..e7/.dca98..dc9/.ba99.cb98./.a88dba87../..9bba87.../.a99887..../.87........';
const cluster = '.f7...eb../.dc..fd9../.cb..ca8../..b9.ca..e/.eba9b..dc/..bac9.ec9/...baaac9./.ebdc9987./cbca98..../a9987.....';
rock('rich_pyrion_ore',dark + ' ' + fiery,strata,0,[[3,2,lode],[0,6,flake],[13,11,spark]]);
rock('rich_pyrion_ore_1',dark + ' ' + fiery,strata,1,[[1,1,cluster],[8,9,shard],[11,1,spark],[3,11,flake]]);
rock('rich_pyrion_ore_2',dark + ' ' + fiery,strata,2,[[5,5,cluster],[1,5,shard],[5,1,spark],[2,12,flake],[12,1,flake]]);

// Pale cross-fractures and a narrow band of brass identify ringing iron.
const iron = slate + ' 302937 53404c 8b5b47 c98147 ffb654 d2bfb0 f5e2be fffbe6';
const seam = '....de/..edc8/.edba7/dcba7./987...';
const rib = 'ed..../8dc.../.8db../..8bc9/....87';
const fleck = 'ed/c8';
const nodule = '.edc/edba/ca87/87..';
rock('ring_iron_ore',iron,strata,0,[[0,2,rib],[5,4,seam],[9,1,seam],[9,9,rib],[1,12,fleck],[5,6,nodule]]);
rock('ring_iron_ore_1',iron,strata,1,[[1,1,seam],[6,3,rib],[10,7,seam],[6,10,seam],[2,8,fleck],[8,4,nodule]]);
rock('ring_iron_ore_2',iron,strata,2,[[0,10,seam],[4,7,seam],[8,4,rib],[2,2,rib],[12,1,fleck],[5,8,nodule]]);
// Carry the pale seam through the tile boundary. Two pockets of calcite
// and a short, finer vein break up the repeated diagonal on a cliff face.
const resonance = [
    [0,6,'......78/897889ab/baaaab98/898998..'],
    [7,4,'...78..../.89aaa877/9abbba998/a99889aba/7....7898'],
    [6,8,'9a./89./.8./.78/..7'],
    [11,3,'7./87/.8'],
    [1,12,'6.../556./.444'], [3,2,'4455/3223'], [11,11,'34554/33222']
];
const ringingRock = '393847 464452 545260 61616e 706e78 7d7c83 979090';
rock('chime_stone',ringingRock + ' 776d72 968984 bcb1a4 e2dac1 fff5db',fractures,0,resonance);
rock('chime_stone_lit',ringingRock + ' 865046 bd6540 ea934c ffda7d fffad1',fractures,0,resonance);

// Glazed fossils, drowned wood, brine and mineral seams take the place of
// the sapwood band in these four regional landmarks.
const mineralBark = [
    ['sky_root','352727 51352f 664531 835536 9f7545 c9a261','0132123210132421',
        [0,0,1,1,1,2,2,2],[[3,2,root],[9,10,knot],[13,1,'5./44/32/.1']]],
    ['stonewood','4d2f32 69362b 88472d 9d5534 bb7747 e0a85e','1221432101232431',
        [0,0,0,0,-1,-1,-1,0],[[0,1,split],[7,8,'5./43/54/43/21'],[10,2,'0../10./.1./.01/..1']]],
    ['frozen_wood','283843 374555 495563 576573 73919e a4c7cd e0f3f4','1201322101321232',
        [0,0,0,0,1,1,1,1],[[4,0,'...56/..45./.44../.5.../6....'],[10,6,'...4./..54./.65../45.../4....'],[3,11,'...6/..54/..4./.54./4...']]],
    ['reef_wood','223738 324441 3e554b 536851 819270 bead83 f6d9b4','2301123213211232',
        [0,0,1,1,1,1,0,0],[[6,4,knot],[11,0,'.4./454/43./3..'],[2,10,'54./564/.3.']]]
];
for (const [name, colors, ribs, sway, marks] of mineralBark) bark(name, colors, ribs, sway, marks);

heartwood('sky_root','352727 684330 8a582f b17a3b d6a867',0,-.6,[[3,3,'1./.11/..1'],[11,11,'2./11/.1']]);
heartwood('stonewood','532c2b 7c3628 a74b2c d27836 ebac5f',-.6,.6,
    [[1,9,'..2111/11'],[9,2,'.1/.1/11/1'],[12,11,'1./11']]);
heartwood('frozen_wood','283843 374555 576573 73919e a4c7cd e0f3f4',.6,0,
    [[1,4,'...54/..54./.4.../5....'],[7,10,'...54/..5../.5.../5....']]);
heartwood('reef_wood','223738 324441 536851 92a07b c9ba98 f6d9b4',.6,.6,
    [[1,10,'..12/11'],[10,7,'45./354/34.'],[2,2,'54./45.']]);

// The opening has an irregular basalt lip. Keep the light sinter host
// visible on the rim so the vent meets the neighbouring spring terrace.
rock('steam_vent',calcite + ' 281d22 493133 825238 b9773a e8af55',fractures,2,
    [[1,2,'...555544..../..542199984../.54199877789./.419876666788/4198766666678/4198766666678/..28766666679/..2998766679a/...2a987779a./....3aa99a.../.....4433....']]);

const turf = '967035 ae863b bf973f d3ac49 e2c05a f3d378';
const tussocks = [[2,2,'4.5./3454/2321'],[8,5,'..54/4.43/3431/231.'],[12,1,'44/32/21'],
    [1,10,'5.4/443/231'],[8,13,'4.45/3453/1321'],[14,9,'4.5/343/211']];
rock('golden_sod',turf,fractures,0,tussocks);
const profile = [4,4,5,4,6,7,5,4,4,5,6,4,5,5,4,5];
paint('golden_sod_side',turf + ' 523b31 684737 85583e 976c49 a77956',
    (x,y) => {
        const margin = profile[x] - y;
        const grain = Number(fractures[y][x]);
        if (margin > 1) return grain;
        if (margin === 1) return 1;
        if (margin === 0) return 6;
        return grain + 6;
    }, [[3,0,'54/43/33/12'],[11,1,'45./343/22.'],[4,9,'a9/76'],[11,13,'76/9a']]);

// Four courses with staggered joints and long fibres. Each board wraps
// across the left edge so the block boundary stays inconspicuous in a wall.
function boards(species, palette, joints, grain) {
    paint(species + '_planks', palette, (x,y) => {
        const course = y >> 2;
        const fromJoint = wrap(x - joints[course]);
        if ((y & 3) === 3 || !fromJoint) return 0;
        if (fromJoint === 15) return 1;
        if ((y & 3) === 0) return fromJoint < 8 ? 4 : 3;
        return (course === 2 || (y & 3) === 2) ? 2 : 3;
    }, grain);
}

boards('bannerfig', '532c28 784037 994e36 ac603e c2774e db9658', [2,11,5,14], [
    [4,1,'2223344/33322'], [13,5,'433322'], [5,5,'22123/33222'],
    [10,9,'32113/23222'], [0,9,'44'], [1,13,'4433222/22233333']
]);
boards('cloudcrown', '3e281f 613b25 835431 936137 ad7745 c58d55', [10,3,13,6], [
    [0,1,'4322233/23333'], [5,5,'44333222/222233333'], [15,5,'223'],
    [4,9,'44321223/3322322'], [9,13,'443333222/222233332']
]);
boards('brinewood', '304347 415a58 597369 688477 7f9c87 96b49b', [1,9,13,6], [
    [4,1,'333443222/2223234'], [13,5,'4322233344/2233322'],
    [3,9,'22334433/33222233'], [10,13,'4332212333/222332222']
]);
