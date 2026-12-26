// node tools/renderlab/works-report.cjs millxlive01 [millxbase01] millxpyrion01 [millxlive02 millxpyrion02 ...]
'use strict';
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const {createHash} = require('node:crypto');


const groups = {
  millxlive:   {label:'原插件', backend:'irisflw:iris_instancing', color:'#8cbaff'},
  millxbase:   {label:'Pyrion alpha.2', backend:'pyrion:iris_instancing', color:'#ffb876', version:'alpha.2'},
  millxpyrion: {label:'Pyrion alpha.3', backend:'pyrion:iris_instancing', color:'#57dec3', version:'alpha.3'}
};
const views = {mill:'工坊全景', close:'传送带近景', steam:'蒸汽机', moving:'移动结构'};
const scene = {tables:504, presses:504, steam:12, belts:24, moving:6};
const minVisuals = 3528, slowMs = 16.67, warningPct = 5;
const directory = id => path.resolve(__dirname, '../../build/renderlab', id, 'captures');
const read = (id,file) => fs.readFileSync(path.join(directory(id),file),'utf8').trim();
const url = (id,file) => '../../'+id+'/captures/'+file;
const groupOf = id => id.replace(/\d+$/,'');
const sum = values => values.reduce((a,b)=>a+b,0);
const mean = values => sum(values)/values.length;
const ms = ns => +(ns/1e6).toFixed(3);
const p99 = values => ms([...values].sort((a,b)=>a-b)[Math.ceil(.99*values.length)-1]);

function csv(id,file,header) {
  const [head,...rows] = read(id,file).split(/\r?\n/);
  assert(head===header && rows.length, file+' 缺少数据或表头不符');
  const keys = head.split(',');
  return rows.map((line,i)=>{
    const parts = line.split(',');
    const error = file+' 第 '+(i+2)+' 行数据无效';
    assert(parts.length===keys.length,error);
    const row = {};
    keys.forEach((key,j)=>{
      const s = parts[j];
      if (key==='mode') assert(s==='FULL',error+'，预期 FULL');
      else {
        assert(/^-?\d+$/.test(s) && Number.isSafeInteger(+s),error+'，字段 '+key);
        row[key] = +s;
      }
    });
    return row;
  });
}

function snapshot(line,group,stage) {
  const fields = Object.fromEntries([...line.matchAll(/(\w+)=([^,\s\]]+)/g)].map(m=>[m[1],m[2]]));

  const expected = {...scene,backend:groups[group].backend,pack:true,quality:'ULTRA'};
  for (const [key,value] of Object.entries(expected)) {
    assert(fields[key]===String(value),stage+' '+key+' 应为 '+value+'，实际为 '+(fields[key]??'缺失'));
  }
  for (const key of ['plates','sheets','visuals','fed','collected']) {
    assert(/^\d+$/.test(fields[key]) && Number.isSafeInteger(+fields[key]),stage+' 无效字段 '+key);
  }
  assert(+fields.visuals>=minVisuals,stage+' 视图数不足 '+minVisuals);
  assert(/^[1-9]\d*\/[1-9]\d*$/.test(fields.passes),stage+' 主画面或阴影调用异常 '+fields.passes);
  return Object.fromEntries(Object.entries(fields).map(([k,v])=>[k,/^\d+$/.test(v)?Number(v):v]));
}

function loadRun(id) {
  const group = groupOf(id);
  assert(read(id,'DONE.txt')==='complete','场次未完成');
  const [renderer,...lines] = read(id,'mill.txt').split(/\r?\n/);
  assert(renderer && lines.length===2,'mill.txt 应含显卡及两次采样状态');
  const before = snapshot(lines[0],group,'采样前');
  const after = snapshot(lines[1],group,'采样后');

  const output = {};
  for (const key of ['plates','sheets','fed','collected']) {
    output[key] = after[key]-before[key];
    assert(output[key]>0,key+' 采样期间未增加');
  }

  const frames = csv(id,'frames.csv','frame,mode,tick,frame_ns,main_ns,shadow_ns,draws,shadows');
  frames.forEach((f,i)=>{
    assert(f.frame===i && f.frame_ns>0 && f.main_ns>=0 && f.shadow_ns>=0,'第 '+i+' 帧序号或耗时异常');
    assert(f.draws>0 && f.shadows>0,'第 '+i+' 帧 draws/shadows 异常 '+f.draws+'/'+f.shadows);
  });
  const gpu = csv(id,'gpu.csv','frame,mode,sky,entities,blocks,weather,end');
  gpu.forEach((g,i)=>{
    assert(g.end>0 && frames[g.frame] && (!i || gpu[i-1].frame<g.frame),'GPU 采样异常，帧号 '+g.frame);
  });
  const ticks = csv(id,'ticks.csv','tick,ns').map(t=>t.ns);
  assert(ticks.length>100 && ticks.every(t=>t>0),'服务器刻不足或耗时异常');
  const hasImage = file => {
    const stat = fs.statSync(path.join(directory(id),file),{throwIfNoEntry:false});
    return stat?.isFile() && stat.size>0;
  };
  const images = {};
  for (const key of Object.keys(views)) {
    const file = key+'.png';
    assert(hasImage(file),'缺少截图 '+file);
    images[key] = url(id,file);
  }
  const root=path.dirname(directory(id));
  const jarNames=fs.readdirSync(path.join(root,'mods')).filter(f=>f.endsWith('.jar'));
  function hash(file) {
    const bytes=fs.readFileSync(path.join(root,file));
    // Iris writes a fresh timestamp comment on every launch. Keep every option and its order.
    const content=file.endsWith('.txt') ? bytes.toString('utf8').split(/\r?\n/).filter(l=>!l.startsWith('#')).join('\n') : bytes;
    return createHash('sha256').update(content).digest('hex');
  }
  const installed=pattern=>jarNames.filter(f=>pattern.test(f));
  const iris=installed(/^iris-neoforge-/), sodium=installed(/^sodium-neoforge-/);
  const compat=installed(/^iris-flywheel-compat-/), pyrion=installed(/^pyrion-kinetics-/);
  const live=group==='millxlive';
  assert(iris.length===1 && sodium.length===1 && compat.length===Number(live) &&
         pyrion.length===Number(!live) && jarNames.length===3,'隔离组模组文件不符');
  const plugin=live?compat[0]:pyrion[0];
  const version=plugin.match(/alpha\.\d+/i)?.[0];
  if(!live && version) assert(version===groups[group].version,'插件版本与场次不符 '+plugin);
  const pack=read(id,'../config/iris.properties').match(/^shaderPack=([^\r\n]+)/m)?.[1];
  assert(pack && /^[\w.-]+\.zip$/.test(pack),'光影包名异常');
  const inputs=Object.fromEntries([...jarNames.map(f=>'mods/'+f),'shaderpacks/'+pack,'shaderpacks/'+pack+'.txt'].map(f=>[f,hash(f)]));
  const details = {id,group,renderer,before,after,inputs,pack,plugin,backend:after.backend,
    visuals:after.visuals,tables:after.tables,presses:after.presses,...output,ticks:ticks.length,...images};
  return {id,group,frames,gpu,ticks,details};
}

function range(values) {
  let min=Infinity, max=-Infinity;
  for(const v of values) { min=Math.min(min,v); max=Math.max(max,v); }
  return {min,max,mean:+mean(values).toFixed(3)};
}

// Pool raw samples so unequal run lengths and percentile tails retain their weight.
function summary(id,runs) {
  const frames = runs.flatMap(r=>r.frames), times = frames.map(f=>f.frame_ns);
  const gpu = runs.flatMap(r=>r.gpu.map(g=>g.end)), ticks = runs.flatMap(r=>r.ticks);
  const slow = times.filter(ns=>ns>slowMs*1e6).length;
  return {id,label:groups[runs[0].group].label,group:runs[0].group,mode:'FULL',runs:runs.length,n:times.length,seconds:+(sum(times)/1e9).toFixed(3),
    fps:+(1e9/mean(times)).toFixed(1),ms:ms(mean(times)),p99:p99(times),max:ms(times.reduce((a,b)=>Math.max(a,b))),
    slow,slowPct:+(100*slow/times.length).toFixed(2),cpu:ms(mean(frames.map(f=>f.main_ns+f.shadow_ns))),
    gpu:ms(mean(gpu)),samples:gpu.length,mspt:ms(mean(ticks)),p99tick:p99(ticks),
    ticks:ticks.length,draws:range(frames.map(f=>f.draws)),shadows:range(frames.map(f=>f.shadows)),
    visuals:range(runs.flatMap(r=>[r.details.before.visuals,r.details.after.visuals])),
    ...Object.fromEntries(['plates','sheets','fed','collected'].map(k=>[k,sum(runs.map(r=>r.details[k]))]))};
}

function compare(results,details) {
  const warnings=[];
  if(new Set(details.map(d=>d.renderer)).size>1) warnings.push('检测到不同渲染设备，请分开解读跨设备数据。');
  for(const [i,a] of results.entries()) for(const b of results.slice(i+1)) {
    for(const key of ['draws','shadows','visuals']) {
      const gap=['mean','min','max'].some(k=>{
        const x=a[key][k],y=b[key][k];
        return Math.abs(x-y)*100>warningPct*Math.min(x,y);
      });
      const describe=r=>r.label+' '+r[key].min+'–'+r[key].max+'（均值 '+r[key].mean+'）';
      if(gap) warnings.push(key+' 组间差异超过 '+warningPct+'% · '+describe(a)+' / '+describe(b)+'，请核对视距和可见范围。');
    }
  }
  return warnings;
}

function submission(id) {
  const log=read(id,'../../'+id+'.log');
  const measured=log.split('[MILL] sampling ')[1]?.split('[MILL] complete ')[0];
  assert(measured,'缺少测量窗口 '+id);
  const samples=[...measured.matchAll(/Pyrion 500 frames (.*)/g)].slice(1).map(m=>
    Object.fromEntries([...m[1].matchAll(/(\w+)=(\d+)/g)].map(p=>[p[1],Number(p[2])])));
  assert(samples.length,'没有完整的 500 帧计数 '+id);
  const counts={id,frames:500*samples.length};
  for(const key of ['spans','uploads','dirty','bytes','mainDraws','mainBinds','shadowDraws','shadowBinds']){
    counts[key]=sum(samples.map(s=>s[key]));
    assert(counts[key]>0,'无效的提交计数 '+key);
  }
  return counts;
}

function report(ids) {
  assert(ids.length && ids.every(id=>/^millx(live|base|pyrion)\d+$/.test(id)),
    '用法 node tools/renderlab/works-report.cjs millxlive01 [millxbase01] millxpyrion01 [...]');
  assert(new Set(ids).size===ids.length,'同一场次不能重复计入，请传入不同编号');
  for (const key of ['millxlive','millxpyrion']) {
    assert(ids.some(id=>groupOf(id)===key),'缺少必测组 '+key+'NN');
  }
  const runs = ids.map(id=>{
    try { return loadRun(id); }
    catch (error) { throw new Error(id+' · '+error.message); }
  });
  const results = [];
  const observed=new Map();
  for (const {details} of runs) for(const [file,digest] of Object.entries(details.inputs)){
    // Compare the common baseline across groups and the plugin only within its own version.
    const slot=file==='mods/'+details.plugin ? details.group : file.startsWith('shaderpacks/') ?
      path.extname(file) : path.basename(file).split('-')[0];
    if(observed.has(slot)) assert.equal(observed.get(slot),digest,'对照组文件不一致 '+file);
    observed.set(slot,digest);
  }
  for (const key of Object.keys(groups)) {
    const subset = runs.filter(r=>r.group===key);
    if (subset.length) results.push(summary(key,subset));
  }
  const details=runs.map(r=>r.details);
  const streams=ids.filter(id=>groupOf(id)==='millxpyrion').map(submission);
  return {scene:{...scene,renderDistance:13,minVisuals,slowMs,warningPct},results,streams,
    metrics:runs.map(r=>summary(r.id,[r])),details,warnings:compare(results,details)};
}

const escape = s => s.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;');
function table(headers,rows) {
  return '<div class="scroll"><table><thead><tr><th>'+headers.join('</th><th>')+'</th></tr></thead><tbody>'+
    rows.map(r=>'<tr><td>'+r.join('</td><td>')+'</td></tr>').join('')+'</tbody></table></div>';
}

function html({results,metrics,details,warnings,streams}) {
  const tag = key => `<b style="color:${groups[key].color}">${groups[key].label}</b>`;
  function chart(key,title,tip,unit='') {
    const max = key==='slowPct'?100:Math.max(...results.map(r=>r[key]),.001);
    return `<section><h3>${title}<small>${tip}</small></h3>${results.map(r=>
      `<div class="bar">${tag(r.group)}<div class="track"><div style="width:${100*r[key]/max}%;background:${groups[r.group].color}"></div></div>
      <strong>${r[key]}${unit}</strong></div>`).join('')}</section>`;
  }
  function perf(rows,pooled) {
    return table([pooled?'分组':'场次',pooled?'场数':'分组','总帧数','时长 (s)','平均 FPS','平均帧','P99','最长帧','>16.67 ms','占比','绘制 CPU','帧内 GPU','平均 MSPT','刻 P99'],
      rows.map(r=>[pooled?tag(r.group):r.id,pooled?r.runs:tag(r.group),r.n,r.seconds,r.fps,r.ms,r.p99,r.max,r.slow,r.slowPct+'%',r.cpu,r.gpu,r.mspt,r.p99tick]));
  }

  const span = v => v.min===v.max ? v.min : v.min+'–'+v.max;
  function production(rows,pooled) {
    return table([pooled?'分组':'场次记录','钢板增量','铁板增量','投料','回收','服务器刻','GPU 样本','视图数','draws','shadows'],
      rows.map(r=>[pooled?tag(r.group):`<a href="${url(r.id,'mill.txt')}">${r.id}</a>`,
        r.plates,r.sheets,r.fed,r.collected,r.ticks,r.samples,span(r.visuals),span(r.draws),span(r.shadows)]));
  }
  function panel(group,side) {
    const initial = details.findLast(d=>d.group===group);
    const options = details.map(d=>`<option value="${d.id}" ${d===initial?'selected':''}>${groups[d.group].label} · ${d.id}</option>`);
    const shots = Object.entries(views).map(([key,label])=>
      `<a href="${initial[key]}" data-view="${key}" target="_blank" rel="noopener">
        <small>${label}</small><img src="${initial[key]}" alt="${initial.id} ${label}" loading="lazy"></a>`);
    return `<article><select aria-label="${side}场次">${options.join('')}</select>${shots.join('')}</article>`;
  }
  const devices = [...new Set(details.map(d=>d.renderer))];
  return `<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>千台工坊 · Iris 光影后端对照</title>
<style>
*{box-sizing:border-box}body{margin:0 auto;padding:36px 4% 60px;max-width:1480px;background:#10171d;color:#edf4fa;font:15px/1.65 system-ui,"Microsoft YaHei",sans-serif;font-variant-numeric:tabular-nums}
header,h3{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}header{color:#57dec3;letter-spacing:.08em;border-bottom:1px solid #344551;padding-bottom:14px}
h1{font-size:clamp(26px,4vw,42px);margin:25px 0 0}h2{margin:36px 0 12px}h3{margin:0 0 18px}p,small,th{color:#adbfcd;font-weight:400}p{margin:8px 0 18px}a{color:#96d5ff;text-underline-offset:4px}
.charts,.pair{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:16px}.pair{grid-template-columns:repeat(2,minmax(0,1fr))}
section,select{background:#19252f;border-radius:10px;padding:20px;border:1px solid #30414e}
.bar{display:grid;grid-template-columns:7.6em 1fr 5em;gap:8px;align-items:center;margin:10px 0}.track,.track div{border-radius:5px;height:10px}.track{background:#31404c}strong{text-align:right}
.scroll{overflow:auto}table{white-space:nowrap;width:100%;border-collapse:collapse;font-size:14px}td,th{text-align:right;padding:10px;border-bottom:1px solid #30414e}td:first-child,th:first-child{text-align:left;padding-left:0}tbody tr:hover{background:#19252f}
select{width:100%;color:inherit;font:inherit;padding:9px 12px;cursor:pointer}article a{display:block;margin-top:10px}img{width:100%;aspect-ratio:16/9;border-radius:6px;vertical-align:top}aside{border-left:3px solid #ffb876;padding:10px 16px;background:#30281f;color:#ffd39f}select{position:sticky;top:0}
@media(max-width:980px){.charts{grid-template-columns:1fr}}@media(max-width:600px){.pair{grid-template-columns:1fr}}
</style></head><body>

<header><b>PYRION　/　千台工坊</b><a href="works.json" download>下载 JSON</a></header>
<h1>Iris 光影后端对照</h1>
<p>${results.length} 组 · ${metrics.length} 场 · 1920 × 1080 · ULTRA · 视距 13 区块 · ${escape(details[0].pack)}<br>
504 台锻造台 · 504 台冲压机 · 24 条传送带 · 12 台蒸汽机 · 6 组移动结构<br>${devices.map(escape).join(' / ')}</p>
${warnings.length?'<aside><b>对照警告</b><br>'+warnings.map(escape).join('<br>')+'</aside>':''}
<div class="charts">${chart('fps','平均 FPS','越高越好')}${chart('p99','P99 帧耗时','毫秒，越低越好')}${chart('slowPct','长帧占比','超过 16.67 ms','%')}</div>
<h2>分组汇总</h2>${perf(results,true)}

<p>同组汇总原始样本。平均 FPS 为总帧数除以总时长。P99 取耗时升序第 ⌈样本数 × 0.99⌉ 位。长帧严格超过 ${slowMs} ms。耗时均以毫秒计。</p>
${production(results,true)}
<h2>新版实例上传与阴影提交</h2>
${table(['场次','帧数','连续变更段 / 帧','上传次数 / 帧','变更 KiB / 帧','上传 KiB / 帧','主画面绘制 / 绑定','阴影绘制 / 绑定'],
  streams.map(s=>[s.id,s.frames,...[s.spans,s.uploads,s.dirty/1024,s.bytes/1024].map(v=>(v/s.frames).toFixed(1)),
    s.mainDraws+' / '+s.mainBinds,s.shadowDraws+' / '+s.shadowBinds]))}
<p>只计新版的完整 500 帧区间，排除跨越预热的首段。合并相邻的变更段时会连同中间少量未变化的数据一起上传。相邻同材质绘制可共用一次着色器绑定。表中为新版内部计数，原插件未插入计数器。</p>
<h2>固定镜头对照</h2>
<p>左右独立切换场次，点击查看原图。全景和三个近景均在计时结束后拍摄，机器动作相位可能不同。</p>
<div class="pair">${panel('millxlive','左侧')}${panel('millxpyrion','右侧')}</div>
<h2>各场表现</h2>${perf(metrics,false)}
<p>绘制 CPU 仅计锻造台主画面与阴影调用。GPU 每 7 帧尝试抽样，区间包含等待。服务器刻耗时包含投料脚本。</p>
<h2>产量与可见范围</h2>${production(metrics,false)}
<p>产量为采样前后计数差。视图数取两次审计的范围，均须达到 ${minVisuals}。draws 和 shadows 分别为逐帧主画面、阴影调用范围，均须大于零。组间均值或范围端点相差超过较小值的 ${warningPct}% 时提示核对。</p>
${table(['场次','实际后端','插件文件','视图数（前 → 后）','主画面 / 阴影（前 → 后）'],
  details.map(d=>[d.id,d.backend,escape(d.plugin),d.before.visuals+' → '+d.after.visuals,d.before.passes+' → '+d.after.passes]))}
<p>已核对 Iris、Sodium、光影包和配置的 SHA-256，同组插件文件指纹一致。详细指纹与两次审计记录见 JSON。</p>
<script>
for (const panel of document.querySelectorAll('article')) {
  const select=panel.querySelector('select');
  function update() {
    for(const link of panel.querySelectorAll('a[data-view]')) {
      const src='../../'+select.value+'/captures/'+link.dataset.view+'.png';
      const img=link.querySelector('img');
      link.href=img.src=src;
      img.alt=select.value+' '+link.querySelector('small').textContent;
    }
  }
  select.addEventListener('change',update);
  update();
}
</script></body></html>`;
}

function main(ids) {
  const data = report(ids);
  const dest = directory(data.details.filter(d=>d.group==='millxpyrion').at(-1).id);
  const page = html(data);
  fs.writeFileSync(path.join(dest,'works.json'),JSON.stringify(data,null,2)+'\n');
  fs.writeFileSync(path.join(dest,'works.html'),page);
  for(const message of data.warnings) console.warn('警告 · '+message);
  console.table(data.results,['id','runs','n','fps','ms','p99','mspt','gpu','slow','slowPct','plates','sheets']);
  console.log(path.join(dest,'works.html'),path.join(dest,'works.json'));
}

if (require.main===module) {
  try { main(process.argv.slice(2)); }
  catch (error) { console.error('报告生成失败 · '+error.message); process.exitCode=1; }
}
