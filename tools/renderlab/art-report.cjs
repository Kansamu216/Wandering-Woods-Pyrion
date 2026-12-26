'use strict';
// Compare equal-weight runs, excluding the warm-up, screenshots and reload from timing.
const fs = require('node:fs'), path = require('node:path'), assert = require('node:assert/strict');
process.chdir(path.resolve(__dirname,'../../build/renderlab'));
const start = Number(process.argv[2] || 62);
const read = file => fs.readFileSync(file,'utf8').replaceAll('\r','');
const avg = a => a.reduce((s,x)=>s+x,0)/a.length;
const mb = b => b/1048576;
const sha = new Set(), ids = new Set();
const results = ['plain','sealed','sealed','plain'].map((mode,index) => {
    const name='millpyrion'+(start+index), dir=name+'/captures/', log=read(name+'.log');
    assert(log.includes('BUILD SUCCESSFUL') && fs.existsSync(dir+'DONE.txt'), name);
    const coord = log.split('\n').find(x=>x.includes('Got mod coordinates'));
    assert(coord?.includes(mode==='plain'?'control.jar':'pyrion-') && !coord.includes('resources\\main'));
    assert(log.includes('Pyrion art verify verified 1684 resources'));
    assert(!/Unable to load model.*pyrion:|Missing textures.*pyrion:|Failed to load texture.*pyrion:/i.test(log));
    const state=read(dir+'reload.txt');
    assert(state.includes('visuals=840 backend=pyrion:iris_instancing pack=true quality=ULTRA'));
    assert(state.includes('passes=120/120'));
    const marks = {};
    for(const [_,type,phase,t,heap,pid,dt] of log.matchAll(/\[ART\] (\w+) (\w+) uptime=(\d+) heap=(\d+) pid=(\d+) reload_ms=(\d+)/g)){
        assert.equal(mode,type);
        marks[phase]={ms:Number(t), heapMiB:mb(+heap),dt:+dt};
    }
    const art=[...log.matchAll(/\[ART\] visible=(\d+) protected=(\d+) sha256=(\w+)/g)];
    assert.equal(art.length,2);
    for (const [_,visible,protectedCount,hash] of art) {
        assert.equal(+visible,1682); assert.equal(+protectedCount,mode==='plain'?0:1682);
        sha.add(hash);
    }
    const iris=read(name+'/config/iris.properties');
    assert(iris.includes('enableShaders=true'));
    ids.add(iris.match(/^shaderPack=(.+)$/m)[1]);
    const frames=read(dir+'frames.csv').trim().split('\n').slice(1).map(x=>Number(x.split(',')[3])/1e6).sort((a,b)=>a-b);
    const rss=read(name+'.rss.csv').trim().split('\n').slice(1).map(x=>x.split(',').map(Number));
    const window=t=> t>=marks.sample.ms && t<=marks.end.ms;
    const work=rss.filter(row=>window(row[0])).map(r=>mb(r[1]));
    assert(work.length>=15);
    const gc=[...read(name+'/art-gc.log').matchAll(/\[(\d+)ms\].*?\d+M->(\d+)M/g)]
        .filter(m=>window(+m[1])).map(m=>+m[2]);
    const decryption=log.match(/Pyrion art verified 1684 resources in ([\d.]+) ms/);
    assert.equal(!!decryption,mode==='sealed');
    return {name,mode,title:marks.title.ms,ready:marks.ready.dt,restored:marks.restored.dt,
        ms:decryption?+decryption[1]:0,workMiB:avg(work),peakMiB:mb(Math.max(...rss.map(r=>r[2]))),
        gcMiB:gc.length?avg(gc):null,fps:1000/avg(frames),p99:frames[Math.ceil(frames.length*.99)-1],
        samples:work.length,frames:frames.length,marks};
});
assert.equal(sha.size,1); assert.equal(ids.size,1);
const columns=['title','ready','restored','ms','workMiB','peakMiB','gcMiB','fps','p99'];
function summarize(mode) {
    const rows=results.filter(r=>r.mode===mode);
    return Object.fromEntries(columns.map(k=>[k,rows.every(r=>r[k]!=null)?avg(rows.map(r=>r[k])):null]));
}
const summary = {shader:[...ids][0],content:[...sha][0],plain:summarize('plain'),sealed:summarize('sealed'),results};
fs.mkdirSync('art-comparison',{recursive:true});
fs.writeFileSync('art-comparison/results.json',JSON.stringify(summary,null,2)+'\n');
console.table([...results,{name:'plain',...summary.plain},{name:'sealed',...summary.sealed}].map(r=>({
    run:r.name,...Object.fromEntries(columns.map(k=>[k,r[k]?.toFixed(2)]))
})));
const units=['启动 ms','重载 ms','恢复 ms','解密 ms','工坊 MiB','峰值 MiB','回收后 MiB','FPS','P99 ms'];
const labels = {plain:'明文',sealed:'加密'};
const tr=(name,r)=>'<tr><th>'+name+'</th>'+columns.map(k=>'<td>'+(r[k]?.toFixed(k==='ms'||k==='p99'?2:1)??'—')+'</td>').join('')+'</tr>';
const shots=[['close','机械近景'],['mill','工坊全景'],['reload','重载后']];
const image=(r,file)=>'../'+r.name+'/captures/'+file+'.png';
const html=`<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>漂泊之森 · 资源保护实测</title>
<style>
body{background:#101820;color:#e6ecec;font:16px/1.7 system-ui,sans-serif;margin:4% auto;padding:0 4%;max-width:1240px}
header,a,h2{color:#93e5cd}h1{line-height:1.25;font-size:clamp(28px,4vw,46px)}small,p{color:#c0cdd7}
table{width:100%;font-variant-numeric:tabular-nums;border-collapse:collapse;font-size:14px;white-space:nowrap}
td,th{text-align:right;padding:.65em;border-bottom:1px solid #35414b}th:first-child{text-align:left}tfoot{color:#9dead4;background:#182e35}
section{overflow:auto}article{display:grid;grid-template-columns:1fr 1fr;gap:1em}img{width:100%;display:block;border-radius:6px;margin:.5em 0}figure{margin:0}a{text-decoration:none}
@media(max-width:760px){article{grid-template-columns:1fr}}
</style><header>PYRION　/　RENDER LAB　/　2026.12.22</header>
<h1>加密资源加载与工坊实测</h1>
<p>RTX 4070 SUPER　·　1920 × 1080　·　ULTRA　·　${summary.shader}　·　Flywheel 1.0.7　·　Kinetics 0.3.0-alpha.4</p>
<h2>同一工坊，四次独立启动</h2>
<section><table><thead><tr><th>场次</th>${units.map(t=>'<th>'+t+'</th>').join('')}</tr></thead>
<tbody>${results.map(r=>tr(labels[r.mode]+' '+r.name.slice(10),r)).join('')}</tbody>
<tfoot>${tr('明文均值',summary.plain)}${tr('加密均值',summary.sealed)}</tfoot></table></section>
<p>启动从 JVM 起算到标题画面可交互。重载计至资源任务完成，恢复计至加载遮罩消失。解密含归档读取、认证及索引解析。工坊为稳定采样期的进程工作集均值，峰值为该进程的最高工作集，回收后为同一采样期自然 GC 后的堆均值。各轮等权。每种包仅两场，不能据此判断长期内存趋势。</p>
<h2>渲染与资源一致性</h2>
<p>120 台锻造设备和 120 台压机持续运行。重载后每场均恢复 840 个实例，主画面和阴影各 120 次绘制。1,682 份可枚举模型与贴图的内容摘要一致，另校验两份动画元数据。进入世界后与重载后的实际后端均为 pyrion:iris_instancing。场景运动相位有差异。</p>
${shots.map(([file,title])=>'<h2>'+title+'</h2><article>'+results.slice(0,2).map(r=>'<figure><figcaption>'+labels[r.mode]+' · '+r.name+'</figcaption><a href="'+image(r,file)+'"><img loading="lazy" alt="'+title+'" src="'+image(r,file)+'"></a></figure>').join('')+'</article>').join('')}
<p><a href="results.json">查看数值和完整校验值</a>　${results.map(r=>'<a href="../'+r.name+'.log">'+r.name+'</a>').join('　')}</p></html>`;
fs.writeFileSync('art-comparison/index.html',html);
