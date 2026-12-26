const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const ids=process.argv.slice(2);
assert(ids.length && ids.every(id=>/^mill[a-z]*\d+$/.test(id)));
const directory=id=>path.resolve(__dirname,'../../build/renderlab',id,'captures');
const read=(id,name)=>fs.readFileSync(path.join(directory(id),name),'utf8').trim();
function csv(id,name){
  const [head,...data]=read(id,name+'.csv').split(/\r?\n/);
  const cols=head.split(',');
  return data.map(line=>Object.fromEntries(line.split(',').map((x,i)=>[cols[i],isNaN(+x)?x:+x])));
}
const mean=a=>a.reduce((s,x)=>s+x,0)/a.length;
const ms=x=>+(x/1e6).toFixed(3);
const percentile=(a,p)=>ms(a.slice().sort((x,y)=>x-y)[Math.ceil(a.length*p)-1]);
const pairs={FULL:[],NEXT:[]},timers={FULL:[],NEXT:[]};
function summary(id,mode,frames,gpu){
  const values=frames.map(v=>v.frame_ns);
  assert(values.length && gpu.length && values.every(v=>v>0) && gpu.every(g=>g.end>0));
  return {id,mode,n:frames.length,fps:+(1e9/mean(values)).toFixed(1),ms:ms(mean(values)),p99:percentile(values,.99),
    max:ms(Math.max(...values)),slow:values.filter(x=>x>1e9/60).length,
    cpu:ms(mean(frames.map(x=>x.main_ns+x.shadow_ns))),gpu:ms(mean(gpu.map(x=>x.end))),samples:gpu.length};
}
const details=[],metrics=[];
for(const id of ids){
  assert.equal(read(id,'DONE.txt'),'complete');
  const a=csv(id,'frames'),g=csv(id,'gpu'),t=csv(id,'ticks').map(x=>x.ns),info=read(id,'mill.txt');
  const [before,after]=[...info.matchAll(/tables=(\d+), presses=(\d+), plates=(\d+), sheets=(\d+)/g)].map(x=>x.slice(1).map(Number));
  const [tables,presses]=after;
  assert.equal(tables,/^mill(hall|create)/.test(id)?0:120);
  assert.equal(presses,/^mill(hall|own)/.test(id)?0:120);
  assert(!tables || after[2]>before[2]);assert(!presses || after[3]>before[3]);
  assert(t.length>100 && a.every(f=>f.draws===tables && f.shadows===(id.startsWith('milldry')?0:tables)));
  details.push({id,tables,presses,plates:after[2]-before[2],sheets:after[3]-before[3],
    backend:/backend=(\S+)/.exec(info)[1],mspt:ms(mean(t)),p99tick:percentile(t,.99),ticks:t.length});
  for(const [mode,frames] of Object.entries(Object.groupBy(a,f=>f.mode))){
    const samples=g.filter(x=>x.mode===mode);
    metrics.push(summary(id,mode,frames,samples));
    if(id.startsWith('millpair')) {
      pairs[mode].push(...frames);
      timers[mode].push(...samples);
    }
  }
}
const results=Object.keys(pairs).filter(k=>pairs[k].length).map(k=>summary('合并对照',k,pairs[k],timers[k]));
if(results.length) assert(results.length===2 && results[0].n===results[1].n);
console.table([...metrics,...results]);console.table(details);
const dest=directory(ids.find(id=>id.startsWith('milllive'))||ids.at(-1));
const table=(heads,rows)=>'<div class="scroll"><table><tr><th>'+heads.join('</th><th>')+'</th></tr>'+
 rows.map(r=>'<tr><td>'+r.join('</td><td>')+'</td></tr>').join('')+'</table></div>';
const perf=rows=>table(['场次','模式','帧数','FPS','P99','方块渲染 CPU','帧内 GPU','超过 16.67 ms'],rows.map(r=>
  [r.id,r.mode,r.n,r.fps,r.p99,r.cpu,r.gpu,r.slow]));
const html=`<!doctype html><html lang="zh"><meta charset="utf-8"><title>混合工坊 · 实机测试</title>
<style>body{max-width:1120px;margin:3em auto;padding:0 3%;background:#161b20;color:#eaece9;font:16px/1.7 system-ui}h1,h2,a{color:#fac485}img,table{width:100%;border-collapse:collapse}td,th{text-align:right;border-bottom:1px solid #48575d;padding:8px;font-variant-numeric:tabular-nums;white-space:nowrap}td:first-child,th:first-child{text-align:left}.scroll{overflow:auto}p{color:#c1d2dc}strong{color:#70e6cf}</style>
<h1>混合工坊 · 240 台加工设备</h1>
<p>RTX 4070 SUPER · 1920 × 1080 · ULTRA · Complementary Reimagined r5.10.1 · 8 区块 · 固定机位</p>
<img src="mill.png" alt="隔离工坊全景">
<h2>交替对照</h2>${perf(results)}
<p>FULL 为原绘制，NEXT 为定型钢坯实例化。两场每 10 帧一段，按 ABBA BAAB 交替并反转顺序。实体阴影、热纹、落锤变形、火花保留。统计含全部慢帧。耗时单位为毫秒。CPU 只含自研锻造台原生方块实体绘制调用，不含 Flywheel。GPU 每 7 帧抽测一帧，时间戳区间包含等待，无法直接与 CPU 相加。</p>
<h2>分组与独立复测</h2>${perf(metrics)}
<p>hall 为空场，own 为自研线，create 为机械动力线，dry 为关光影，live 为新版连续运行，fallback 为不安装光影兼容插件的新版。独立场次 FULL 表示完整显示。NO_OVERLAY 与 NO_SHADOW_OVERLAY 仅用于定位自研锻造台原生绘制开销，分别略过两个通道与仅略过阴影通道。</p>
<h2>生产及服务器刻</h2>${table(['场次','后端','锻造台','冲压机','钢板','铁板','平均 MSPT','P99 刻'],details.map(d=>['<a href="../../'+d.id+'/captures/mill.txt">'+d.id+'</a>',d.backend,d.tables,d.presses,d.plates,d.sheets,d.mspt,d.p99tick]))}
<p>每个工位配手摇曲柄、传动轴、创造马达、齿轮和置物台。脚本补料和收取成品。产量按各场采样期间增量统计，窗口长度不同。服务器计时取单机集成服 Pre 至 Post，包含投料脚本。固定机位压力场不代表整合包的一般帧率。</p><a href="mill.json">下载数据</a></html>`;
fs.writeFileSync(path.join(dest,'mill.json'),JSON.stringify({results,metrics,details},null,2));
fs.writeFileSync(path.join(dest,'mill.html'),html);
