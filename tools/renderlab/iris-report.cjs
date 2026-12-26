// node tools/renderlab/iris-report.cjs milllive21 millfallback21 millpyrion21 [millboth21 ...]
'use strict';
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const {createHash} = require('node:crypto');

const groups = {
  milllive:     {label:'原插件',   backend:'irisflw:iris_instancing', visuals:840, color:'#8cbaff'},
  millfallback: {label:'无插件',   backend:'flywheel:off',             visuals:0,   color:'#ffb876'},
  millpyrion:   {label:'Pyrion', backend:'pyrion:iris_instancing',  visuals:840, color:'#57dec3'},
  millboth:     {label:'双插件',   backend:'irisflw:iris_instancing', visuals:840, color:'#c5aaff'}
};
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
  const {backend,visuals} = groups[group];
  const expected = {backend,visuals,pack:true,quality:'ULTRA',tables:120,presses:120,passes:'120/120'};
  for (const [key,value] of Object.entries(expected)) {
    assert(fields[key]===String(value),stage+' '+key+' 应为 '+value+'，实际为 '+(fields[key]??'缺失'));
  }
  for (const key of ['plates','sheets']) {
    assert(/^\d+$/.test(fields[key]) && Number.isSafeInteger(+fields[key]),stage+' 缺少有效产量 '+key);
  }
  return {backend:fields.backend, visuals:+fields.visuals, passes:fields.passes,
    tables:+fields.tables, presses:+fields.presses, plates:+fields.plates, sheets:+fields.sheets};
}

function loadRun(id) {
  const group = groupOf(id);
  assert(read(id,'DONE.txt')==='complete','场次未完成');
  const [renderer,...lines] = read(id,'mill.txt').split(/\r?\n/);
  assert(renderer && lines.length===2,'mill.txt 应含显卡及两次采样状态');
  const before = snapshot(lines[0],group,'采样前');
  const after = snapshot(lines[1],group,'采样后');
  const plates = after.plates-before.plates, sheets = after.sheets-before.sheets;
  assert(plates>0 && sheets>0,'两条产线都应持续产出，钢板增量 '+plates+'，铁板增量 '+sheets);

  const frames = csv(id,'frames.csv','frame,mode,tick,frame_ns,main_ns,shadow_ns,draws,shadows');
  frames.forEach((f,i)=>{
    assert(f.frame===i && f.frame_ns>0 && f.main_ns>=0 && f.shadow_ns>=0,'第 '+i+' 帧序号或耗时异常');
    assert(f.draws===120 && f.shadows===120,'第 '+i+' 帧主画面/阴影应为 120/120，实际为 '+f.draws+'/'+f.shadows);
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
  assert(hasImage('mill.png'),'缺少全景 mill.png');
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
  assert(iris.length===1 && sodium.length===1 && compat.length===Number(['milllive','millboth'].includes(group)) &&
         pyrion.length===Number(['millpyrion','millboth'].includes(group)) &&
         jarNames.length===2+compat.length+pyrion.length,'隔离组模组文件不符');
  const pack=read(id,'../config/iris.properties').match(/^shaderPack=([^\r\n]+)/m)?.[1];
  assert(pack && /^[\w.-]+\.zip$/.test(pack),'光影包名异常');
  const inputs=Object.fromEntries([...jarNames.map(f=>'mods/'+f),'shaderpacks/'+pack,'shaderpacks/'+pack+'.txt'].map(f=>[f,hash(f)]));
  const reload=hasImage('reload.png')?snapshot(read(id,'reload.txt'),group,'重载后'):null;
  const details = {id,group,renderer,before,after,inputs,pack,reload,backend:after.backend,visuals:after.visuals,
    tables:after.tables,presses:after.presses,plates,sheets,ticks:ticks.length,mspt:ms(mean(ticks)),p99tick:p99(ticks),
    mill:url(id,'mill.png'), close:hasImage('close.png')?url(id,'close.png'):null};
  return {id,group,frames,gpu,ticks,details};
}

// Pool raw samples so unequal run lengths and percentile tails retain their weight.
function summary(id,runs) {
  const frames = runs.flatMap(r=>r.frames), times = frames.map(f=>f.frame_ns);
  const gpu = runs.flatMap(r=>r.gpu.map(g=>g.end)), ticks = runs.flatMap(r=>r.ticks);
  const slow = times.filter(ns=>ns>1e9/60).length;
  return {id,group:runs[0].group,mode:'FULL',runs:runs.length,n:times.length,seconds:+(sum(times)/1e9).toFixed(3),
    fps:+(1e9/mean(times)).toFixed(1),ms:ms(mean(times)),p99:p99(times),max:ms(times.reduce((a,b)=>Math.max(a,b))),
    slow,slowPct:+(100*slow/times.length).toFixed(2),cpu:ms(mean(frames.map(f=>f.main_ns+f.shadow_ns))),
    gpu:ms(mean(gpu)),samples:gpu.length,mspt:ms(mean(ticks)),p99tick:p99(ticks),
    plates:sum(runs.map(r=>r.details.plates)),sheets:sum(runs.map(r=>r.details.sheets))};
}

function report(ids) {
  assert(ids.length && ids.every(id=>/^mill(live|fallback|pyrion|both)\d+$/.test(id)),
    '用法 node tools/renderlab/iris-report.cjs milllive21 millfallback21 millpyrion21 [millboth21 ...]');
  assert(new Set(ids).size===ids.length,'同一场次不能重复计入，请传入不同编号');
  for (const key of ['milllive','millfallback','millpyrion']) {
    assert(ids.some(id=>groupOf(id)===key),'缺少必测组 '+key+'NN');
  }
  const runs = ids.map(id=>{
    try { return loadRun(id); }
    catch (error) { throw new Error(id+' · '+error.message); }
  });
  const results = [];
  const observed=new Map();
  for (const {details} of runs) for(const [file,digest] of Object.entries(details.inputs)){
    const slot=file.startsWith('shaderpacks/')?path.extname(file):path.basename(file).split(/-\d/)[0];
    if(observed.has(slot)) assert.equal(observed.get(slot),digest,'对照组文件不一致 '+file);
    observed.set(slot,digest);
  }
  for (const key of Object.keys(groups)) {
    const subset = runs.filter(r=>r.group===key);
    if (subset.length) results.push(summary(key,subset));
  }
  return {results,metrics:runs.map(r=>summary(r.id,[r])),details:runs.map(r=>r.details)};
}

const escape = s => s.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;');
function table(headers,rows) {
  return '<div class="scroll"><table><thead><tr><th>'+headers.join('</th><th>')+'</th></tr></thead><tbody>'+
    rows.map(r=>'<tr><td>'+r.join('</td><td>')+'</td></tr>').join('')+'</tbody></table></div>';
}

function html({results,metrics,details}) {
  const tag = key => `<b style="color:${groups[key].color}">${groups[key].label}</b>`;
  function chart(key,title,tip,unit='') {
    const max = key==='slowPct'?100:Math.max(...results.map(r=>r[key]),.001);
    return `<section><h3>${title}<small>${tip}</small></h3>${results.map(r=>
      `<div class="bar">${tag(r.group)}<div class="track"><div style="width:${100*r[key]/max}%;background:${groups[r.group].color}"></div></div>
      <strong>${r[key]}${unit}</strong></div>`).join('')}</section>`;
  }
  function perf(rows,pooled) {
    return table([pooled?'分组':'场次',pooled?'场数':'分组','帧数','时长 (s)','平均 FPS','平均帧','P99','最长帧','长帧数','占比','绘制 CPU','帧内 GPU','平均 MSPT','刻 P99'],
      rows.map(r=>[pooled?tag(r.group):r.id,pooled?r.runs:tag(r.group),r.n,r.seconds,r.fps,r.ms,r.p99,r.max,r.slow,r.slowPct+'%',r.cpu,r.gpu,r.mspt,r.p99tick]));
  }
  const hasClose = details.some(d=>d.close);
  const last = group => details.filter(d=>d.group===group).at(-1);
  function panel(group,side) {
    const initial = last(group);
    const options = details.map(d=>`<option value="${d.id}" data-mill="${d.mill}" data-close="${d.close||''}" ${d===initial?'selected':''}>${groups[d.group].label} · ${d.id}</option>`);
    return `<article><select aria-label="${side}场次">${options.join('')}</select>
      <a href="${initial.mill}" target="_blank"><img src="${initial.mill}" alt="${initial.id} 全景"></a>
      ${hasClose?`<a ${initial.close?'href="'+initial.close+'" target="_blank"':''}><img alt="${initial.id} 近景" ${initial.close?'src="'+initial.close+'"':'hidden'}><span ${initial.close?'hidden':''}>该场次未采集近景</span></a>`:''}</article>`;
  }
  const devices = [...new Set(details.map(d=>d.renderer))];
  return `<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>混合工坊 · Iris 光影后端对照</title>
<style>
*{box-sizing:border-box}body{margin:0 auto;padding:36px 4% 60px;max-width:1480px;background:#10171d;color:#edf4fa;font:15px/1.65 system-ui,"Microsoft YaHei",sans-serif;font-variant-numeric:tabular-nums}
header,h3{display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap}header{color:#57dec3;letter-spacing:.08em;border-bottom:1px solid #344551;padding-bottom:14px}
h1{font-size:clamp(26px,4vw,42px);margin:25px 0 0}h2{margin:36px 0 12px}h3{margin:0 0 18px}p,small,th{color:#adbfcd;font-weight:400}p{margin:8px 0 18px}a{color:#96d5ff;text-underline-offset:4px}
.charts,.pair{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:16px}.pair{grid-template-columns:repeat(2,minmax(0,1fr))}
section,select{background:#19252f;border-radius:10px;padding:20px;border:1px solid #30414e}
.bar{display:grid;grid-template-columns:4.4em 1fr 5em;gap:8px;align-items:center;margin:10px 0}.track,.track div{border-radius:5px;height:10px}.track{background:#31404c}strong{text-align:right}
.scroll{overflow:auto}table{white-space:nowrap;width:100%;border-collapse:collapse;font-size:14px}td,th{text-align:right;padding:10px;border-bottom:1px solid #30414e}td:first-child,th:first-child{text-align:left;padding-left:0}tbody tr:hover{background:#19252f}
select{width:100%;color:inherit;font:inherit;padding:9px 12px;cursor:pointer}article a{display:block;margin-top:10px}img,article span{width:100%;aspect-ratio:16/9;border-radius:6px;vertical-align:top}article span:not([hidden]){display:grid;place-items:center;background:#19252f;color:#adbfcd}
@media(max-width:980px){.charts{grid-template-columns:1fr}}@media(max-width:600px){.pair{grid-template-columns:1fr}}
</style></head><body>
<header><b>PYRION　/　混合工坊</b><a href="iris.json" download>下载 JSON</a></header>
<h1>Iris 光影后端对照</h1>
<p>${results.length} 组 · ${metrics.length} 场 · 1920 × 1080 · ULTRA · 120 台锻造台与 120 台冲压机<br>${devices.length>1?'检测到不同渲染设备，跨设备数据请分开解读。':''}${devices.map(escape).join(' / ')}</p>
<div class="charts">${chart('fps','平均 FPS','越高越好')}${chart('p99','P99 帧耗时','毫秒，越低越好')}${chart('slowPct','长帧占比','超过 16.67 ms','%')}</div>
<h2>分组汇总</h2>${perf(results,true)}
<p>同组汇总全部采样帧，平均 FPS 为总帧数除以总时长。P99 取耗时升序第 ⌈帧数 × 0.99⌉ 位。长帧超过 1/60 秒。耗时以毫秒计，保留全部慢帧。</p>
<h2>固定镜头对照</h2>
<p>${escape(details[0].pack)} · 已核对光影包、配置和相同依赖的 SHA-256，指纹见 JSON。Pyrion 使用 Create 自带的 Flywheel，着色器适配基于原插件 MIT 源码。</p>
<p>左右可独立选择场次，点击图片打开原图。${hasClose?'上方为全景，下方为计时结束后的机器近景。':'本批次仅有全景。'}各场机器动作相位可能不同。</p>
<div class="pair">${panel('milllive','左侧')}${panel('millpyrion','右侧')}</div>
<p>${details.filter(d=>d.reload).map(d=>'<a href="'+url(d.id,'reload.png')+'">'+d.id+' 资源重载后全景</a> · '+d.reload.visuals+' 个方块实体视图').join('　')}</p>
<h2>各场表现</h2>${perf(metrics,false)}
<p>绘制 CPU 仅计锻造台原生绘制的主画面与阴影调用。GPU 每 7 帧抽样，区间包含等待。服务器刻耗时包含投料脚本。</p>
<h2>后端与产出核验</h2>
${table(['场次记录','分组','实际后端','视图数','每帧主画面 / 阴影','钢板增量','铁板增量','服务器刻','GPU 样本'],
  details.map((d,i)=>[`<a href="${url(d.id,'mill.txt')}">${d.id}</a>`,tag(d.group),d.backend,d.visuals,d.after.passes,d.plates,d.sheets,d.ticks,metrics[i].samples]))}
<p>采样前后均检查光影、画质、后端、视图数和设备数，逐帧核对主画面与阴影调用次数。产出为采样前后计数差。${last('millboth')?'双插件场次均选中原插件后端。':'本批次未测试双插件共存。'}</p>
<script>
for (const panel of document.querySelectorAll('article')) {
  const select = panel.querySelector('select');
  function update() {
    const option = select.selectedOptions[0];
    panel.querySelectorAll('a').forEach((link,i)=>{
      const src = i ? option.dataset.close : option.dataset.mill;
      const img = link.querySelector('img');
      img.hidden = !src;
      img.alt = option.value + (i?' 近景':' 全景');
      if (i) link.querySelector('span').hidden = !!src;
      if (src) { link.href = img.src = src; link.target = '_blank'; }
      else { link.removeAttribute('href'); img.removeAttribute('src'); }
    });
  }
  select.addEventListener('change',update);
  update();
}
</script></body></html>`;
}

function main(ids) {
  const data = report(ids);
  const dest = directory(data.details.filter(d=>d.group==='millpyrion').at(-1).id);
  const page = html(data);
  fs.writeFileSync(path.join(dest,'iris.json'),JSON.stringify(data,null,2)+'\n');
  fs.writeFileSync(path.join(dest,'iris.html'),page);
  console.table(data.results,['id','runs','n','fps','p99','slow','slowPct','plates','sheets']);
  console.log(path.join(dest,'iris.html'),path.join(dest,'iris.json'));
}

if (require.main===module) {
  try { main(process.argv.slice(2)); }
  catch (error) { console.error('报告生成失败 · '+error.message); process.exitCode=1; }
}
