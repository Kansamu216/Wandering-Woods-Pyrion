// Original 16 px sprites. The silhouettes distinguish the two curled crests, gate pin and forked barb.
const fs = require('node:fs');
const {root,grid,stamp,edge,writeTile} = require('./field-pixels.cjs');
const palette = {
    k:0x152039, d:0x2b4265, s:0x697b96, m:0x699fae, t:0xa9d8cd,
    b:0x286291, i:0x38adc1, j:0x62e0d9, w:0xecfff2, c:0xf7edbb,
    o:0x8a503b, g:0xd88e46, y:0xffcd70, v:0x775eb8, l:0xbda4ff
};
function item(key, rows) {
    const tile=grid();
    stamp(tile,1,1,rows);
    writeTile('item/'+key,edge(tile),palette);
    fs.writeFileSync(root+'models/item/'+key+'.json',
        JSON.stringify({parent:'minecraft:item/generated',textures:{layer0:'pyrion:item/'+key}},null,2)+'\n');
}
item('twin_crest',[
'      cy','    wygggo','   wjj  ygo','  wji    yg','  ji  jw  o','  ib ijbg    w',
'  ib jwb   wyj',' ji  ib  wyji','wj  oy  jjiib','i   oy  iibb','    gyo  bd',
'     gyyy','      og','       o']);
item('sluice_pin',[
'         cyy','        cyygo','       cy sgo','      gyo sdg','     gjwjoog',
'     yiiiggo','      gbgg','     cttdo','    ctsd','   ctmd','  yymd',' cygo','  go','  o']);
item('storm_barb',[
'            w','           wj','          wji','    l    wji','    wl  wjib','     vlwjib',
'     wbjib','    wjib  lw','   wjibblvv','  wjivvv','  jibd',' jiv',' ib',' b']);
item('tide_conch',[
'         c   c','       cywccy','     cyygotcy','   cjwcggicyc','   wjiycwgjyo',' cywjygjiyig',
' cjwyyigyjig','  jjyoiijiig','  ibyggiiibgo',' wyciiggbyggo','wygjiibdgog','ygiibd   ygo',' ood      o']);
