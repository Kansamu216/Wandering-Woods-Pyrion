// Run from the project root. Each grid describes the visible face and the bevel of one implement.
const fs = require('node:fs');
const {geometry} = require('./held-weapons.cjs');
const {root, ink, grid, stamp, edge, writeTile} = require('./field-pixels.cjs');
const cold = {...ink, A:0x736881, B:0x41314d, C:0xfcecd7, V:0xdacdbd,
    i:0x20243c, j:0x344070, u:0x6974a0};
const lit = {...cold, A:0xff7347, B:0xc82950};
// Red lines sit inside pale, honed steel. Wood, metal and the live channel
// keep separate values even when the socket is empty.
const forge = {...cold, i:0x432632, j:0x893645, u:0xc94e46, V:0xffdfad,
    A:0x95414a, B:0x542532, C:0xffefc2};
const blades = {
    sword: {
        joint:5, origin:[2,0],
        steel:[
            '            wv','           wvt','          wvs','         wvs',
            '        wvs','       wvs','      wvs','s    wvs',
            'vg  wvs',' otwvs','  ghg','   omv','    ms','     t'
        ],
        drive:[
            '               w',
            '              wu',
            '             wvu',
            '           wwvj',
            '          wvuj',
            '         wvuij',
            '   h   wwvAij',
            '   hg wvABi',
            '    hjgBi',
            '    ogCgh',
            '    uj  hg',
            '   vj    h',
            '  uj    g',
            ' hg    g',
            '  ggggo'
        ],
        forge:[
            '               w',
            '            wwwv',
            '           whujv',
            '          whujv',
            '          huuv',
            '  w      hAuj',
            '  hv    gABj',
            '   guv hgBj',
            '    gjwBuj v',
            '     gCghgv',
            '    ujogug',
            '   mo  hg',
            '  gm    h',
            ' fo',
            ' h'
        ]
    },
    pickaxe: {
        joint:10, origin:[3,1],
        steel:[
            '  wvvt','vs  dsv  g','      tom','      mogv','        stv',
            '          s','          v','          s','         s'
        ],
        drive:[
            '',
            '      wvv',
            '   wvvtsju  g',
            '  vs    uAgv',
            ' t       gCojs',
            '         oo  uv',
            '              v',
            '              t',
            '              s',
            '             s'
        ],
        forge:[
            '',
            '   vwwwvv   g',
            '  wtsssuuj ho',
            ' ts    juAggj',
            ' s      ghCujv',
            '         o jsuv',
            '            stv',
            '             sv',
            '             st',
            '             v',
            '             v',
            '            t'
        ]
    },
    axe: {
        joint:10, origin:[4,1],
        steel:['   wv   m','  wvto og',' wvttogv',' wvsdgms','vstsd vv','vssd','ts','v'],
        drive:[
            '      w',
            '    wwv     h',
            '   wvuj    go',
            '  wvujjg  gjv',
            '  wuj iuAgCh',
            '  vujjhgoji',
            '  vuj    go',
            '  vju',
            '   vt',
            '    v'
        ],
        forge:[
            '        w',
            '     wwhu    h',
            '    whvuj   go',
            '   whuujug gh',
            '  wvujjghACo',
            '  vujggojuvho',
            '  vtugu    vug',
            '   tju      g',
            '   vj',
            '    v'
        ]
    },
    shovel: {
        joint:9,origin:[7,1],
        steel:['    wvv','   wvvt','  wvttt',' wvtts',' vsts','  go',' o'],
        drive:[
            '',
            '           wv',
            '          wvvt',
            '         wvvjut',
            '        wvvjut',
            '        svjAs',
            '        oCgv',
            '        o'
        ],
        forge:[
            '',
            '          wvvt',
            '         wvvvt',
            '        wvtjut',
            '       wvtjuvt',
            '        vjAvt',
            '         Cgv',
            '        o'
        ]
    },
    hoe: {
        joint:10,origin:[4,1],
        steel:[' wv','  wv    m','   vt  o','     so','      m'],
        drive:[
            '',
            '     w',
            '    wvv     h',
            '      vt   go',
            '       juAgv',
            '         gC',
            '         o'
        ],
        forge:[
            '',
            '    vw      v',
            '    wvt    ho',
            '     vuj  gh',
            '       juAg',
            '        vgCo',
            '         o'
        ]
    }
};


// A forked antler on a thin leather thong, with light catching one tine.
const pendant = grid();
stamp(pendant, 1, 0, [
    '     ommm',
    '    g    m',
    '    o    b',
    '    m    b',
    '     o  m',
    ' w   ggg',
    ' v  w gh   v',
    ' wv v  g  tv',
    '  vww    vv',
    '   tvvghvt',
    '     hflg',
    '     glro',
    '      fp',
    '      o'
]);
writeTile('item/antler_pendant', edge(pendant), ink);
const bench = {
    smithing_hammer: {origin:[4,1], joint:9, steel:[
        '   wt','  wvsd',' vtsdmo','  sdohmt','   mogvvs','    mtssdv','     dsdsw','      dsv','       t']},
    wrench: {origin:[7,1], joint:9, steel:[
        '  tw',' vt   w',' vs  vt','  vdsts','   ogd','  mo']},
    redheart_grip: {origin:[8,4], joint:10, steel:['   g','  om','  m',' o']}
};

function steelTool(pattern, short = false) {
    const pixels = grid();
    const start = short ? 3 : 1;
    for (let x = start; x <= pattern.joint; x++) {
        const y = 15-x;
        pixels[y][x] = 'gomoomamoo'[x-start];
        if (x === start || x === pattern.joint-1) pixels[y][x+1] = 'b';
    }
    stamp(pixels, ...pattern.origin, pattern.steel);
    return edge(pixels);
}

function fittedTool(pattern, tier) {
    const pixels = grid();
    if (pattern !== blades.sword) {
        const grip = tier === 'drive' ? 'vgmjujuguo' : 'hgmomjugog';
        for (let x = 1; x <= pattern.joint; x++) pixels[15-x][x] = grip[x-1];
        pixels[14][2] = tier === 'drive' ? 'j' : 'b';
        if (tier === 'forge') {
            pixels[13][3] = 'b';
            pixels[12][4] = 'm';
        }
    }
    stamp(pixels, 0, 0, pattern[tier]);
    return edge(pixels);
}

const models = root+'models/item/';
const read = id => JSON.parse(fs.readFileSync(models+id+'.json','utf8'));
function save(id, fields, parts) {
    let text = JSON.stringify(fields,null,2);
    if (parts) text = text.slice(0,-2)+',\n  "elements": [\n    '+parts.map(p=>JSON.stringify(p)).join(',\n    ')+'\n  ]\n}';
    fs.writeFileSync(models+id+'.json',text+'\n');
}

function writeHeld(id, rows, display, driven) {
    const textures = {layer0:'pyrion:item/'+id,particle:'#layer0'};
    // The renderer flips yaw, roll and X for the left hand. Keep the blade upright
    // and the same distance from the camera on both sides.
    for (const view of ['firstperson', 'thirdperson']) {
        const right = display[view+'_righthand'];
        const [pitch,yaw,roll] = right.rotation;
        display[view+'_lefthand'] = {...right, rotation:[pitch, -yaw, -roll]};
    }
    save(id+'_held',{textures,display},geometry(rows,driven));
    if (driven) {
        const empty = read(id+'_cold');
        for (const hand of Object.values(empty.perspectives)) hand.parent = 'pyrion:item/'+id+'_held';
        save(id+'_cold',empty);
    }
}
for (const [name,pattern] of Object.entries(blades)) {
    const steel = 'pyrion_steel_'+name;
    const driven = 'driven_'+name;
    const display = read(steel+'_held').display;
    const plain = steelTool(pattern);
    const inlaid = fittedTool(pattern,'drive');
    writeTile('item/'+steel,plain,cold);
    writeTile('item/'+driven,inlaid,lit);
    writeTile('item/'+driven+'_cold',inlaid,cold);
    writeHeld(steel,plain,display,false);
    writeHeld(driven,inlaid,display,true);
    const red = 'reinforced_'+name;
    const plated = fittedTool(pattern,'forge');
    writeTile('item/'+red,plated,{...forge,A:0xffdc75,B:0xff5733});
    writeTile('item/'+red+'_cold',plated,forge);
    const base = read(driven);
    const variants = [false,true].map(empty => {
        const suffix = empty ? '_cold' : '';
        const variant = read(driven+suffix);
        delete variant.overrides;
        variant.base.textures.layer0 = variant.textures.particle = 'pyrion:item/'+red+suffix;
        for (const hand of Object.values(variant.perspectives)) {
            hand.parent = 'pyrion:item/'+red+'_held';
            if (empty) hand.textures.layer0 = hand.textures.particle = variant.textures.particle;
        }
        save(red+suffix,variant);
        const predicate = {'pyrion:reinforced':1};
        if (empty) predicate['pyrion:depleted'] = 1;
        return {predicate,model:'pyrion:item/'+red+suffix};
    });
    base.overrides = [base.overrides[0],...variants];
    save(driven,base);
    writeHeld(red,plated,display,true);
}

for (const [id,pattern] of Object.entries(bench)) {
    const pixels = steelTool(pattern,id === 'redheart_grip');
    writeTile('item/'+id,pixels,cold);
    const base = read('pyrion_steel_axe');
    base.base.textures.layer0 = base.textures.particle = 'pyrion:item/'+id;
    for (const hand of Object.values(base.perspectives)) hand.parent = 'pyrion:item/'+id+'_held';
    save(id,base);
    const display = read('pyrion_steel_axe_held').display;
    writeHeld(id,pixels,display,false);
}
