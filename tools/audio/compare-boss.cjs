// Offline A/B review. Arguments are ffmpeg, the previous album root and a local output directory.
const fs=require('node:fs'),path=require('node:path'),{execFileSync}=require('node:child_process');
const [, ,ff,old,out]=process.argv;
const assets='src/main/resources/assets/pyrion/';
const manifest=JSON.parse(fs.readFileSync(assets+'sounds.json','utf8'));
const map={...require('./forest.json'),...require('./lossa.json')};
const groups={11:'冠角鹿王',12:'燃素锻造傀儡',14:'洛萨禁卫',15:'深沟雷鳗',13:'潮生双锋'};
const highlights=['stag.sap','boss.forge.backbreak','boss.guard.open','boss.eel.light','boss.duet.open'];
const samples=[], rate=32000;
const bytes=file=>'data:audio/ogg;base64,'+fs.readFileSync(file).toString('base64');
const raw=['-ar',String(rate),'-ac','1','-f','f32le'];
const run=(args,input)=>execFileSync(ff,['-nostdin','-v','error','-y',...args],{input,windowsHide:true,maxBuffer:16<<20});
const track=new Float32Array(rate*20);
for(const [id,name] of Object.entries(map)){
    const files=manifest[id].sounds.map((sound,n)=>{
        const file=(sound.name||sound).slice('pyrion:album/'.length)+'.ogg';
        const clips=[path.join(old,file),assets+'sounds/album/'+file];
        const order=highlights.indexOf(id);
        if(order>=0 && !n)for(const [i,clip] of clips.entries()){
            const data=run(['-i',clip,...raw,'-']);
            const a=new Float32Array(data.buffer,data.byteOffset,data.length/4);
            const start=Math.round((order*4+2*i+.08)*rate);
            let high=0,sum=0;
            for(let j=0;j<a.length;j++){
                sum+=a[j]**2-(j>=3200?a[j-3200]**2:0);
                high=Math.max(high,sum);
            }
            const gain=Math.min(.095/Math.sqrt(high/3200),.82/a.reduce((p,v)=>Math.max(p,Math.abs(v)),0));
            const len=Math.min(a.length,Math.round(1.88*rate));
            for(let j=0;j<len;j++)track[start+j]=a[j]*gain*Math.min(1,(len-j)/960);
        }
        return clips.map(bytes);
    });
    samples.push({id,boss:groups[name.slice(0,2)],name:name.slice(3).replaceAll('_',' · '),files});
}
fs.mkdirSync(out,{recursive:true});
run([...raw,'-i','-','-c:a','libmp3lame','-b:a','160k',out+'/five-boss-ab.mp3'],Buffer.from(track.buffer));
const page=`<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>燃素 · 五战拟音对照</title>
<style>
*{box-sizing:border-box}body{margin:auto;width:min(920px,94%);background:#102324;color:#fbedd5;font:16px/1.5 system-ui,"Microsoft YaHei",sans-serif}header{position:sticky;top:0;background:#102324;padding:20px 0 12px;border-bottom:1px solid #41605c}h1{font:600 26px serif;margin:0 0 12px}nav,article,section{display:flex;gap:9px;flex-wrap:wrap;align-items:center}section{margin:10px 0;justify-content:space-between}small{color:#acd0c0;font-size:13px}article{padding:14px 0;border-bottom:1px solid #294342}article div{min-width:160px;flex:1}b,small{display:block}button,input,select{font:inherit;font-size:14px;background:#183634;border:1px solid #40625d;border-radius:6px;color:#cee6d9;padding:7px 11px;cursor:pointer}input{min-width:125px;flex:1}button.new{background:#9ed9cb;color:#132f29}button:hover,button.on{background:#f5ca87;color:#23241b}audio{height:35px;max-width:100%}#state{color:#ffd799}main{padding-bottom:55px}</style>
<header><h1>漂泊之森　·　五战拟音对照</h1><nav id="nav"><input placeholder="搜招式或事件" id="q" aria-label="搜索"></nav>
<section><span id="state">每组可单独对比同一个变体</span><audio id="p" controls></audio></section>
<small>原速干声，保留文件音量。水刃对准、惊澜水刃和沉渊水刃沿用上一轮版本。</small></header>
<main></main>
<script>
const samples=${JSON.stringify(samples)}, ids=${JSON.stringify(highlights)};
const $=id=>document.getElementById(id),p=$('p'),q=$('q'),nav=$('nav'),main=document.querySelector('main');
let filter='精选',current=null;p.volume=.4;
function button(text,action){const b=document.createElement('button');b.textContent=text;b.onclick=action;return b}
for(const label of ['精选',...ids.map(id=>samples.find(s=>s.id===id).boss),'全部'])nav.insertBefore(button(label,()=>{q.value='';filter=label;draw()}),q);
q.oninput=()=>{filter='全部';draw()};
function draw(){
 main.replaceChildren();nav.querySelectorAll('button').forEach(b=>b.classList.toggle('on',b.textContent===filter));
 const visible=filter==='精选'?ids.map(id=>samples.find(x=>x.id===id)):samples.filter(x=>filter==='全部'||x.boss===filter);
 for(const item of visible){
  if(!(item.name+item.boss+item.id).toLowerCase().includes(q.value.trim().toLowerCase()))continue;
  const row=document.createElement('article'),info=document.createElement('div'),title=document.createElement('b'),hint=document.createElement('small');
  title.textContent=item.name;hint.textContent=item.boss+'　'+item.id;info.append(title,hint);row.append(info);
  const choices=document.createElement('select');choices.setAttribute('aria-label','变体');
  item.files.forEach((_,i)=>choices.add(new Option('变体 '+(i+1),String(i))));
  if(item.files.length>1)row.append(choices);
  for(const [i,label] of ['旧版','新版'].entries()){
    const b=button('▶ '+label,()=>{
      if(current)current.classList.remove('on');current=b;current.classList.add('on');
      $('state').textContent=item.name+'　'+label+'　'+(Number(choices.value)+1);
      p.src=item.files[Number(choices.value)][i];p.play().catch(err=>{if(err.name!=='AbortError')$('state').textContent='当前播放器无法打开 Ogg 音频'});
    });if(i)b.classList.add('new');row.append(b);
  }
  main.append(row);
 }
 if(!main.children.length)main.textContent='没有找到该招式';
}
draw();</script></html>`;
new (require('node:vm').Script)(page.split('<script>')[1].split('</script>')[0]);
fs.writeFileSync(out+'/boss-ab.html',page);
console.log(samples.length,'events',samples.flatMap(s=>s.files).length,'variants');
