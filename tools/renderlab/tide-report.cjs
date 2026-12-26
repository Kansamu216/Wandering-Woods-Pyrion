// Usage from the project root: node tools/renderlab/tide-report.cjs tide03 movie03
const fs = require('node:fs');
const assert = require('node:assert/strict');
const [sample, movie] = process.argv.slice(2);
assert.match(sample, /^tide\d+$/);
assert.match(movie, /^movie\d+$/);
const dir = name => 'build/renderlab/' + name + '/captures/';
const read = (name, file) => fs.readFileSync(dir(name)+file, 'utf8').trim();
const csv = (name,file) => read(name,file).split(/\r?\n/).slice(1).map(s=>s.split(','));
const scene = read(sample,'scene.txt');
assert.equal(scene,read(movie,'scene.txt'));
assert.match(scene,/wandering_woods .*size=1920x1080 pack=true .*fluid=WATER nightVision=false/);
for (const name of [sample,movie]) {
    assert.equal(read(name,'DONE.txt'),'complete');
    const config = file => fs.readFileSync('build/renderlab/'+name+'/config/'+file,'utf8');
    assert.match(config('pyrion-client.toml'),/tideEffectStyle = "PIXEL"/);
    assert.match(config('iris.properties'),/shaderPack=ComplementaryReimagined_r5\.10\.1.zip/);
}
const rows = csv(sample,'tide.csv').map(([run,mode,phase,ns,n,s,g,m,t,l])=>{
    assert.equal(mode,['before','after','after','before'][run]);
    // TideScene checks both entities every frame. The outer actor briefly exits the frustum.
    assert.ok((+n===2 || (+n===1 && +phase>=220 && +phase<335)) && +phase>=0 && +phase<400 && +ns>0);
    if (mode==='after') assert.ok(+m===0 && +t===0 && +l===0);
    return {run:+run,mode,phase:+phase,ns:+ns,actors:+n,main:+s + +g,shadow:+t + +l};
});
function stats(frames) {
    const ns=frames.map(r=>r.ns).sort((a,b)=>a-b);
    const seconds=ns.reduce((a,b)=>a+b,0)*1e-9;
    const round=x=>Number(x.toFixed(3));
    const avg=key=>round(frames.reduce((n,r)=>n+r[key],0)/frames.length);
    return {frames:ns.length,oneActorFrames:frames.filter(r=>r.actors===1).length,seconds:round(seconds),fps:round(ns.length/seconds),
        p99ms:round(ns[Math.ceil(ns.length*.99)-1]*1e-6),
        mainQuads:avg('main'),shadowQuads:avg('shadow')};
}
const loops=[0,1,2,3].map(n=>stats(rows.filter(r=>r.run===n)));
assert.ok(loops.every(r=>Math.abs(r.seconds-20)<1));
const phases={};
for (const [name,lo,hi] of [['all',0,400],['dance',0,112],['jets',112,176],
        ['sweep',176,256],['secondVolley',256,336],['return',336,400]]) {
    const p=rows.filter(r=>r.phase>=lo && r.phase<hi);
    const before=stats(p.filter(r=>r.mode==='before'));
    const after=stats(p.filter(r=>r.mode==='after'));
    phases[name]={before,after,deltaPercent:+(100*(after.fps/before.fps-1)).toFixed(2)};
}
const movieFrames = csv(movie,'record.csv');
const repeats=[0,1].map(id=>{
    const clip=movieFrames.filter(r=>+r[0]===id);
    assert.equal(clip.length,1200);
    assert.ok(clip.every((r,i)=>+r[1]===i));
    return clip.filter(r=>+r[4]).map(r=>+r[1]);
});
const report={sample,movie,scene,loops,phases,repeats};
fs.writeFileSync(dir(sample)+'stats.json',JSON.stringify(report,null,2)+'\n');
console.log(JSON.stringify(report));
