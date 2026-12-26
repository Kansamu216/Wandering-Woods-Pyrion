// Standalone offline index for A/B review. One audio element prevents overlapping clicks.
const fs = require('node:fs');
const root='build/review/audio/', assets='src/main/resources/assets/pyrion/';
const names={}, groups={}, ids={};
for(const [csv,col] of [['daily/音效索引.csv',6],['field/声音索引.csv',2]]) {
    for(const line of fs.readFileSync(root+csv,'utf8').trim().split(/\r?\n/).slice(1)) {
        const row=line.split(','), file=row[col].replace(/\.ogg$/,'');
        names[file]=row[1]; groups[file]=row[0];
    }
}
for(const [id,value] of Object.entries(JSON.parse(fs.readFileSync(assets+'sounds.json','utf8'))))
    for(const sample of value.sounds)
        (ids[(sample.name||sample).slice('pyrion:album/'.length)]??=[]).push(id);
const rows=[];
for(const [file,source] of JSON.parse(fs.readFileSync(root+'installed.json','utf8')).files) {
    const [type,sub]=file.split('/');
    if(!fs.existsSync(assets+'sounds/album/'+file+'.ogg')) throw Error(file);
    const kind={music:'配乐',phrase:'短乐句',beds:'环境',loops:'机械循环'}[type]
        || (type==='fx' && +sub>=11 ? '首领' : '日常');
    const custom={ 'music/ember_oath':'燃素锻造傀儡 · 最后的炉心','music/moon':'月落幡榕' };
    let name=custom[file]||names[file]||source.split('/').pop().replace(/\.[^.]+$/,'').replace(/^\d+_/,'').replace(/_\d+$/,'').replaceAll('_',' · ');
    if (source.startsWith('water.cjs')) name={'aim':'水刃对准','surge':'惊澜水刃','depth':'沉渊水刃'}[ids[file][0].split('.').pop()];
    const tag=(groups[file]||'') || (type==='fx'? (sub==='13'?'潮生双锋':source.split('/')[1].replace(/^\d+_/,'')) : '');
    const part=rows.find(r=>r.key===ids[file][0]);
    if (part) part.files.push(file);
    else rows.push({name,tag,kind,key:ids[file][0],events:ids[file].join(' · '),files:[file]});
}
const page=`<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>漂泊之森 · 燃素声音手记</title><style>
*{box-sizing:border-box}body{max-width:1040px;margin:auto;padding:0 5% 64px;background:#0c1f20;color:#faf4db;font:16px/1.6 system-ui,"Microsoft YaHei",sans-serif}header{position:sticky;top:0;background:#0c1f20;z-index:1;padding:18px 0 14px;border-bottom:1px solid #47605b}h1{font:600 27px serif;margin:0 0 12px}small{color:#a5c4b6;display:block;font-size:12px;overflow-wrap:anywhere}section,article,nav{display:flex;align-items:center;gap:8px;flex-wrap:wrap}section{justify-content:space-between;margin:12px 0}article{padding:13px 0;border-bottom:1px solid #263e3c}article div{flex:1;min-width:160px}button,input{font:inherit;font-size:14px;padding:6px 11px;background:#173734;color:#c1d9cb;border:1px solid #375653;border-radius:6px}button{cursor:pointer}button:hover,button.sel{background:#e8bd77;color:#172520}input{max-width:100%;flex:1;min-width:140px}audio{height:38px;max-width:100%}b{color:#f1c87f;font-weight:500}#now{overflow-wrap:anywhere}#total{margin-top:10px}</style>
<header><h1>漂泊之森　<span style="color:#e8bd77">燃素声音手记</span></h1>
<section><b id="now">选择一段声音试听</b><audio id="player" controls preload="none"></audio></section>
<nav id="nav"><input id="filter" placeholder="查名称或事件，如 水刃" aria-label="查名称或事件"></nav>
<small id="total"></small></header><main></main>
<script>
const rows=${JSON.stringify(rows).replaceAll('<','\\u003c')};
const el=id=>document.getElementById(id), nav=el('nav'), list=document.querySelector('main'), audio=el('player');
audio.volume=.42;
let cat='配乐', selected=null;
function button(label,handler){const b=document.createElement('button');b.textContent=label;b.onclick=handler;return b}
for(const label of ['全部','配乐','短乐句','环境','机械循环','首领','日常']) {
 const b=button(label,()=>{cat=label;el('filter').value='';draw()});nav.insertBefore(b,el('filter'));
}
el('filter').oninput=()=>{cat='全部';draw()};
function draw(){
 list.replaceChildren();
 nav.querySelectorAll('button').forEach(b=>b.classList.toggle('sel',cat===b.textContent));
 const term=el('filter').value.toLowerCase().trim();
 let n=0;
 for(const row of rows){
  if(cat!=='全部'&&cat!==row.kind||!(row.tag+row.name+row.events).toLowerCase().includes(term))continue;
  const a=document.createElement('article'), d=document.createElement('div'), info=document.createElement('small');
  d.textContent=row.name;info.textContent=[row.tag,row.events].filter(Boolean).join('  /  ');d.append(info);a.append(d);
  row.files.forEach((file,i)=>{
   const b=button('▶ '+(row.files.length===1?'试听':i+1),()=>{
    selected=file;audio.src='../../../src/main/resources/assets/pyrion/sounds/album/'+file+'.ogg';
    el('now').textContent=row.name+'  '+(row.files.length>1?i+1:'');
    list.querySelectorAll('.sel').forEach(x=>x.classList.remove('sel'));b.classList.add('sel');audio.play().catch(()=>el('now').textContent='请在本地工程内打开此页');
   });if(file===selected)b.classList.add('sel');a.append(b);n++;
  });
  list.append(a);
 }
 el('total').textContent=list.children.length+' 组 · '+n+' 个文件　数字为同一事件的不同变体，游戏内音量随距离和分类设置变化。';
}
draw();</script></html>`;
fs.writeFileSync(root+'listen.html',page);
console.log(rows.length+' groups, '+rows.reduce((sum,row)=>sum+row.files.length,0)+' files');
