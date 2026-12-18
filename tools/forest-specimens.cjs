// Run from the project root with node tools/forest-specimens.cjs.
// One cell per texel. The digits shade foliage, a–f shade petals or bark,
// and g–k carry small accents such as pollen, ripe fruit and dew.
const fs = require('node:fs');
const { tile } = require('./horizon-tile.cjs');
const root = 'src/main/resources/assets/pyrion/';
const shades = '012345abcdefghijkl';
const grass = '172f26 24492f 417239 71a346 a2c94f daeb82';
const sage = '172f31 214d42 32705a 569774 88bf8a c5dfa1';
const moss = '293627 404f27 607535 86a142 b2c761 e0e99c';
const gold = '632f2a a54c25 e8822d ffb844 ffe477 fff8bc';
const rose = '672b43 a43a56 db5670 ff8690 ffb7ac ffe4ca';
const frost = '24325a 41588d 5e90b6 80cada b3edf0 f1ffff';
const cream = '653d37 986747 c08e5b e7b879 ffdf9c fff6da';
const violet = '352347 583267 88498a be6bab e99bc7 ffd6e1';
const pollen = '983727 ea6323 ffa733 ffdf56 fff7bb dbfffb';
const icons = new Set();

function json(path, value) {
    const dest = root + path + '.json';
    const source = JSON.stringify(value, null, 2) + '\n';
    if (!fs.existsSync(dest) || fs.readFileSync(dest, 'utf8').replaceAll('\r\n', '\n') !== source) {
        fs.writeFileSync(dest, source);
    }
}

function draw(name, greens, petals, rows, accent = pollen, placement = '') {
    const colors = [greens, petals, accent].join(' ').split(' ').map(c => parseInt(c, 16));
    const lines = rows.trim().split(/\s+/);
    const width = Math.max(...lines.map(row => row.length));
    if (width > 16 || lines.length > 16 || lines.some(line => /[^.0-5a-l]/.test(line))) {
        throw Error('Invalid sprite bounds or ink in ' + name);
    }
    // Plant stems end at the ground in the world. In a slot every specimen
    // gets a breathing space below its roots, including the hanging species.
    const left = Math.min(...lines.map(row => row.search(/[^.]/)));
    const right = Math.max(...lines.map(row => row.replace(/\.+$/, '').length));
    const x0 = Math.floor((16 - right - left) / 2);
    function render(folder, xOffset, yOffset) {
        tile(name, colors, (x, y) => shades.indexOf(lines[y - yOffset]?.[x - xOffset] ?? '.'), folder);
    }
    if (placement !== 'world' && placement !== 'hanging') {
        if (icons.has(name)) throw Error('Duplicate sprite ' + name);
        icons.add(name);
        const occupied = lines.flatMap(row => [...row.matchAll(/[^.]/g)].map(dot => dot.index));
        const centre = occupied.reduce((sum, x) => sum + x, 0) / occupied.length;
        const offset = Math.min(15 - right, Math.max(1 - left, Math.round(7.5 - centre)));
        render('item', offset, Math.floor((16 - lines.length) / 2));
        json('models/item/' + name, {parent: 'minecraft:item/generated', textures: {layer0: 'pyrion:item/' + name}});
    }
    if (placement === 'hanging') render('block', 1, 0);
    else if (placement) render('block', x0, 16 - lines.length);
}

function sapling(name, foliage, wood, rows) {
    draw(name + '_sapling', foliage, wood, rows, pollen, 'plant');
}

sapling('bannerfig', '153429 275333 437c3c 6f9c3a 9fc849 d4e86b', '351f25 552931 82432c b36840 dd9553 f9bd6a', `
......4433
...45332211
..432213b.343
.3211..cb..21
.1..1.dc...1
....1.dc...443
..4431cb.4321
.43221dbbc21
.21..bdbba
....bdda.1
....cdb..1
...bcdc..b
..bc.bbca
.ab..a.bbba`);
sapling('cloudcrown', '112d24 234926 35732a 5b9a30 91bf38 c0df57', '281e1d 472c1c 73482b 9b6938 c9914e f7be72', `
.....45434
...45332d1543
..43211cdba32
.321..bdcb.11
.1.4541dcb
..4332cdcb.54
.3121.bdcb432
.21...bdcca21
......bdcb..1
.....bcdcb
....bdbdcb
....c.bdccb
...bb.cd.bb
..ba.bbba.bb`);
sapling('copperpine', '182f2a 2d4a3a 496741 778840 a5b54f d9d663', '391f21 632926 98422b cf652f f09a42 fcc76f', `
......4
.....432
....43211
......d
...454db34
..4312dc121
..21..cb..1
....43dc33
..5432cb2234
.43211dc.121
.21...cb...11
......db
.....cddb
....bb..ba`);
sapling('honeyplum', '562334 8d3342 c04438 ea653b ff9845 ffd473', '3f2831 60323c 89504a b97856 d99964 f3bb7d', `
...54.....45
..4323..54321
.32121..32211
.11.bcb.cb..1
..ij..dcb..43
..h...dc.5432
...543dcbb21
..4321db..ij
..21.bdb..h
.....cda
....bdc
....cdc
...bcccb
..ab..bba`);
sapling('redheart', '534228 756023 9b822a c6a134 edc64c ffec8a', '49302a 77513a a4734a d7a86b f4d198 fff1ba', `
..........454
......5454321
....5433211
...3211d..54
......ed43211
.....edb11
..543dc...43
.4321dc.4321
.21..cdbb21
.....cdb
.....bdb
......db
.....cdc
....bb.bcba`);
sapling('jadevein', '192532 30434b 49615a 738343 a2a756 d9d572', '201d29 352633 58363a 825041 ad6b3c e4a346', `
.....43
....43c2
..5432dc34
.431bcdc2234
.21..cdbba11
..c..bd..c
..i..bd..ij
.jki.cd..kh
.ih..cd..h
.....cd
....bdcb
....bcab
...bc..db
..bb...aba`);
sapling('inkplume', '1c2237 303757 494971 735d91 a073b5 dcaace', '211727 37223e 523456 735171 98688a ca98b1', `
......54
.....432
...543211
...32dc..54
.5432dc4321
.321bdcb21
.11..dc...43
...54dc.4321
..432cdb321
.321.cdb.1
.1...bdb
.....bda
....bdcb
...bbb.bba`);
sapling('silverwillow', '203f34 396145 55885c 80af74 b2d493 e3ebaf', '293d3e 425f55 678571 90ac91 c0d4ae e4ecd1', `
.....4543
...45332343
..4321dd11243
.321.2dc.1.21
.2.3.1dc.3.12
.3.2..ed.2..3
.2.3..dc.1..2
.1.2..dc.2..1
...1..ed.1
.....cdc
.....cdb
.....edb
....cdcc
...bb..bca`);
sapling('windplum', '362537 56314c 82485f a85c73 d78587 ffac93', '362130 52313e 7f4959 a76770 d88b81 f5ab86', `
..........5443
.......554321
.....443211
....3211dc.54
......bdc4321
.....bdc.11
...543dc
..4321cb..543
.321.bdb4321
....bdbba
....cd
....cd
...bcdc
..bb..bb`);
sapling('snowcedar', '193236 244943 3e695c 69977e 9bc7b7 e4f4ea', '342c2c 524339 7c6149 a78862 cdb087 f7e1b3', `
......5
.....543
....43221
.....2c1
....54334
...4321123
..221.d.112
.....4cb
...543cb34
..5432db2354
.43211cb11231
.11..bdc...11
.....cdc
....bbaba`);
sapling('brinewood', '112d33 195049 257359 409b70 77c77f cde688', '182f37 244749 416e65 668c73 94b68d cde9ac', `
.....454
...54322343
..43211313243
.321.bddb.121
.21.cb.dcba.1
.1..a..db.a
.....bcdc
....bdbdc
...bdb.dcba
...dc..db.db
..bd..cd..bc
..db..db...db
.cb..cd....ca
.bb..bb...bb`);
sapling('emberthorn', '431f29 79302b ac4228 d36028 f59134 ffca58', '251a22 442128 702f28 99472d cb6531 e59c54', `
.........4
...4....543.5
..543...32143
..321.3.cb21
...ba.2bdba.54
.43.db.dbb4321
.321bdcd..11
...a.bdc
...4..cbb
..321.dcbb
....bbcba
.....cdb
....bcdcb
...bb.a.bb`);

// Bank grasses, flowers and the underground fungi. Each paired stem and
// inflorescence is drawn as one silhouette so it reads in a 16-pixel slot.
draw('sun_fan', grass, gold, `
.....54..4
..54.43.53.45
..43.d3.42.42
4.32.ed.31.324
43.3.fd.3.3243
32.21ec.2.2131
.32.2dc1211.31
.1311cb11.1321
..13233111221
...11242111
.....231.43
....412132
...132211
....121`);
draw('blue_quill', sage, frost, `
.......f
......fed
.....efe
...f.ded
..fe.cdc..e
..ed.bc..fe
.cdc.2c.ded
.bc..31.cd
..21.31.b1.44
42.2.21.2.43
.432.21.2321
..12122111
...122211
.....11`);
draw('rain_cup', '243323 475328 66822f 9eb143 c7d754 f5f78f', cream, `
..f......f
.fef....fee
.fed.ll.ddf
..fecdcdfe
..efefeee
...dddee
....cdc
.43..21...4
.432.31.432
..32131432
...112211.43
.4321211321
..11223111
....1101`,pollen);
draw('fig_orchid', grass, rose, `
.....fe
....fedc
.fee.edb..ee
fefecdbcdfee
.eddfjjfedb
..cbekieda
...fehgdcb
..edbcc.de
..b..31..a
.43..21..54
.432.21.432
..32122121
...122111
....110`);
draw('rust_frond', '39252c 62332a 8e4628 b9622b e78636 fbbc5b', cream, `
..........54
........5432
......4.4321
.....4313..43
.....3231432
....4.43.11
...43334443
...1233221
..5.33.1
.43223343
..122221
..43c1
...db
..ba`);
draw('woven_palm', grass, cream, `
.....54.4
..45.42.43..4
..43.32.32.43
4..32.2.21.32
43.2313131321
.33132322121
.123131211.43
..1122111321
..43221111
.321.31.32
.1...32..1
.....21
....131
...11111`);
draw('peach_bell', '26362a 3d5a32 668538 8ba84a b8cb62 e5ed98', rose, `
....4321
...32..31
..32...321.42
..31..edd.32
..21.fedc.21
..21.edcc.ed
..31.b.b.fedc
.421..j..edcc
.431..4..b.b
..32.43...i
...2132..43
...2321432
....22211
....111`);
draw('gold_poppy', grass, gold, `
....ff..ee
..feeededee
.fefedcdeddc
.eedbjkjbccc
..dedjigdcc
...dddeccb
....bccba
......21..43
...4..31.321
..432.21.21
..121.2121
....12311
....121
....11`);
draw('cream_star', moss, cream, `
......f
.....ffe
...e.fec..e
..ffedddffe
...dejigdc
....ediddc
...eddceddf
..fdc.2..db
...1..31
.43...21.432
..432.21321
...121211
....12211
.....11`);
draw('honey_cap', grass, gold, `
......eee
....efedddc
...efeddcddc
...eccdcbdcb
...bfeeeedba
.....efc
..edd.ed..ed
.feddbdc.fedc
.decbbdc.ecbb
..ee..ec..ec
..ed..ec.3ec
.3213edc2211
..11122111`);
draw('moth_lily', sage, cream, `
..fe......ef
.fefc..e.efe
.feed.ie.dee
..edckjicde
...dejjied
..eefdhhdd
.ffedcecdef
.eecc.bdcd
.b....31..b
...43.21..44
...32121.432
....1221321
...1322111
....111`);
draw('ember_tip', '28202a 462831 69362e 915029 b57134 d59b48', gold, `
.......e
......fed
..e...edc
.fed..dcb...e
.edc...b...ed
.db...32..edc
..2...21..dc
..31..31..31
..21.432.32
.4321.3132.43
..132.321132
...13232111
....12211
.....11`);
draw('pond_star', sage, gold, `
......fe
..f..fed..e
..feddccded
...edjjidc
..dedkigcce
.feeddjdcedd
..bcfed.cbb
....edc
..5432d.443
.43213232231
431122322111
.1211121111
...11111`);
draw('river_rush', grass, cream, `
.....fe
.....ed
..fe.ed...f
..ed.dc..fe
..ed.31..ed
..dc.21..dc
...2.21..3..4
.4.3132.31.32
.32.221.2131
.132.31.221
..23232131
...122221
....1221
.....11`);
draw('shell_cup', sage, frost, `
..f...e...f
..efeefeefe
..fedcdedef
..edbjijbde
...edcdced
...cdeedcb
....cddba
..4...21..4
..43..31.432
...32121321
.431121211.4
..3212221321
...1121111
.....11`);
draw('violet_shelf', sage, violet, `
......fedde
....fefedccb
...feeddccba
...ceefedba
....dcca
..feddc...ed
.fedccba.fedc
.ceefdc.cedcb
..bd.dc..dda
..dc.ec..dc
..dc.ed.3dc
.3212dc2311
..1112111`);
draw('moon_coral', '232b4e 344571 4668a1 618acd 90bce3 ceeaf2', frost, `
.......fe
..e....fd
.fed...dc..fe
.ed....43..ed
.43..fe31..32
.32..ed31.431
..31..321.32
..321.31.32.fe
...1213142..dd
.43.13231..32
..3213211332
...12322211
....122211
.....110`);
draw('coal_blossom', '171823 292435 403347 644046 885343 ab7150', gold, `
....ee
..e.fdc...e
.fedecb..ed
.dc.32...dc
..3132.e.32
..223.ed.21
e..13132.31
ec..211132..e
32..32132..ed
.321.321..32
..122211321
...1322211
....12211
.....110`);

// These plants use a crossed billboard in the world. Keep the taller rooted
// variant independent of the item atlas, including during a resource reload.
function meadow(name, greens, petals, rows) {
    draw(name, greens, petals, rows, pollen, 'plant');
    json('models/block/' + name, {
        parent: 'minecraft:block/cross', render_type: 'minecraft:cutout',
        textures: {cross: 'pyrion:block/' + name}
    });
}
meadow('dune_reed', '42372e 6e592f 95783a b5974a ddb359 ebd882', cream, `
....f
...fed...e
...edb..fd
...cc..edc
..e.3..dc..e
.fd.32.3..ed
.dc.22.3..dc
..3132.21.3
..321313.32
.4.31321.31
.321232132
..1222211
...1221
....11`);
meadow('rime_bell', sage, frost, `
....5432
...43..32
..43...21
..31..fed.32
.fed.fedc..21
fefd.eedc.ede
eedc.c.cb.fedc
c.cb..l..eedc
..21.31..c.c
..32.31...4
...2131..43
...1231432
....12111
.....11`);
meadow('cloud_bloom','3e2c36 704433 96643d c18c54 e3ad6a f9d996',cream,`
........fe
.......fef
...ff.feed
..fefedcb
..feed.3..fe
...cb.31.fef
.....43.eedb
.fe..32.3b
feec.3.32
.eeb1321..fe
...3131..fd
....232132
....12211
.....11`);
meadow('sun_spike',moss,gold,`
.....ee
....fedc
....eddc
...eddccb
...edcdbb
....dcb
.....21
..4..31...4
.432.31.432
..32121321
43.122211
.321231.43
..11221321
....1111`);
meadow('wind_flax','47352c 7b5429 a6742e cb9636 e7bd51 f8df7d',cream,`
......f
.....fef
..fe.feed
.fef.eed...fe
.fed..3...fef
..c31.31.feed
...32131.3cb
.fe.123132
.eed.1321..ed
..cc3131.433
....1321321
....12311
.....321
.....11`);

draw('bent_reed', moss, '664331 9f683a ca9043 e0b651 f3db75 fff09a', `
......5432
.....421.23
..4.431..ed
..3232..edc
..2121..cba
4..232.....4
32..31...432
132.32..432
.132321321..4
..122221..432
...123214321
....122221
....1211
....111`, pollen, 'plant');
draw('cupleaf', grass, frost, `
..4......54
.432....432
.321.ef.32
.131fee321
..132d321
...12221
.4..321..43
.43..21.432
..43221321
...122121
.43112211.43
..3212211321
....121211
.....111`, pollen, 'plant');
draw('fan_fern', grass, cream, `
........45
.......432
....4..31..54
...432.314321
.43.3213311
.432.131..443
..121.314321
..43.23111..4
.432212143321
...1132111
...43214332
..32132111
....1221
....11`, pollen, 'plant');
draw('leafdrop_vine', grass, gold, `
.......321
.....432.1
...5431
..43232443
.321.213321
.11..21..11
.....314
..443321
.432.231
.21..2.ed
....43.ed
...432.dc
...21..b
...1`);
draw('apricot_bracket', '3f2021 6c3424 984532 c76837 e18c4e f8bb67', cream, `
.....54332
...54332221
..543321121
.fee55433321
feefffeedddc
.bccccbbbaa
..11122332
...54322221
..543322121
.fee55443321
feeeffeedddc
.bcccccbbba
...11111`);

// Separate ripeness, hanging fruit, drift and the recovered shell.
const husk = '803b2a b55a31 e49648 f6bc62 ffe68c fffad0';
const fruit = '6b2530 a52d38 da3e37 fa6441 ff9b50 ffc75d';
draw('driftfruit',grass,husk,`
.....4321
....321.23
....21...31
....1.21..1
......31
.f....32....f
.fe..4234..ef
.fef.3212.efe
.dfeefhheefed
..ddcjjkicdd
...bbijhhba
.....hihg
......gg`,fruit);
draw('fruit_husk',grass,husk,`
f............f
fe..........ef
fef........fef
efde......edfe
.defe....efed
.ddeecbbceedc
..cddeeeeddc
...bcefefcb
....bcddcb
......bb
......a`);
draw('stranded_fruit',grass,husk,`
..........43
.......54321
.......3121
.......31
......ijh
f....ikkjh...f
fe...ijjih..ef
fef..hihhg.fef
efdefghggfedfe
.dddeeeeeddde
..bcdeffedcb
....bcdccb
......bb`,fruit);
draw('husk_lamp','32232c 573129 814229 9f6836 bf954c f8bd5c',husk,`
.....211
......2
.....321
....21211
...eecbcee
..eefdcdfee
..efkjijkfe
.fefkjijkfef
fedfkjijfdef
eb.efjdee.be
...cdeddb
....bcca
.....21
.....e`);
draw('amber_tassel',moss,gold,`
......1
.....21
...432113
..32112221
.211cddc112
.1.dfeeed.1
..bffefedc
..befefedc
..bdededdc
...cddedb
....bccb
.....ed
.....db
.....a`);
draw('lantern_bed', '2a2320 453329 68412b 965b33 bf884a edc37b',gold,`
......effe
....eeddddc
...eddcccbcb
...feeeeeedc
.....54d3
..eed.54c..ee
.edcdcc53.edcc
.feecb53d.efdb
..43.5432..53
..34335432532
.5454323233211
.332211221211
..111111111`);
draw('hanging_shoot',grass,'35261f 4c3023 764c2c 95663c c58b49 ffc878',`
....edddcb
....cbccba
..5432db
.4321.cd443
.21...dc1321
....43db..11
..5431dc
.432..cd.54
.21...db4321
....43cb.121
...32121
.....ijh
.....ikh
......g`);
draw('ring_bloom', '342636 593848 945149 c7724b c99064 efb682', cream, `
......fe
.....fed
..fe.edc...e
..efede..fed
...eddb.edc
....cb.edb
..fe.23cb..e
..edc32..edc
...cdb..edb
...3cb.cdb
..231bcbb
...32111
....111`,pollen,'plant');
draw('root_bloom', sage, gold, `
......fe
....efeed
..e.fefcdc.e
.eddeejddced
..cddjjiedc
...bcddccb
.....131
.43...31..43
.432.321.432
..132321321
.43.12121.43
..3212211321
....122111
.....011`,pollen,'plant');


// Hang all vine segments from column seven. End pieces stop short of the
// next block and driftfruit keeps the same attachment through all stages.
const vine = '182f21 2d5426 407331 669932 88b93f b6d95c';
const branchA = `
......31
......31443
.....2313221
...54321..11
..432.21
..21..31
......321
......21443
......2.3321
.....321..11
...44321
..432.31
..21..31`;
draw('leafdrop_vine', vine, gold, branchA + `
......31.4
......2132
......31`, pollen, 'hanging');
draw('leafdrop_vine_b', vine, gold, `
......31
....4321
..543.21
.432..31
.21...31443
......321321
.....21...11
...4431
..432.31
..21..31
......2143
......31.32
....4321..1
...32131
...1..31
......31`, pollen, 'hanging');
draw('leafdrop_vine_tip', vine, gold, branchA + `
.....431
.....21`, pollen, 'hanging');
draw('leafdrop_vine_bloom', vine, gold, `
......31
......31443
.....2313221
...54321..11
..432.21
..21..31
......321
....432143
...321dd.31
...1.deec.1
....efeec
....efedc
....dedcb
.....cdb
......b`, pollen, 'hanging');
const fruitStem = `
......31
......31
....43214
...4322134
...31.21.32
...1..31..1
......31`;
draw('driftfruit', vine, husk, fruitStem + `
......21
f....4234....f
fe...3212...ef
fef..hijh..fef
deefehjkiifeed
.ddcchijhgccd
...bbghhhgb
......gg`,fruit,'hanging');
draw('driftfruit_folded', vine, husk, fruitStem + `
......21
.....4234
....fe212d
....efdedc
....efdedc
....ddcedb
.....chhb
......gg`,fruit,'hanging');
draw('driftfruit_spent', vine, husk, `
......31
......31
....43214
...4322134
...31.21.32
...1..31..1
......21`,fruit,'hanging');
draw('root_bud', sage, gold, `
....f
...fed
...dcb
....2
4...31..4
432.21.32
.1322131
..12111
....11`,pollen,'world');
draw('root_bloom_low', sage, gold, `
.....ee
...efedc
.eedjkjide
..cddjjdc
...bcddc
.43..31..4
..32121321
43211222143
.1322211321
...11111`,pollen,'world');
draw('root_bloom_pair', sage, gold, `
.........ed
........fefc
.......dejjdc
...fe...cddb
..efd....21
.cdiecb..31.43
..cddb.432132
...21.321211
.431213221.4
..1212211321
....111111`,pollen,'world');
draw('fan_fern_low', grass, cream, `
......4
..43.43..54
..43212332
...112311
.433.3214332
..112231221
.4321231..43
...122213321
....12111
.....11`,pollen,'world');

const orchidTones = {
    crystal_orchid: '28315c 4b6092 769acf aec6ec dfeefe fff9f2',
    jade: '0b493e 126451 239167 48c68c 8ceba9 e3ffcd',
    aquamarine: '143966 25599a 248bc4 49c4db 92edf2 e3ffff',
    wind_eye: '463569 675399 896ed0 b09ded d6c5ff f5efff',
    ice_gem: '222c59 43548d 6685c4 97bbdb c9e7ff f4ffff',
    garnet: '571936 912339 c63039 f75b48 ff9662 ffd5a1'
};
const fans = `
.43..231..54
.432..31.432
..132.21321
...1223211
..432131143
...1222211
.....111`;
for (const [gem, tone] of Object.entries(orchidTones)) {
    const plain = gem === 'crystal_orchid';
    const id = plain ? gem : 'crystal_orchid_' + gem;
    const open = plain ? `
......fe
..ed.ffe..ee
..fededc.fed
..efefedfedc
...cdejjeda
....bdkicb
.....bcba` : `
......fe
..ed.fedc.ee
..fedafebfed
..efbefedbdc
...cdedcdda
....becdbb
.....bca`;
    draw(id, sage, tone, open + fans, pollen, plain ? 'plant' : 'world');
    if (!plain) draw(id + '_bud', sage, tone, `
......e
.....fed
....feddc
....dedcb
....bcdbb
.....321
......21` + fans, pollen, 'world');
}

const vein = [
    '2323432132323421', '2234422124334312', '1233422233334212', '2233421323243122',
    '2232431223423132', '2321431323432232', '1322422233421232', '1332431232432131',
    '2333421323232122', '2334422233431212', '2433422232432112', '2323432133432123',
    '2322432132432122', '2323432132334222', '2233432213234321', '2233432122334321'
];
const petal = [
    '4544434543344434', '4434333443344344', '3434333442343343', '3433232432343343',
    '3433232432333243', '3423233422432243', '3423233423432233', '3323233323332233',
    '3322332323332232', '3223322323322232', '3223322323322222', '2233223223322122',
    '2232223223321122', '2232223223321122', '2322223222321122', '2322123222221122'
];
const spotted = [
    '2333432323343333','3343433223334453','3444333222334533','3333322232233332',
    '3233233332223322','2322334333222233','3333344532333333','3432334332234333',
    '3353223332233334','3333222333332334','3222332323342333','2223343333333232',
    '3233544333223332','3323443332234433','3332333232233333','2233332233333223'
];
function surface(name, palette, motif) {
    tile(name, palette.split(' ').map(s => parseInt(s, 16)), (x, y) => Number(motif[y][x]));
}
const colors = {grass, moss, sage, gold, rose, frost, violet, cream,
    chalk: '76523e a58161 c5ab84 e4d0ae fbecce fff9f2',
    rust: '481e24 6a3028 944429 c06932 df8b43 f5be67',
    coal: '1a1824 282331 362e3d 4a3744 6a4c50 956158'
};
for (const tone of ['grass','moss','sage','rust','coal','frost']) surface('blade_' + tone, colors[tone], vein);
for (const tone of ['gold','rose','frost','chalk','rust','moss']) surface('petal_' + tone, colors[tone], petal);
for (const tone of ['gold','violet']) surface('cap_' + tone, colors[tone], spotted);
surface('fungus_stem', cream, vein);
surface('fungus_gills', colors.chalk, petal);

// Reuse the seven original sculpted growth habits. Material names follow
// the parent model, where "leaf" on a mushroom is its cap's lower lip.
function clump(name, habit, leaf, bloom) {
    const cap = habit === 'cap';
    const textures = {
        leaf: 'pyrion:block/' + (cap ? 'cap_' : 'blade_') + leaf,
        petal: 'pyrion:block/' + (cap ? 'cap_' : 'petal_') + bloom
    };
    if (cap) textures.stem = 'pyrion:block/fungus_stem';
    else if (habit !== 'coral') textures.stem = 'pyrion:block/blade_' + leaf;
    if (habit !== 'fan' && habit !== 'cup') textures.gill = 'pyrion:block/fungus_gills';
    json('models/block/' + name, { parent: 'pyrion:block/forest_' + habit, textures });
}
clump('sun_fan', 'fan', 'moss', 'gold');
clump('blue_quill', 'spike', 'sage', 'frost');
clump('rain_cup', 'cup', 'moss', 'chalk');
clump('fig_orchid', 'orchid', 'grass', 'rose');
clump('rust_frond', 'fan', 'rust', 'rust');
clump('woven_palm', 'fan', 'grass', 'moss');
clump('peach_bell', 'spike', 'moss', 'rose');
clump('gold_poppy', 'orchid', 'grass', 'gold');
clump('cream_star', 'star', 'moss', 'chalk');
clump('honey_cap', 'cap', 'gold', 'gold');
clump('moth_lily', 'cup', 'sage', 'gold');
clump('ember_tip', 'spike', 'rust', 'gold');
clump('pond_star', 'star', 'sage', 'gold');
clump('river_rush', 'spike', 'grass', 'chalk');
clump('shell_cup', 'cup', 'sage', 'frost');
clump('violet_shelf', 'cap', 'violet', 'violet');
clump('moon_coral', 'coral', 'frost', 'chalk');
clump('coal_blossom', 'coral', 'coal', 'gold');

const faces = ['north','south','east','west','up','down'];
function box(from, to, surface, except = []) {
    const visible = faces.filter(name => !except.includes(name));
    return {from, to, faces: Object.fromEntries(visible.map(name => [name, {texture: '#' + surface}]))};
}

function growth(name, textures, elements) {
    const model = {render_type: 'minecraft:cutout', textures: {particle: '#bark', ...textures}, elements};
    for (const [index, part] of elements.entries()) {
        const intersects = other => part.from.every((start, axis) =>
            Math.max(start, other.from[axis]) < Math.min(part.to[axis], other.to[axis]));
        if (elements.slice(0, index).some(intersects)) throw Error(name + ' overlapping piece ' + index);
    }
    json('models/block/' + name, model);
}

const bark = 'pyrion:block/cloudcrown_log_lichen';
const amber = 'pyrion:block/cap_gold';
surface('lamp_crown', 'aa421d db6c21 fa9827 ffbf39 ffdf60 fff4a3', spotted);
for (let age = 0; age <= 2; age++) {
    const bed = [
        box([2,0,3], [14,2,13], 'bark'),
        box([3,2,4], [13,3,12], 'moss', ['down']),
        box([3,1,2.5], [5,1.5,3], 'bark', ['south']),
        box([10,1.25,2.5], [12,1.75,3], 'bark', ['south'])
    ];
    function mushroom(x, z, top, radius) {
        const foot = top - 2;
        bed.push(box([x-1,3,z-1],[x+1,foot,z+1],'stalk',['up','down']));
        bed.push(box([x-radius,foot,z-radius],[x+radius,top-1,z+radius],'amber'));
        const cap = radius - 0.5;
        bed.push(box([x-cap,top-1,z-cap],[x+cap,top,z+cap],'glow',['down']));
    }
    mushroom(10, 9, 6 + 2 * age, 2 + age);
    mushroom(5, 5, 6 + age, 2);
    if (age > 0) mushroom(5, 11, 6, 1 + age);
    growth('lantern_bed_' + age, {bark, amber, moss: 'minecraft:block/moss_block',
        stalk: 'pyrion:block/fungus_stem', glow: 'pyrion:block/lamp_crown'}, bed);

    const bottom = 11 - 4 * age;
    const shoot = [
        box([5,14,5], [11,16,11], 'bark'),
        box([7,bottom,7], [9,14,9], 'bark', ['up','down'])
    ];
    for (let tier = 0; tier <= age; tier++) {
        const y = 12 - tier * 4;
        if (tier === 1) {
            shoot.push(box([4,y-1,3], [10,y+1,7], 'leaves'));
            shoot.push(box([6,y-1,9], [12,y+0.5,13], 'leaves'));
        } else {
            shoot.push(box([3,y-1,4], [7,y+1,10], 'leaves'));
            shoot.push(box([9,y-1,6], [13,y+0.5,12], 'leaves'));
        }
    }
    shoot.push(box([3.5,10.5,5], [5.5,11,7], 'leaves',['up']));
    shoot.push(box([10.5,10.5,9], [12.5,11,11], 'leaves',['up']));
    shoot.push(box([6.5,bottom-1,6.5],[9.5,bottom,9.5],'amber'));
    shoot.push(box([7,bottom-2,7],[9,bottom-1,9],'glow',['up']));
    growth('hanging_shoot_' + age, {bark, amber, leaves: 'pyrion:block/cloudcrown_leaves_spray',
        glow: 'pyrion:block/lamp_crown'}, shoot);
}
