// Build an offline comparison from completed client runs. No network, remote assets or browser automation.
const fs = require('node:fs');
const path = require('node:path');
const {createHash} = require('node:crypto');
const assert = require('node:assert/strict');
const root = path.resolve(__dirname, '../../build/renderlab');
const ids = process.argv.slice(2);
assert.ok(ids.length >= 2 && ids.every(id => /^(direct|fly|force|native|plain)\d+$/.test(id)));
const pictures = {workshop:'工坊全景'};
for (const [key,name] of Object.entries({VAULT:'跳砸', FLASH:'快斩', SKIM:'上挑'})) {
    for (const [d,t] of [[-5,'前 5 刻'],[0,'命中'],[4,'后 4 刻']]) pictures[key+'_'+d] = name+' · '+t;
}
const stats = {};
let manifest;
const read = (dir, file) => fs.readFileSync(path.join(dir,file),'utf8').trim();
for (const id of ids) {
    const dir = path.join(root,id,'captures');
    const fingerprint = [];
    for (const folder of ['mods','shaderpacks']) {
        const base = path.join(dir,'..',folder);
        for (const name of fs.readdirSync(base).filter(name=>/\.(jar|zip)$/.test(name)).sort()) {
            fingerprint.push([name,createHash('sha256').update(fs.readFileSync(path.join(base,name))).digest('hex')]);
        }
    }
    assert.ok(fingerprint.length>=4);
    manifest ??= fingerprint;
    assert.deepEqual(fingerprint,manifest);
    assert.equal(read(dir,'DONE.txt'),'complete');
    assert.match(read(dir,'workshop.txt'),/^synced=372\|moving=366\|shafts=264\|gearboxes=78\|wheels=18\|cranks=6\|rpm=\+\/-32\|presses=6\|working=6$/);
    assert.match(read(dir,'../config/pyrion-client.toml'),/renderQuality\s*=\s*"ULTRA"/);
    const pack = !/^(native|plain)/.test(id), active = !/^(direct|native)/.test(id);
    if (pack) {
        assert.match(read(dir,'../config/iris.properties'),/^shaderPack=ComplementaryReimagined_r5\.10\.1\.zip$/m);
        assert.match(read(dir,'../shaderpacks/ComplementaryReimagined_r5.10.1.zip.txt'),/^ENTITY_SHADOW=2$/m);
    }
    const audit = read(dir,'VAULT_0.txt');
    const golem = audit.includes('|flw=1');
    if (id.startsWith('force')) assert.ok(golem);
    if (!active) assert.ok(!golem);
    const mode = audit.includes('|stamp=1') ? '像素图集' : audit.includes('|field=1') ? '场着色器' : '几何圆环';
    stats[id] = {pack, active, golem, mode};
    for (const key of Object.keys(pictures)) {
        const img = fs.readFileSync(path.join(dir,key+'.png'));
        assert.equal(img.readUInt32BE(16),1920);
        assert.equal(img.readUInt32BE(20),1080);
        if (key==='workshop') continue;
        const [move,delta] = key.split('_');
        const shot = read(dir,key+'.txt');
        assert.ok(shot.includes('|move='+move+'|') && shot.includes('|hitDelta='+delta+'|phase=2|'));
        assert.equal(shot.includes('|flw=1'),golem);
    }
    for (const scene of ['workshop','boss']) {
        const frames = read(dir,scene+'.csv').split(/\r?\n/).slice(1).map(row=>row.split(','));
        const times = frames.map(([dt,tick,backend,shader,registered,blocks,entities])=>{
            assert.ok(Number.isFinite(+dt) && +dt>0 && Number.isFinite(+tick));
            assert.equal(backend,pack?'irisflw:iris_instancing':'flywheel:indirect');
            assert.equal(shader,String(pack));
            assert.equal(registered,String(active));
            assert.equal(+blocks,scene==='workshop' && active ? 372 : 0);
            assert.equal(+entities,scene==='boss' && active ? 1 : 0);
            return dt/1e6;
        }).sort((a,b)=>a-b);
        const total = times.reduce((a,b)=>a+b,0);
        const n = times.length;
        const pct = q=>+times[Math.ceil(q*n)-1].toFixed(3);
        assert.ok(total>=17699 && total<18200 && n>100);
        const ticks = frames.at(-1)[1]-frames[0][1];
        assert.ok(ticks>335 && ticks<370);
        stats[id][scene] = {fps:+(1000*n/total).toFixed(1), p50:pct(.5), p99:pct(.99), frames:n, ticks};
    }
    console.log(id,stats[id].workshop.fps,stats[id].workshop.p99,stats[id].boss.fps,stats[id].boss.p99,mode,golem);
}
fs.writeFileSync(path.join(root,'stats.json'),JSON.stringify(stats,null,2));
fs.writeFileSync(path.join(root,'packs.json'),JSON.stringify(manifest,null,2));
const options = obj=>Object.entries(obj).map(([k,v])=>'<option value="'+k+'">'+v+'</option>').join('');
const picker = options(Object.fromEntries(ids.map(k=>[k,k])));
const rows = ids.map(id=>{
    const s=stats[id];
    return '<tr><th>'+id+'</th><td>'+(s.pack?'开启':'关闭')+'</td><td>'+(s.active?'实例化':'普通')+'</td><td>'+(s.golem?'实例化':'合批')+' · '+s.mode+'</td>'+
        ['workshop','boss'].map(scene=>'<td><a href="'+id+'/captures/'+scene+'.csv">'+s[scene].fps.toFixed(1)+'</a></td><td>'+s[scene].p99.toFixed(2)+'</td>').join('')+'</tr>';
}).join('');
const html = `<!doctype html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>漂泊之森 · 光影渲染实测</title>
<style>
*{box-sizing:border-box} body{margin:0 auto;max-width:1340px;background:#101a20;color:#ecece3;font:16px/1.65 system-ui;padding:36px 5%}
header,small,footer,p{color:#abbdc3} header{letter-spacing:.18em;color:#f8c289;font-size:13px}h1{font-size:clamp(27px,4vw,48px);margin:.15em 0} h2{font-size:22px}
main{display:grid;grid-template-columns:1fr 1fr;gap:18px} article{min-width:0}
img{display:block;width:100%;margin-top:12px;border:1px solid #34505d;border-radius:5px}
select{color:white;background:#233541;border:1px solid #4a6571;border-radius:6px;padding:8px;font-size:15px}
nav{display:flex;align-items:center;gap:14px;flex-wrap:wrap;margin:24px 0 16px} label{display:flex;align-items:center;justify-content:space-between;gap:6px;flex-wrap:wrap}
b,a{color:#8bddd0}label b{font-size:20px}small{display:block;margin-top:6px}
section{overflow:auto} table{width:100%;font-variant-numeric:tabular-nums;white-space:nowrap;border-collapse:collapse;text-align:right}
th,td{padding:9px 10px;border-bottom:1px solid #2a404c}th:first-child{text-align:left}thead{color:#f8c289;font-size:14px}footer{font-size:14px;margin-top:18px} @media(max-width:740px){main{grid-template-columns:1fr}}
</style>
<header>PYRION　 /　 MINECRAFT 1.21.1　 /　 RENDER LAB</header><h1>工坊与锻造傀儡</h1>
<p>1920 × 1080　·　ULTRA　·　Complementary Reimagined r5.10.1　·　6 条生产线，372 个运转部件</p>
<nav>切换画面 <select aria-label="画面" id="which">${options(pictures)}</select><small>点击图片查看原始截图。攻击按相同游戏刻取景，子帧和机械转角可能不同。</small></nav>
<nav id="presets"></nav>
<main>${['左','右'].map(side=>'<article><label><select aria-label="'+side+'侧场次">'+picker+'</select><b></b></label><a target="_blank"><img></a><small></small></article>').join('')}</main>
<h2>整段帧率与慢帧</h2><section><table><thead><tr><th>场次</th><th>光影</th><th>工坊</th><th>傀儡与跳砸预警</th><th>工坊 FPS</th><th>P99 毫秒</th><th>傀儡 FPS</th><th>P99 毫秒</th></tr></thead><tbody>${rows}</tbody></table></section>
<footer>每场景预热 12 秒，连续采样 17.7 秒。FPS 按总帧数与总时长计算。P99 是第 99 百分位帧时间，越小越好。点击帧率可打开逐帧记录。截图另行采集。<br>
工坊视角固定，傀儡为单体脚本动作循环。单次采样受系统负载影响，数据仅代表这组隔离场景。两边开光影时都加载 Iris 与 Flywheel 兼容层。实例化列描述模型绘制方式，骨骼姿态和战斗逻辑仍由 CPU 计算。</footer>
<script>
const data=${JSON.stringify(stats)}, which=document.querySelector('#which');
function render(){document.querySelectorAll('article').forEach(el=>{
    const id=el.querySelector('select').value, key=which.value, item=data[id], m=item[key==='workshop'?'workshop':'boss'];
    el.querySelector('a').href=el.querySelector('img').src=id+'/captures/'+key+'.png';
    el.querySelector('img').alt=id+' '+key;
    el.querySelector('b').textContent=m.fps.toFixed(1)+' FPS';
    el.querySelector('small').textContent='P99 '+m.p99.toFixed(2)+' ms　·　'+m.frames+' 帧　·　'+(item.pack?'光影开启':'光影关闭');
})}
const [left,right]=document.querySelectorAll('article select');
right.value=Object.keys(data).at(-1);
const pairs=[['工坊开关','direct04','fly04','workshop'],['傀儡路径','force04','fly04','VAULT_0'],['改动前后','fly01','fly04','VAULT_-5'],['关闭光影','native02','plain02','VAULT_0']];
for (const [text,a,b,scene] of pairs) {
    if (!data[a]||!data[b]) continue;
    const btn=document.createElement('button');
    btn.textContent=text;
    btn.style.cssText='background:#29434c;color:#fff;border:1px solid #58737f;border-radius:5px;padding:8px 14px;cursor:pointer';
    btn.onclick=()=>{left.value=a;right.value=b;which.value=scene;render()};
    document.querySelector('#presets').append(btn);
}
if(data.fly01&&data.fly04&&data.direct04){
    const note=document.createElement('p');
    note.textContent='工坊启用实例化后为 '+(data.fly04.workshop.fps/data.direct04.workshop.fps).toFixed(2)+' 倍。与上一版已开启实例化的工坊比较，帧率变化为 '+((data.fly04.workshop.fps/data.fly01.workshop.fps-1)*100).toFixed(1)+'%。两项对照使用不同的基线。';
    document.querySelector('main').after(note);
}
document.addEventListener('change',render);render();
</script></html>`;
fs.writeFileSync(path.join(root,'index.html'),html);
