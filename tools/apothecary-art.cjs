// The labels are five-pixel seals. Preserve readable silhouettes even with all colour removed.
const fs = require('node:fs');
const {ink, grid, edge, stamp, writeTile} = require('./field-pixels.cjs');
const art = (id,strokes,x,y,colors=ink) => {
    const cloth = grid();
    stamp(cloth,x,y,strokes);
    writeTile('item/'+id,edge(cloth),colors);
};
const labels = {
    light:'00100/10101/01110/00100/10001', growth:'00011/00111/10100/11100/00100',
    crystal:'00100/01110/10101/01110/00100', bond:'00011/01001/00100/10010/11000',
    kindle:'00010/00110/10101/11011/01110', conduct:'00110/01100/11111/00110/01100',
    echo:'10000/01010/10101/01010/10000', imprint:'01110/11011/10001/10101/01110',
    float:'00100/01010/10001/00100/01110', night:'01000/11001/11000/11101/01110',
    lure:'00001/01010/11100/01000/10000', dew:'00100/00100/01010/11001/01110',
    tide:'00011/00110/01101/11000/01111',filter:'11111/01010/00100/00000/00100',
    wind:'00010/00001/11110/00100/11000',feather:'00011/01111/01101/01010/10000',
    warmth:'00000/11011/11111/01110/00100',preserve:'00100/10101/01110/10101/00100',
    ward:'01110/10001/10101/10001/01010',heat:'01001/10010/01001/10010/11111',
    guide:'00011/01110/01010/01100/10000',dream:'10101/01110/10001/01010/00100',
    bubble:'00110/01001/00110/10000/00010',ember:'01000/00100/01110/01110/10101'
};
function mix(rgb,other,t) {
    let result=0;
    for (const shift of [0,8,16]) {
        const start=(rgb>>shift)&255, end=(other>>shift)&255;
        result |= Math.round(start+(end-start)*t)<<shift;
    }
    return result;
}
function glass(tint) {
    return {...ink,X:mix(tint,0x322033,.58),Y:mix(tint,0x6b2744,.23),Z:tint,
        W:mix(tint,0xfff9dc,.48),T:mix(tint,0xfff9dc,.77)};
}
const java='src/main/java/dev/kansamu/pyrion/';
const essence = fs.readFileSync(java+'Alchemy.java','utf8');
for (const [name,sign] of Object.entries(labels)) {
    const rgb = Number(essence.match(new RegExp(name.toUpperCase()+'[(](0x[0-9a-f]+)'))[1]);
    const bottle=grid();
    stamp(bottle,3,1,[
        '   gom','   bmm','  whggd','   vtu','  wWTTts',
        ' wTZZZZYs',' vwZZZZYYs',' tWZZZZYYd',' tZZZZYYYd',
        ' uZYYYYXXd',' dYYYXXXds','  dssuvvd','   dddds'
    ]);
    stamp(bottle,6,7,sign.split('/').map(s=>s.replaceAll('0','T').replaceAll('1','k')));
    writeTile('item/essence_'+name,edge(bottle),glass(rgb));
}

const infusions=fs.readFileSync(java+'Infusion.java','utf8');
for (const name of ['echo','tide','drift','rime','cinder']) {
    const rgb = Number(infusions.match(new RegExp(name.toUpperCase()+'[(].+?(0x[0-9a-f]+)'))[1]);
    const colors=glass(rgb);
    art(name+'_vial',[
        '   gom','   omm','  wvvtv','   uvs','   wvs','  wTTvt',
        ' wWZZZYd',' vZWWZYY',' tWZZZYX',' uZZZYXX',' dXYYXXs','  dsvvs'
    ],3,2,colors);
    art(name+'_plate',[
        '       vww','     wvnnhg','   wvnnovmhg',' wvnnowZZgho',
        'vnnogWWYXgbs','tvgWXZYmmtss',' svmYXobvss',
        '  svvmvss','   svss','    d'
    ],2,3,colors);
}
const sockets = {
    amplify:[0xff843d,'  w  ',' wZw ','wZTZw',' wZw ','  w  '],
    spread:[0xe9519c,'  w  ','w w w',' wTw ','  w  ','w   w'],
    chain:[0x65dc9a,'  www','  w w','wwTww','w w  ','www  '],
    tide:[0x39afef,'  w  ','  w  ',' wZw ','wZWZw',' www '],
    flight:[0xb091ff,'w   w','ww ww',' wTw ','  w  ','  w  '],
    warmth:[0xf2b83a,'  w  ','w w w','wwTww','w w w','  w  '],
    fire:[0xea4730,'  w  ','  ww ','w w w','wWZww',' www ']
};
for (const [name,[rgb,...seal]] of Object.entries(sockets)) {
    const pixels = grid();
    stamp(pixels,2,2,[
        '    hggg','   goXXog','  hgWZZZmo',' goWZZZZYmo',
        'hgWZZZZZZYog','gmZZZZZZZYmo','omYZZZZZYYmo',' moYYYYYYXg',
        '  bmXXXXXo','   ogmmgo','    bmob'
    ]);
    stamp(pixels,5,5,seal);
    writeTile('item/'+name+'_core',edge(pixels),glass(rgb));
}
art('wind_leather',[
    'ooh      go','hggooogggom',' mwgaoogoog',' mgwggooogm','  oawoooom',
    '  goowmoom',' ogoooaommb',' goommmwbmb','hogmbbmmahg','mo      bmo'
],2,3);
art('tough_thread',[
    '      hmm','    vwwmh','  vwnaago',' vwnaaavgo',' wnvwaanno','vnaawvnao',
    ' wnvawvno','  vnammo','  oom   a','     aaa'
],3,3);
art('pyrion_steel_ingot',[
    '       svvv','     vwwwwvt','   vwwvvvvtvd',' vwwvvvsdddst','wvvvsdrffpsss',
    'tssdprlpsssd','dsddppdssd',' sssddsd','   ddd'
],1,4);
art('streak_steel_ingot',[
    '       gwwg','     hlfgghl','   glrrfllrlp',' glrpplpqqplr','lrfplfhggrrpp',
    'rplhppprrppq','plpqqplppq',' qpplppq','   ppq'
],1,4);
art('research_note',[
    '      vnvvd','  vnnnwwnnt','vnwwnmmnnnt','vnmmoannnna','vwnnnnmmmna',
    'vnnmmmnnnna','vwnnnngrrga','vnnmnohfprm','vnnnnmrpgpb','nwvaaarbpr','vvtmm r  p'
],2,2);
