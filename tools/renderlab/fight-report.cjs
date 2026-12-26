const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const ids=process.argv.slice(2);
assert(ids.length && ids.every(x=>/^gpufight\d+$/.test(x)));
const dir=id=>path.join(__dirname,'../../build/renderlab',id,'captures');
const read=(id,file)=>fs.readFileSync(path.join(dir(id),file),'utf8').trim();
function rows(id,name){
  const [header,...data]=read(id,name+'.csv').split(/\r?\n/);
  const cols=header.split(',');
  return data.map(line=>Object.fromEntries(line.split(',').map((x,i)=>[cols[i],isNaN(+x)?x:+x])));
}
const mean=a=>a.reduce((x,y)=>x+y,0)/a.length;
const round=n=>+n.toFixed(4);
function stats(frames,gpu){
  return ['SEPARATE','SHARED'].map(mode=>{
    const a=frames.filter(x=>x.mode===mode),g=gpu.filter(x=>x.mode===mode);
    const f=a.map(x=>x.frame_ns/1e6).sort((x,y)=>x-y);
    assert(f.length && g.length);
    return {mode,n:f.length,fps:round(1000/mean(f)),ms:round(mean(f)),p99:round(f[Math.ceil(f.length*.99)-1]),
      longest:round(f.at(-1)),over16:f.filter(x=>x>1000/60).length,
      cpu:round(mean(a.map(x=>(x.main_ns+x.shadow_ns)/1e6))),gpu:round(mean(g.map(x=>x.post/1e6))),
      near:round(mean(a.map(x=>x.distance<5?1:0))),hits:a.reduce((s,x)=>s+x.hits,0)};
  });
}
let all=[],timers=[],audit=[];
const summary=ids.map(id=>{
  assert.equal(read(id,'DONE.txt'),'complete');
  const frames=rows(id,'frames'),combat=rows(id,'combat'),gpu=rows(id,'gpu'),checks=rows(id,'parity');
  assert.equal(frames.length,combat.length);
  assert(frames.length%64===0 && frames.at(-1).tick-frames[0].tick>=798);
  const moves=new Set();
  frames.forEach((f,i)=>{
    const c=combat[i], shared=Number(f.mode==='SHARED');
    assert(f.tick===c.tick && i===c.frame && c.shared===shared);
    assert(f.draws===1 && f.shadows===1 && c.hits===shared && c.solves===2-shared,id+' frame '+i);
    assert(c.partial>=0 && c.partial<=1 && f.frame_ns>0);
    Object.assign(f,c);
    moves.add(f.move);
  });
  assert(moves.size>=3 && combat.at(-1).boss<combat[0].boss && combat.at(-1).life<combat[0].life);
  assert(checks.length && checks.every(x=>x.delta<1e-4 && x.boots===2));
  all.push(...frames); timers.push(...gpu);audit.push(...checks);
  return {id,moves:[...moves],checks:checks.length,shadowChecks:checks.filter(x=>x.shadow).length,
    maxDelta:Math.max(...checks.map(x=>x.delta)),results:stats(frames,gpu)};
});
const results=stats(all,timers);
const gain=round(100*(results[1].fps/results[0].fps-1));
const report={summary,results,gain,checks:audit.length,shadowChecks:audit.filter(x=>x.shadow).length,
  maxDelta:Math.max(...audit.map(x=>x.delta)),gpuSamples:timers.length};
const target=dir(ids.at(-1));
fs.writeFileSync(path.join(target,'fight.json'),JSON.stringify(report,null,2));
console.table(summary.flatMap(run=>run.results.map(v=>({id:run.id,...v}))));
console.table(results);
console.log({gain,checks:report.checks,shadow:report.shadowChecks,max:report.maxDelta});
const table=rr=>'<table><tr><th>姿态</th><th>帧数</th><th>FPS</th><th>整帧 P99</th><th>傀儡 CPU</th><th>帧内 GPU</th><th>超 16.67 ms</th></tr>'+
  rr.map(r=>'<tr><td>'+[r.mode==='SHARED'?'共享':'分开',r.n,r.fps.toFixed(1),r.p99,r.cpu,r.gpu,r.over16].join('</td><td>')+'</td></tr>').join('')+'</table>';
const html=`<!doctype html><html lang="zh"><meta charset="utf-8"><title>锻造傀儡 · 光影实战</title>
<style>body{margin:4em auto;max-width:980px;padding:0 3%;font:16px/1.7 system-ui;background:#161c22;color:#ebedec}h1,h2,b,a{color:#f7bb76}table,video{width:100%;border-collapse:collapse}th,td{text-align:right;border-bottom:1px solid #485058;padding:9px;font-variant-numeric:tabular-nums}td:first-child,th:first-child{text-align:left}p{color:#c7d1d9}tr:last-child td{color:#72e3cf}</style>
<h1>锻造傀儡 · 光影实战</h1><p>RTX 4070 SUPER · 1920 × 1080 · Complementary Reimagined r5.10.1 · 实体阴影 · ULTRA</p>
<h2>共享骨骼后，平均帧率变化 ${gain.toFixed(2)}%</h2>${table(results)}
<p>耗时单位为毫秒。统计包括全部慢帧。傀儡 CPU 为两次渲染调用之和，GPU 为整帧内的时间戳区间，二者可以重叠。每 11 帧抽测一次 GPU。</p>
<p>独立存档，普通难度，实际锻炉封印开战。生存脚本用铁剑和铁胸甲，512 点生命保证持续交战。每 8 帧一段，按 ABBA BAAB 交错并逐场反转。双方共用同一场实时战斗，相邻帧招式进度可不同。每场预热 15 秒，测量约 40 秒。此结果只覆盖本机、单只傀儡和这一款光影。</p>
<p>每个共享帧都完成一次解算和一次复用。另做 ${report.checks} 次姿态检查，其中阴影 ${report.shadowChecks} 次。每次双脚齐全，位置和法线矩阵元素最大差异 ${report.maxDelta}。</p>
${fs.existsSync(path.join(target,'forge.mp4'))?'<video controls muted loop preload="metadata" src="forge.mp4"></video><p>性能测试结束后单独采集，按游戏时间以 60 FPS 播放。'+read(ids.at(-1),'video.txt')+'</p>':''}
${summary.map(s=>'<h2>'+s.id+'</h2>'+table(s.results)+'<p>'+s.moves.join(' · ')+'</p>').join('')}
<a href="fight.json">查看结构化结果</a> · <a href="combat.csv">最后一场战斗记录</a> · <a href="parity.csv">姿态对照</a></html>`;
fs.writeFileSync(path.join(target,'fight.html'),html);
