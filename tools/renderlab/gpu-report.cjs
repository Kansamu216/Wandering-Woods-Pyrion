// Run with a diagnostic on/off pair, followed by one or more alternating comparison runs.
const fs = require('node:fs'), path = require('node:path'), assert = require('node:assert/strict');
const {createHash} = require('node:crypto');
const root = path.resolve(__dirname, '../../build/renderlab');
const [on,off,...pairs] = process.argv.slice(2);
assert(/^gpu\d+$/.test(on) && /^gpudry\d+$/.test(off) && pairs.length>=2 && pairs.every(p=>/^gpupair\d+$/.test(p)));
assert.equal(new Set(pairs).size,pairs.length);
const scenes={}, all=[], samples=[], deltas=[];
const mean = (r,f)=>r.reduce((n,x)=>n+f(x),0)/r.length;
function stats(frames,gpu) {
    const f=frames.map(r=>r.frame_ns/1e6).sort((a,b)=>a-b);
    const seconds=f.reduce((a,b)=>a+b,0)/1000;
    const ms = key=>mean(gpu,r=>r[key])/1e6;
    const ns=[0,...['sky','entities','weather','level','post'].map(ms)];
    return {frames:f.length,seconds,fps:f.length/seconds,p50:f[Math.ceil(.5*f.length)-1],p99:f[Math.ceil(.99*f.length)-1],
        max:f.at(-1),over16:f.filter(v=>v>16).length,samples:gpu.length,gpuMs:ns[5],
        gpuStages:ns.slice(1).map((v,i)=>v-ns[i]),
        mainMs:mean(frames,r=>r.main_ns)/1e6,shadowMs:mean(frames,r=>r.shadow_ns)/1e6};
}
const group = (f,g)=>Object.fromEntries(Object.entries(Object.groupBy(f,r=>r.mode))
    .map(([k,rows])=>[k,stats(rows,g.filter(r=>r.mode===k))]));
let hashes;
for (const id of [on,off,...pairs]) {
    const dir=path.join(root,id,'captures');
    const read=name=>fs.readFileSync(path.join(dir,name),'utf8').trim();
    const csv=name=>{
        const [header,...lines]=read(name).split(/\r?\n/);
        const cols=header.split(',');
        return lines.map(s=>Object.fromEntries(s.split(',').map((v,i)=>[cols[i],isNaN(+v)?v:+v])));
    };
    assert.equal(read('DONE.txt'),'complete');
    const meta=read('gpu.txt');
    assert(meta.includes(id===off?'backend=flywheel:indirect':'backend=irisflw:iris_instancing'));
    assert(read('../config/iris.properties').includes('enableShaders='+(id!==off)));
    assert.match(read('../config/pyrion-client.toml'),/renderQuality\s*=\s*"ULTRA"/);
    assert.match(read('../shaderpacks/ComplementaryReimagined_r5.10.1.zip.txt'),/^ENTITY_SHADOW=2$/m);
    const files={};
    for (const folder of ['mods','shaderpacks']) {
        const base=path.join(root,id,folder);
        for(const name of fs.readdirSync(base).filter(n=>/\.(zip|jar)$/.test(n)))
            files[name]=createHash('sha256').update(fs.readFileSync(path.join(base,name))).digest('hex');
    }
    hashes ??= files;
    assert.deepEqual(files,hashes);
    const f=csv('frames.csv'),g=csv('gpu.csv');
    assert(f.every(r=>r.frame_ns>0 && r.draws===1 && r.shadows===Number(id!==off)));
    assert(g.every(r=>r.sky>=0 && r.sky<=r.entities && r.entities<=r.weather && r.weather<=r.level && r.level<=r.post));
    const rounds=Object.entries(Object.groupBy(f,r=>r.pass)).map(([i,rows])=>{
        const mode=rows[0].mode;
        assert(rows.every(r=>r.mode===mode));
        assert.equal(new Set(rows.map(r=>r.move)).size,3);
        const statsRow=stats(rows,g.filter(r=>r.pass==i && r.mode===mode));
        const span=rows.at(-1).tick-rows[0].tick;
        const cycles=Math.round(span/118);
        assert((cycles===1 || cycles===2) && Math.abs(span-118*cycles)<=2);
        assert(statsRow.samples>=100 && Math.abs(statsRow.seconds-5.9*cycles)<.3);
        return {mode,...statsRow};
    });
    const byMode=group(f,g);
    scenes[id]={meta,rounds,byMode};
    const log=path.join(dir,'..','gpu-gc.log');
    const pauses=fs.existsSync(log)?[...read('../gpu-gc.log').matchAll(/^\[(\d+)ms\] .*Pause .* ([\d.]+)ms$/gm)]
        .map(m=>({end:+m[1],ms:+m[2]})):[];
    scenes[id].slowFrames=f.filter(r=>r.frame_ns>16e6).map(r=>({...r,
        overlappingGC:r.uptime_ms===undefined?null:pauses.filter(p=>p.end-p.ms<=r.uptime_ms+2 && p.end>=r.uptime_ms-r.frame_ns/1e6-2)}));
    if (!pairs.includes(id)) continue;
    assert.equal(rounds.length,8);
    for(let i=0;i<8;i+=2) {
        const pair=rounds.slice(i,i+2), old=pair.find(r=>r.mode==='FULL'), next=pair.find(r=>r.mode==='NEXT');
        deltas.push({id,pair:i/2+1,old:old.fps,next:next.fps,percent:(next.fps/old.fps-1)*100});
    }
    const check=csv('check.csv');
    assert(check.length===2 && check.every(r=>r.output>0 && r.input>=r.output && r.boots>=10 && r.boots%2===0));
    scenes[id].check=check;
    for (const m of ['FULL','NEXT']) for(const move of ['FLASH','SKIM','VAULT']) for(const d of [-5,0,4]) {
        const stem=[m,move,d].join('_');
        const shot=read(stem+'.txt');
        assert(shot.includes('|move='+move+'|') && shot.includes('|hitDelta='+d+'|phase=2|flw=0|field=0|stamp='+Number(move==='VAULT')));
        const img=fs.readFileSync(path.join(dir,stem+'.png'));
        assert.equal(img.readUInt32BE(16),1920);
        assert.equal(img.readUInt32BE(20),1080);
    }
    all.push(...f); samples.push(...g);
}
const totals=group(all,samples);
const saving = ['main','shadow'].map(pass=>{
    const values=pairs.flatMap(id=>scenes[id].check.filter(r=>r.pass===pass));
    return 100*(1-mean(values,r=>r.output)/mean(values,r=>r.input));
});
const dest=path.join(root,pairs.at(-1));
const wins=deltas.filter(r=>r.percent>0).length;
const rate=100*(totals.NEXT.fps/totals.FULL.fps-1);
fs.writeFileSync(path.join(dest,'gpu-stats.json'),JSON.stringify({scenes,totals,saving,deltas,wins,rate,hashes},null,2)+'\n');
console.table(deltas);
console.table(totals);
console.log({saving,rate,wins});
const diag=scenes[on].byMode;
const modes={FULL:'原合批',NEXT:'优化后'};
const n=(x,d=3)=>x.toFixed(d);
const page=`<!doctype html>
<html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>锻造傀儡 · 光影性能对照</title>
<style>
*{box-sizing:border-box}body{max-width:1250px;margin:auto;background:#101718;color:#ecede6;font:16px/1.65 system-ui;padding:3vw}h1,h2{line-height:1.3;margin:1.2em 0 .5em}small,a,b{color:#ffbc77}p,summary{color:#bccdcc}section{overflow:auto}table{border-collapse:collapse;width:100%;text-align:right;font-variant-numeric:tabular-nums;white-space:nowrap}td,th{padding:9px;border-bottom:1px solid #304242}td:first-child,th:first-child{text-align:left}
select{background:#1b3030;color:#fff;padding:6px;border:1px solid #52615e;font:inherit}label{display:inline-block;margin:0 12px 12px 0}main{display:grid;grid-template-columns:1fr 1fr;gap:12px}figure{margin:0;min-width:0}figure a{display:block;overflow:hidden}img{display:block;width:100%}main.zoom img{transform:scale(1.55);transform-origin:56% 52%}details{margin:1em 0}summary{cursor:pointer}.bar{display:flex;margin-bottom:.4em;height:14px;border-radius:4px;overflow:hidden}.bar i{min-width:1px} @media(max-width:710px){main{grid-template-columns:1fr}table{font-size:13px}}
</style>
<small>PYRION ENGINE　/　GPU　·　1920 × 1080　·　ULTRA</small>
<h1>锻造傀儡的光影性能</h1>
<p>RTX 4070 SUPER　·　Complementary Reimagined r5.10.1　·　实体阴影开启</p>
<p><b>${n(totals.FULL.fps,1)} → ${n(totals.NEXT.fps,1)} FPS</b>　平均变化 ${n(rate,1)}%　·　${deltas.length} 组相邻对照中有 ${wins} 组更快</p>
<section><table><tr><th>整场统计</th><th>帧率</th><th>帧时间 P99</th><th>最长帧</th><th>GPU 区间</th><th>主画面提交</th><th>阴影提交</th></tr>
${Object.entries(modes).map(([key,label])=>{const s=totals[key];return '<tr><td>'+label+'</td><td>'+n(s.fps,1)+'</td>'+[s.p99,s.max,s.gpuMs,s.mainMs,s.shadowMs].map(v=>'<td>'+n(v)+' ms</td>').join('')+'</tr>';}).join('')}</table></section>
<p>主画面和阴影的模型顶点在预热抽查中分别减少 ${n(saving[0],1)}% 和 ${n(saving[1],1)}%。提交耗时为渲染线程执行傀儡绘制的时间，和 GPU 区间有重叠。</p>
<details><summary>展开逐组实测</summary><section><table><tr><th>场次 / 组</th><th>原合批 FPS</th><th>优化后 FPS</th><th>变化</th></tr>
${deltas.map(r=>'<tr><td>'+r.id+' / '+r.pair+'</td><td>'+n(r.old,1)+'</td><td>'+n(r.next,1)+'</td><td>'+n(r.percent,2)+'%</td></tr>').join('')}</table></section></details>
<h2>动作与投影</h2>
<label>场次 <select id="scene">${pairs.map(p=>'<option>'+p+'</option>').join('')}</select></label>
<label>动作 <select id="move"><option value="FLASH">快斩</option><option value="VAULT">跳砸</option><option value="SKIM">上挑</option></select></label>
<label>时刻 <select id="beat"><option value="-5">命中前 5 刻</option><option value="0">命中</option><option value="4" selected>命中后 4 刻</option></select></label>
<label><input type="checkbox" id="zoom" checked> 放大角色</label>
<main>${Object.entries(modes).map(([key,name])=>'<figure data-mode="'+key+'"><figcaption>'+name+'</figcaption><a target="_blank" rel="noopener"><img alt="'+name+'"></a></figure>').join('')}</main>
<p>同一游戏刻，子帧和光影历史可能不同。点击截图查看原图。截图、磁盘写入和顶点校验均放在采样区间外。</p>
<h2>开销来自哪里</h2>
<p>从帧开始到天空、实体、天气、世界绘制结束和帧结束，按事件顺序标出各段耗时。各段可含其他排队的绘制和等待。切换傀儡显示和投影只用于定位开销。</p>
${[['完整场景',diag.FULL],['仅去掉傀儡投影',diag.MAIN],['隐藏傀儡绘制',diag.EMPTY],['关闭光影，保留傀儡',scenes[off].byMode.FULL]].map(([label,s])=>'<div>'+label+'　'+n(s.gpuMs)+' ms</div><div class="bar">'+s.gpuStages.map((v,i)=>'<i title="'+n(v)+' ms" style="background:'+['#698b9c','#b5cbd5','#65d4c2','#ffbc77','#d36c53'][i]+';width:'+v/diag.FULL.gpuMs*96+'%"></i>').join('')+'</div>').join('')}
<p>完整场景里，天气事件至世界绘制结束的区间为 ${n(diag.FULL.gpuStages[3])} 毫秒。隐藏傀儡后该段为 ${n(diag.EMPTY.gpuStages[3])} 毫秒。阶段计时无法单独归因到某一个光影着色器。</p>
<p>每轮覆盖固定镜头下跳砸、快斩、上挑的完整循环。每 11 帧采集一组 GPU 时间戳，整场帧率使用全部帧。关光影诊断固定使用原合批，场景保持原生无光影特效。</p>
<p>原合批有 ${totals.FULL.over16ms} 帧超过 16 ms，优化后有 ${totals.NEXT.over16ms} 帧。单次长帧的时刻与可用的垃圾回收记录可在统计文件中核对。</p><a href="gpu-stats.json">逐轮数据和文件指纹</a>
<script>
const get=id=>document.getElementById(id);
function sync(){
document.querySelector('main').classList.toggle('zoom',get('zoom').checked);
for(const f of document.querySelectorAll('figure')){
const url='../'+get('scene').value+'/captures/'+[f.dataset.mode,get('move').value,get('beat').value].join('_')+'.png';
f.querySelector('img').src=url;f.querySelector('a').href=url;
}}
document.addEventListener('change',sync);sync();
</script></html>`;
fs.writeFileSync(path.join(dest,'gpu.html'),page);
