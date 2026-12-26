'use strict';
const fs=require('node:fs'), p=require('node:path'), crypto=require('node:crypto');
const {strict:ok}=require('node:assert');
const root=p.resolve(__dirname,'../../build/renderlab');
const read=file=>fs.readFileSync(file,'utf8').trim();
const hash=file=>crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex');
const sum=a=>a.reduce((x,y)=>x+y,0), mean=a=>sum(a)/a.length;
const mib=n=>n<0?null:n/1048576;
const fixed=(x,n=1)=>x==null?'—':x.toFixed(n);
const pct=(a,b)=>100*(b/a-1);
const zones={wide:'全景',travel:'进出车间',models:'工坊近景',moving:'旋转结构',belts:'输送带',steam:'蒸汽机'};
const views={assembly:'装配台',filter:'冷凝器和储罐',right:'水轮与轴系',east:'普通帆毂',end:'精密帆毂',left:'窑炉和炼钢炉',mixer:'机械酿造锅',west:'砧、研究台、酿造和瓶架',middle:'锻造台',moving:'旋转结构',belts:'输送带',steam:'蒸汽机',wide:'全景'};
function csv(file){
    const [header,...rows]=read(file).split(/\r?\n/);
    const fields=header.split(',');
    return rows.map(row=>{
        const values=row.split(',');
        ok.equal(values.length,fields.length);
        return Object.fromEntries(fields.map((key,i)=>[key,key==='zone'?values[i]:+values[i]]));
    });
}
function metrics(rows) {
    const ms=rows.map(r=>r.frame_ns/1e6).sort((a,b)=>a-b);
    const q=f=>ms[Math.ceil(f*ms.length)-1];
    return {frames:ms.length,seconds:sum(ms)/1000,fps:1000/mean(ms),p50:q(.5),p95:q(.95),p99:q(.99),p999:q(.999),worst:q(1),
        slow16:ms.filter(t=>t>1000/60).length,slow33:ms.filter(t=>t>1000/30).length,main:mean(rows.map(x=>x.main)),shadow:mean(rows.map(x=>x.shadow)),
        shadowFrames:rows.filter(r=>r.shadow>0).length};
}
function run(name){
    const dir=p.join(root,name), cap=p.join(dir,'captures');
    ok(fs.existsSync(p.join(cap,'DONE.txt')),name+' incomplete');
    const audit=read(p.join(cap,'mill.txt')).split(/\r?\n/);
    const own=name.startsWith('millxwalk');
    const log=read(dir+'.log');
    const config=Object.fromEntries(['options.txt','config/iris.properties','config/pyrion-client.toml'].map(file=>[file,read(p.join(dir,file)).split(/\r?\n/).filter(line=>/^(shaderPack|enableShaders|maxShadowRenderDistance|renderQuality|renderDistance|simulationDistance|enableVsync|maxFps|fov:)/.test(line)).sort()]));
    for(const s of audit.slice(1)){
        for(const part of ['tables=504, presses=504','drives=23/23','steam=12','belts=24','moving=6','filter=true','quality=ULTRA','backend='+(own?'pyrion':'irisflw')+':iris_instancing']) ok(s.includes(part),name+' missing '+part);
    }
    const pack=read(p.join(dir,'config/iris.properties')).match(/^shaderPack=(.+)$/m)[1];
    ok(log.includes('Using shaderpack: '+pack),name+' pack not active');
    const zip=p.join(dir,'shaderpacks',pack);
    const jars=Object.fromEntries(fs.readdirSync(p.join(dir,'mods')).filter(f=>f.endsWith('.jar')).map(f=>[f,hash(p.join(dir,'mods',f))]));
    ok(Object.keys(jars).some(f=>f.startsWith('pyrion-kinetics'))===own);
    ok(Object.keys(jars).some(f=>f.startsWith('iris-flywheel-compat'))!==own);
    const imageHashes={};
    for (const id in views) {
        const file=p.join(cap,id+'.png'), data=fs.readFileSync(file);
        ok(data.readUInt32BE(16)===1920 && data.readUInt32BE(20)===1080);
        imageHashes[id]=hash(file);
    }
    const frames=csv(p.join(cap,'tour.csv')),memory=csv(p.join(cap,'memory.csv')),engine=csv(p.join(cap,'engine.csv'));
    ok.equal(sum(frames.map(f=>f.frame_ns)),frames.at(-1).elapsed_ns);
    const laps=+read(p.join(dir,'laps.txt'));
    const lap=Array.from({length:laps},()=>[]);
    for(const f of frames) lap[Math.min(laps-1,Math.floor((f.elapsed_ns-f.frame_ns)/42e9))].push(f);
    ok(Math.abs(frames.at(-1).elapsed_ns/1e9-laps*42)<.5);
    ok.equal(memory.length,engine.length);
    const first=lap[0];
    const perZone=Object.fromEntries(Object.keys(zones).map(z=>[z,metrics(first.filter(f=>f.zone===z))]));
    const inputs=log.split(/\r?\n/).filter(line=>line.includes('[ANIMATION] tick='));
    const warnings=log.split(/\r?\n/).filter(line=>line.includes('/ERROR]')).map(s=>s.slice(0,260));
    const pass=log.split(/\r?\n/).filter(line=>line.includes('Pyrion 500 frames')).map(line=>Object.fromEntries([...line.matchAll(/(\w+)=(\d+)/g)].map(m=>[m[1],+m[2]])));
    return {name,own,pack,config,zip:hash(zip),zipConfig:fs.existsSync(zip+'.txt')?read(zip+'.txt').split(/\r?\n/).filter(line=>!line.startsWith('#')).sort():[],jars,imageHashes,
        audit,production:[inputs[0],inputs.at(-1)],warnings,pass,first:metrics(first),perZone,laps:lap.map(metrics),all:metrics(frames),
        memory,engine,saved:own?engine.at(-1).savedSectionBytes-engine[0].savedSectionBytes:null};
}
function pair(id) {
    const a=run('millxref'+id),b=run('millxwalk'+id);
    ok.equal(a.zip,b.zip);ok.deepEqual(a.zipConfig,b.zipConfig);ok.deepEqual(a.config,b.config);
    for (const k in a.jars) if(!k.startsWith('iris-flywheel-compat')) ok.equal(a.jars[k],b.jars[k]);
    console.log(id,a.pack,...[a,b].map(r=>[fixed(r.first.fps),fixed(r.first.p99,2),r.first.slow16,fixed(r.perZone.models.fps),fixed(r.perZone.models.p99,2),fixed(r.first.shadow),r.warnings.length].join(' / ')));
    return {a,b,gain:pct(a.first.fps,b.first.fps)};
}
const pairs=process.argv.slice(2).map(id=>{ok(/^\d+$/.test(id));return pair(id)});
ok(pairs.length>0);
const out=p.join(root,'factory-tour');
fs.mkdirSync(out,{recursive:true});
fs.writeFileSync(p.join(out,'stats.json'),JSON.stringify(pairs,null,2));

for (const {a,b} of pairs) {
    ok.deepEqual(a.jars,pairs[0].a.jars);
    ok.deepEqual(b.jars,pairs[0].b.jars);
    for (const r of [a,b]) {
        ok.equal(r.audit.length,3);
        ok(r.first.frames>0 && r.first.main>0);
        ok(r.first.shadowFrames>0,r.name+" block shadows missing");
        ok.equal(r.audit[0],pairs[0].a.audit[0]);
    }
}
function table(head,body) {
    return '<div class="scroll"><table><thead><tr>'+head.map(h=>'<th>'+h+'</th>').join('')+'</tr></thead><tbody>'+
        body.map(row=>'<tr>'+row.map(c=>'<td>'+c+'</td>').join('')+'</tr>').join('')+'</tbody></table></div>';
}
function row(a,b,k,n=1) {return fixed(a[k],n)+' → <strong>'+fixed(b[k],n)+'</strong>'}
const title=r=>r.pack.replace('.zip','')+' · '+r.name.match(/\d+$/)[0];
const summary=table(['光影包','平均 FPS','变化','近景 FPS','P99 毫秒','>16.7 ms 帧','>33.3 ms 帧'],pairs.map(({a,b,gain})=>
    [title(b),row(a.first,b.first,'fps'),(gain>0?'+':'')+fixed(gain)+'%',row(a.perZone.models,b.perZone.models,'fps'),
        row(a.first,b.first,'p99',2),row(a.first,b.first,'slow16',0),row(a.first,b.first,'slow33',0)]));
const rate=table(['光影包','近景 P99 ms','阴影回调覆盖率','最差帧 ms','>16.7 ms 占比','>33.3 ms 占比'],pairs.map(({a,b})=>{
    const rate=(k,n)=>[a,b].map(x=>fixed(100*x.first[k]/x.first.frames,n)+'%').join(' → ');
    return [title(b),row(a.perZone.models,b.perZone.models,'p99',2),rate('shadowFrames',1),row(a.first,b.first,'worst',1),rate('slow16',2),rate('slow33',2)];
}));
const detail=pairs.map(({a,b})=>'<details><summary>'+title(b)+'</summary>'+
    table(['区段','平均 FPS','P95 毫秒','P99 毫秒','最慢帧 ms','主画面次数/帧','阴影次数/帧'],
    Object.entries(zones).map(([k,z])=>[z,...['fps','p95','p99','worst','main','shadow'].map(c=>row(a.perZone[k],b.perZone[k],c,2))]))+
    '<p>稀疏光照上传在 '+fixed(b.all.seconds,0)+' 秒中少传 '+fixed(mib(b.saved),2)+' MiB，按相同光照缓存全量上传计算。阴影计数来自锻台渲染回调，反映该阶段是否运行，不能单独证明每个投影的正确性。</p>'+
    '<p>'+[a,b].map(r=>'<a href="../'+r.name+'/captures/mill.txt">'+r.name+' · 核验记录</a>　<a href="../'+r.name+'/captures/tour.csv">逐帧</a>　<a href="../'+r.name+'/captures/memory.csv">内存</a>　<a href="../'+r.name+'/captures/engine.csv">引擎</a>').join('<br>')+'</p></details>').join('');
const esc=s=>s.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;');
function curve(rows,k) {
    const points=rows.filter(r=>r[k]>=0);
    if(!points.length) return '无样本';
    const lo=Math.min(...points.map(r=>r[k])),hi=Math.max(...points.map(r=>r[k]));
    return '<svg viewBox="0 0 240 42" width="240" height="42"><title>'+fixed(mib(lo),2)+' 至 '+fixed(mib(hi),2)+' MiB</title><polyline fill="none" stroke="#0d7878" stroke-width="1.5" points="'+points.map(r=>fixed(238*r.seconds/rows.at(-1).seconds)+','+fixed(40-38*(r[k]-lo)/Math.max(hi-lo,1))).join(' ')+'"/></svg>';
}
function shortMemory(r){
    const points=r.memory.filter(m=>m.seconds<=42.5);
    const delta=key=>points.at(-1)[key]-points[0][key];
    const gc=points.map(m=>m.postGcHeapUsed).filter(x=>x>=0);
    const peak=k=>mib(Math.max(...points.map(m=>m[k])));
    return [title(r),r.own?'Pyrion':'原插件',fixed(peak('rss')),fixed(peak('privateBytes')),fixed(gc.length?mib(mean(gc)):null),fixed(peak('directUsed'),2),fixed(peak('flywheelGpu'),2),delta('gcCount'),delta('gcTimeMs')];
}
const memPairs=table(['光影包','后端','工作集峰值','私有提交峰值','回收后堆均值','直接缓冲峰值','GPU 跟踪峰值','GC 次数','GC 毫秒'],pairs.flatMap(x=>[shortMemory(x.a),shortMemory(x.b)]));
const longest=pairs.map(x=>x.b).sort((a,b)=>b.all.seconds-a.all.seconds)[0];
const mem=longest.memory,first=mem[0],last=mem.at(-1);
const resources={rss:'进程工作集',privateBytes:'进程私有提交',heapUsed:'Java 堆',heapCommitted:'JVM 已提交',postGcHeapUsed:'最近一次自然 GC 后的堆',directUsed:'NIO 直接缓冲',flywheelNative:'Flywheel 跟踪的原生内存',flywheelGpu:'Flywheel 跟踪的 GPU 缓冲',mirrorBytes:'实例镜像容量',card:'全卡显存占用估值'};
const series=mem.map((m,i)=>({...m,mirrorBytes:longest.engine[i].mirrorBytes,card:m.nvxAvailable<0?-1:m.nvxDedicated-m.nvxAvailable}));
const blocks=Object.entries(resources).map(([k,label])=>{
    const recs=series.filter(r=>r[k]>=0);
    if (!recs.length) return [label,'—','—','—','—','—'];
    const norm=arr=>fixed(mib(mean(arr.map(r=>r[k]))),2);
    const len=Math.min(60,Math.floor(recs.length/3));
    return [label,norm(recs.slice(0,len)),norm(recs.slice(-len)),fixed(mib(Math.max(...recs.map(r=>r[k]))),2),fixed(mib(recs.at(-1)[k]),2),curve(series,k)];
});
const memory=table(['MiB','前段均值','末段均值','峰值','结束','各自纵轴范围'],blocks);
const laps=table(['圈次','FPS','P99 ms','最慢帧 ms','>16.7 ms 帧','>33.3 ms 帧'],longest.laps.map((l,i)=>[i+1,fixed(l.fps),fixed(l.p99,2),fixed(l.worst),l.slow16,l.slow33]));
const opts=map=>Object.entries(map).map(([v,n])=>'<option value="'+v+'">'+n+'</option>').join('');
const tabs=pairs.map(({a,b})=>[a.name,b.name]);
const html='<!doctype html><html lang="zh-CN"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Pyrion 工坊巡检</title><style>'+
'body{margin:auto;max-width:1160px;padding:2.6rem 4vw;background:#f6f5ef;color:#1d3238;font:16px/1.65 system-ui,"Microsoft Yahei",sans-serif}h1{font-size:clamp(28px,4.8vw,52px);letter-spacing:-1px;line-height:1.15;margin:14px 0}small,summary,a,strong{color:#006e67}h2{font-size:24px;margin:42px 0 10px}summary,select{cursor:pointer}p{max-width:88ch}small{font-weight:bold;letter-spacing:1px}.scroll{overflow:auto;margin:10px 0 18px}table{font-size:14px;width:100%;border-collapse:collapse;background:#fff}td,th{font-variant-numeric:tabular-nums;white-space:nowrap;text-align:right;border-bottom:1px solid #dce4df;padding:11px 12px}td:first-child,th:first-child{text-align:left}th{background:#183638;color:white}details{border-bottom:1px solid #cad4d2;padding:10px 0}select{color:inherit;font:inherit;border:1px solid #889f98;background:white;border-radius:5px;padding:6px;margin:0 12px 12px 0}#stage{position:relative;overflow:hidden;aspect-ratio:16/9;background:#142829}img{position:absolute;width:100%;inset:0}#cut{position:absolute;inset:0 auto 0 50%;width:2px;background:white}#split{width:100%;accent-color:#087670}label{display:inline-block}a{word-break:break-all}svg{vertical-align:middle}</style></head><body>'+
'<small>PYRION ENGINE　 /　 KINETICS 0.3.0-alpha.4</small><h1>千台工坊移动实测</h1><p>'+esc(longest.audit[0])+' · 1920×1080 · ULTRA · 13 区块 · 68° 视场角 · 关闭垂直同步。每格从 Iris Flywheel Compat 2.4.0 指向 Pyrion，保留 Create 自带的 Flywheel。</p>'+summary+
'<p>每组只取第一圈。每圈 42 秒，12 秒预热，俯视、沿自有工坊近距离横移 15 秒、经过 Create 结构与产线后返回。计时用客户端连续帧间隔。P99 越低，慢帧越短。每组每端一个独立进程。02 至 04 用同一版工坊，05 和 06 合入模型优化后再测，同组两端工坊代码一致。03 与 06 是 Photon 两次试验，后者交换运行顺序。每组差异包含游戏、驱动和后台负载的波动。</p>'+
'<h2>逐机位核对投影</h2><label>光影 <select id="pack">'+opts(pairs.map(x=>title(x.b)))+'</select></label><label>机位 <select id="view">'+opts(views)+'</select></label>'+
'<div id="stage"><img id="old" alt="原插件"><img id="pyrion" alt="Pyrion"><div id="cut"></div></div><input aria-label="划分两张截图" id="split" type="range" min="0" max="100" value="50"><a target="_blank" id="l">左 · 原插件原图</a>　 <a target="_blank" id="r">右 · Pyrion 原图</a>'+
'<p>拖动滑块可看整幅截图。统一游戏时刻 3400，计时结束后另拍，机器运动相位与光影时间采样独立。留意帆、轮、机臂接地处与远景投影，活动件错位需结合相位判断。</p>'+
'<h2>分段帧时间和阴影</h2>'+rate+detail+
'<h2>同一圈内存对比</h2><p>各场首圈的采样值，容量单位 MiB。回收后堆均值按每秒最近一次的回收结果计算，峰值取采样点，不涵盖两次采样间的瞬时分配。</p>'+memPairs+
'<h2>'+longest.pack.replace('.zip','')+' 连续 '+fixed(longest.all.seconds,0)+' 秒</h2><p>全程 '+fixed(longest.all.fps)+' FPS · P99 '+fixed(longest.all.p99,2)+' ms · 自然 GC '+(last.gcCount-first.gcCount)+' 次，累计耗时 '+(last.gcTimeMs-first.gcTimeMs)+' ms。内存约每秒一次，前后各取最多 60 个有效样本。曲线横轴均为全程，纵轴各自缩放，悬停查看上下界。</p>'+memory+
'<p>工作集包括 JVM、原生库与驱动映射。自然 GC 包括年轻代收集，回收后数值不等于完整存活集。Flywheel 仅记录其跟踪的缓冲，镜像容量在 CPU 与 GPU 各一份，口径存在重叠。显存受整机其他进程影响。一次连续测试不能排除慢速泄漏。</p><details open><summary>每圈表现</summary>'+laps+'</details>'+
'<h2>场景与限制</h2><p>504 台锻造台、504 台机械冲压机、12 组蒸汽动力、24 条输送带、6 组转动结构。工坊展示线额外覆盖砧、研究台、酿造、熔炼、高炉、锻造、装备装配、轴系、水轮、双帆、凝结室与储罐。脚本补料、转动曲柄和模拟操作，研究台触发演示书写，水轮由轴反拖，储罐预填部分液体。玩家为第一人称旁观者，移动由墙钟驱动，没有碰撞或自由输入。</p>'+
'<p>Complementary 使用原工坊配置。Photon 开启方块实体阴影。相同光影内两端参数一致，包与模组按 SHA-256 校验。原插件报告缺少 accesstransformer.cfg，已按实际激活后端复核。<a href="stats.json">查看完整样本、版本指纹和错误记录</a></p>'+
'<script>const ids='+JSON.stringify(tabs)+';const get=id=>document.getElementById(id);function show(){const [a,b]=ids[get("pack").value];const url=n=>"../"+n+"/captures/"+get("view").value+".png";get("l").href=get("old").src=url(a);get("r").href=get("pyrion").src=url(b)}function compare(){const v=get("split").value+"%";get("cut").style.left=v;get("pyrion").style.clipPath="inset(0 0 0 "+v+")"}get("pack").onchange=get("view").onchange=show;get("split").oninput=compare;show();compare();</script></body></html>';
fs.writeFileSync(p.join(out,'index.html'),html);
