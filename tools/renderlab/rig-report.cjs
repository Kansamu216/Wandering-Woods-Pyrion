// Compare opposite-order shader trials. Reject incomplete frames, unpaired modes and bad legs.
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const {createHash} = require('node:crypto');
const root = path.resolve(__dirname,'../../build/renderlab');
const ids = process.argv.slice(2);
assert(ids.length && new Set(ids).size===ids.length && ids.every(id=>/^rig\d+$/.test(id)));
const labels = {original:'原合批',baked:'预烘焙合批',flat:'普通实例化',tree:'双腿关节树'};
const moves = {FLASH:'快斩',VAULT:'跳砸',SKIM:'上挑'};
const all = [], passes = [], probes = {};
let files;
function stats(rows) {
    const ns = rows.map(r=>r.ns).sort((a,b)=>a-b);
    const seconds = ns.reduce((a,b)=>a+b,0)/1e9;
    return {frames:ns.length,seconds,fps:ns.length/seconds,
        p99:ns[Math.ceil(.99*ns.length)-1]/1e6,max:ns.at(-1)/1e6,
        over16ms:ns.filter(t=>t>16e6).length};
}
for (const id of ids) {
    const dir = path.join(root,id,'captures');
    const read = f=>fs.readFileSync(path.join(dir,f),'utf8').trim();
    assert.equal(read('DONE.txt'),'complete');
    assert.match(read('../config/pyrion-client.toml'),/renderQuality\s*=\s*"ULTRA"/);
    assert.match(read('../config/iris.properties'),/^shaderPack=ComplementaryReimagined_r5\.10\.1\.zip$/m);
    assert.match(read('../shaderpacks/ComplementaryReimagined_r5.10.1.zip.txt'),/^ENTITY_SHADOW=2$/m);
    const hashes = {};
    for(const folder of ['mods','shaderpacks']) {
        const base = path.join(root,id,folder);
        for (const f of fs.readdirSync(base).filter(f=>/\.(jar|zip)$/.test(f)))
            hashes[f] = createHash('sha256').update(fs.readFileSync(path.join(base,f))).digest('hex');
    }
    files ??= hashes;
    assert.deepEqual(hashes,files);
    const rows = read('rig.csv').split(/\r?\n/).slice(1).map(line=>{
        const [pass,mode,ns,tick] = line.split(',');
        assert(Object.hasOwn(labels,mode) && Number.isSafeInteger(+ns) && +ns>0 && Number.isInteger(+tick));
        return {pass:+pass,mode,ns:+ns,tick:+tick};
    });
    const byPass = Object.groupBy(rows,r=>r.pass);
    assert.equal(Object.keys(byPass).length,8);
    const order = Object.keys(byPass).map(i=>byPass[i][0].mode);
    assert.equal(new Set(order.slice(0,4)).size,4);
    assert.deepEqual(order,order.toReversed());
    for(let i=0;i<8;i++) {
        const batch = byPass[i];
        assert(batch.every(r=>r.mode===order[i]));
        assert(batch.at(-1).tick-batch[0].tick>=234);
        passes.push({id,pass:i,mode:order[i],...stats(batch)});
    }
    all.push(...rows);
    probes[id] = {};
    for(const mode of Object.keys(labels)) {
        const instanced = mode==='tree'||mode==='flat';
        for(const move of Object.keys(moves)) for (const delta of [-5,0,4]) {
            const stem = [mode,move,delta].join('_');
            const txt = read(stem+'.txt');
            assert(txt.includes('|move='+move+'|') && txt.includes('|hitDelta='+delta+'|phase=2|'));
            assert(txt.includes('|flw='+Number(instanced)+'|field=0|stamp='+Number(move==='VAULT')));
            const png = fs.readFileSync(path.join(dir,stem+'.png'));
            assert.equal(png.readUInt32BE(16),1920);
            assert.equal(png.readUInt32BE(20),1080);
        }
        if (!instanced) continue;
        const metrics = Object.fromEntries([...read(mode+'.txt').matchAll(/\b(\w+)=([\d.E+-]+)(?=\s|$)/g)]
            .map(([,k,v])=>[k,Number(v)]));
        const {sampled,dirty,spans,legs,vertices,matrix,position,normal} = metrics;
        assert(sampled>0 && dirty>=spans && spans>0);
        probes[id][mode] = {sampled,dirty,spans,perSample:dirty/sampled,ranges:spans/sampled};
        if (mode==='tree') {
            assert(legs===2*sampled && vertices>0 && matrix<1e-4 && normal<1e-4 && position<1e-4);
            Object.assign(probes[id][mode],{legs,vertices,matrix,position,normal});
        }
    }
}
const totals = Object.fromEntries(Object.entries(Object.groupBy(all,r=>r.mode)).map(([mode,rows])=>[mode,stats(rows)]));
console.table(passes);
console.table(totals);
const dest = path.join(root,ids.at(-1));
fs.writeFileSync(path.join(dest,'rig-stats.json'), JSON.stringify({ids,files,passes,totals,probes},null,2)+'\n');
const select = (key,title,items,initial)=>'<label>'+title+' <select id="'+key+'">'+Object.entries(items)
    .map(([k,name])=>'<option value="'+k+'"'+(k===initial?' selected':'')+'>'+name+'</option>').join('')+'</select></label>';
const html = `<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>锻造傀儡 · 光影实测</title><style>
*{box-sizing:border-box}body{margin:0 auto;max-width:1280px;background:#111717;color:#eee9df;font:16px/1.6 system-ui;padding:3vw}
h1,h2{margin:.3em 0}small,a{color:#ffbf83}p,summary,label{color:#bec9c9}details,section{margin:24px 0}
table{width:100%;font-variant-numeric:tabular-nums;border-collapse:collapse}td,th{text-align:right;padding:8px;border-bottom:1px solid #344040}td:first-child,th:first-child{text-align:left}
label{display:inline-block;margin:6px 10px 6px 0}select{background:#223132;border:1px solid #455;color:#fff;border-radius:6px;font:inherit;padding:4px}
main{display:grid;grid-template-columns:1fr 1fr;gap:12px}figure{margin:0;min-width:0}figure a{display:block;overflow:hidden}img{width:100%;display:block}main.closeup img{transform:scale(1.65);transform-origin:56% 59%}
section{overflow:auto}summary{cursor:pointer} @media(max-width:700px){main{grid-template-columns:1fr}table{font-size:13px}}
</style><small>PYRION　/　RENDERLAB　·　1920 × 1080　·　ULTRA</small>
<h1>锻造傀儡的腿部与光影</h1>
<p>同一招式、同一游戏刻。帧内插值与光影历史可能不同。点图可查看完整截图。</p>
${select('run','场次',Object.fromEntries(ids.map(id=>[id,id])),ids.at(-1))}
${select('move','动作',moves,'FLASH')}
${select('beat','时刻',{'-5':'命中前 5 刻',0:'命中',4:'命中后 4 刻'},'4')}
<label><input id="zoom" type="checkbox" checked> 放大角色</label>
<main id="gallery">${['original','tree'].map((mode,i)=>'<figure>'+select('side'+i,i?'右图':'左图',labels,mode)+'<a target="_blank" rel="noopener"><img></a></figure>').join('')}</main>
<section><h2>整场帧时间</h2>
<table><tr><th>绘制方式</th><th>FPS</th><th>P99 毫秒</th><th>最长毫秒</th><th>超过 16 ms</th><th>各轮 FPS</th></tr>
${Object.entries(labels).map(([key,name])=>{
 const s=totals[key];
 return '<tr><td>'+name+'</td><td>'+s.fps.toFixed(1)+'</td><td>'+s.p99.toFixed(3)+'</td><td>'+s.max.toFixed(2)+'</td><td>'+s.over16ms+'</td><td>'+passes.filter(p=>p.mode===key).map(p=>p.fps.toFixed(1)).join(' / ')+'</td></tr>';
}).join('')}</table></section>
<p>Complementary Reimagined r5.10.1，实体阴影开启。每轮连续两个动作循环，按总帧数除以总用时汇总。保留慢帧，截图和关节校验安排在计时前。帧时间包含 CPU 和 GPU 的综合影响。</p>
<details open><summary>关节与实例更新</summary>
${ids.map(id=>{
 const {tree,flat}=probes[id];
 const counts=s=>s.perSample.toFixed(2)+' 个实例 / '+s.ranges.toFixed(2)+' 段';
 return '<p>'+id+'　'+tree.legs+' 次单腿姿态，最大矩阵误差 '+tree.matrix.toExponential(2)+'，校验 '+tree.vertices.toLocaleString('en-US')+' 个顶点。<br>关节树每个采样帧标记 '+counts(tree)+'，普通实例化标记 '+counts(flat)+'。</p>';
}).join('')}
<p>标记来自实例缓冲更新前的变化位。实际上传字节数与 GPU 耗时需要单独测量。</p></details>
<a href="rig-stats.json">原始统计</a>
<script>
const byId=id=>document.getElementById(id);
function refresh(){
 byId('gallery').classList.toggle('closeup',byId('zoom').checked);
 document.querySelectorAll('figure').forEach((f,i)=>{
  const stem=[byId('side'+i).value,byId('move').value,byId('beat').value].join('_');
  const src='../'+byId('run').value+'/captures/'+stem+'.png';
  f.querySelector('a').href=src;
  f.querySelector('img').src=src;
  f.querySelector('img').alt=stem;
 });
}
document.addEventListener('change',refresh); refresh();
</script></html>`;
fs.writeFileSync(path.join(dest,'rig.html'),html);

