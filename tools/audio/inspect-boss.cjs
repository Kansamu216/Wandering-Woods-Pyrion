// Usage: node tools/audio/inspect-boss.cjs <ffmpeg> <album directory> <report.json>
// Inspect the decoded signal. A narrow peak is a review hint, not a hearing test.
const fs=require('node:fs'),path=require('node:path'),{execFile}=require('node:child_process');
const [, , ff,root,out]=process.argv;
const manifest=JSON.parse(fs.readFileSync('src/main/resources/assets/pyrion/sounds.json','utf8'));
const mapping={...require('./forest.json'),...require('./lossa.json')};
const queue=[],rows=[];
for(const id of Object.keys(mapping))for(const item of manifest[id].sounds)
    queue.push([id,(item.name||item).slice('pyrion:album/'.length)+'.ogg']);
const N=2048, rate=32000;
const window=Float64Array.from({length:N},(_,i)=>.5-.5*Math.cos(2*Math.PI*i/N));
const cos=window.map((_,i)=>Math.cos(2*Math.PI*i/N)),sin=window.map((_,i)=>Math.sin(2*Math.PI*i/N));
function power(x) {
    const y=new Float64Array(N);
    for(let i=1,j=0;i<N;i++){
        let m=N>>1;
        for(;j&m;m>>=1)j^=m;
        j^=m;
        if(i<j)[x[i],x[j]]=[x[j],x[i]];
    }
    for(let h=1;h<N;h*=2)for(let k=0;k<N;k+=2*h)for(let p=k;p<k+h;p++){
        const i=(p-k)*N/(2*h), q=p+h;
        const a=x[q]*cos[i]+y[q]*sin[i],b=y[q]*cos[i]-x[q]*sin[i];
        x[q]=x[p]-a;y[q]=y[p]-b;x[p]+=a;y[p]+=b;
    }
    return x.map((v,i)=>v*v+y[i]*y[i]);
}
function measure(id,file,raw){
    const a=new Float32Array(raw.buffer,raw.byteOffset,raw.byteLength/4);
    const stats=[];
    for(let i=0;i<a.length;i+=N/4){
        const spec=power(window.map((w,j)=>w*(a[i+j]||0)));
        let sum=0,band=0,line=0,freq=0;
        for(let j=2;j<N/2;j++){
            sum+=spec[j];
            if(j<39||j>320)continue;
            band+=spec[j];
            const v=spec[j-1]+spec[j]+spec[j+1];
            if(j>39 && j<320 && spec[j]>spec[j-1] && spec[j]>=spec[j+1] && v>line){line=v;freq=j*rate/N;}
        }
        stats.push({sum,band,line,freq});
    }
    const max=Math.max(...stats.map(x=>x.sum));
    const peak=a.reduce((m,x)=>Math.max(m,Math.abs(x)),0);
    if(!(peak>.02&&peak<1.0))throw Error(file+' peak '+peak);
    const active=stats.filter(x=>x.sum>=max*.01 && x.band>.04*x.sum);
    const tonal=active.filter(x=>x.line>.38*x.band && x.line>.06*x.sum);
    const worst=active.sort((a,b)=>b.line/b.band-a.line/a.band)[0];
    return {id,file,duration:a.length/rate,peak,active:active.length,tonal:tonal.length,
        ratio:worst?worst.line/worst.band:0,freq:worst?.freq||0};
}
async function worker(){
    while(queue.length) {
        const [id,file]=queue.shift();
        const raw=await new Promise((ok,bad)=>execFile(ff,['-nostdin','-v','error','-xerror','-i',path.join(root,file),
            '-ac','1','-ar','32000','-f','f32le','-'],{windowsHide:true,encoding:'buffer',maxBuffer:4<<20},
            (err,b,stderr)=>err||stderr.length?bad(err||Error(stderr.toString())):ok(b)));
        rows.push(measure(id,file,raw));
    }
}
Promise.all(Array.from({length:4},worker)).then(()=>{
    rows.sort((a,b)=>b.tonal-a.tonal||b.ratio-a.ratio);
    fs.writeFileSync(out,JSON.stringify(rows,null,2));
    console.log(rows.length+' files, '+rows.filter(r=>r.tonal>=3).length+' with >=3 narrow-band frames, '+rows.reduce((s,r)=>s+r.tonal,0)+' flagged frames');
    console.log(rows.slice(0,5).map(r=>[r.id,r.tonal,r.freq].join(' ')).join(', '));
});
