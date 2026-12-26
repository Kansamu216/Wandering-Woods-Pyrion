// Offline Foley renderer for boss cues. The game still plays ordinary mono Vorbis.
// Source identifiers come from META-INF/pyrion-audio/field/sources.txt.
const fs = require('node:fs');
const path = require('node:path');
const {execFileSync} = require('node:child_process');
const events = {...require('./forest.json'), ...require('./lossa.json')};
const scores = require('./boss-score.cjs');
const rate = 32000;
const raw = ['-f','f32le','-ar',String(rate),'-ac','1'];
const frames = ms => Math.round(ms*rate/1000);
const square = x => x*x;

// Group, filename prefix, high/low pass in Hz, attack kept or excerpt selected.
const library = {
    leaf: ['le1','leaves',135,6900], brush: ['le2','rustle',90,5500],
    gravel: ['le1','gravel',85,4200], tear: ['wd1','bfh1_wood_breaking_',65,4300],
    flex: ['wd2','wood_cracking_',55,3400], branch: ['wd2','wood_breaking_',65,5000],
    hoof: ['impact-sounds','impactWood_heavy_',55,1900],
    wood: ['wd2','wood_slam_',48,1500], bark: ['wd1','bfh1_wood_hit_',90,2700],
    earth: ['impact-sounds','impactSoft_heavy_',46,1200],
    weight: ['impact-sounds','impactPunch_heavy_',40,680],
    lock: ['wd2','metal_close_',120,2300], slide: ['wd2','metal_open_',80,2000],
    iron: ['wd2','metal_slam_',62,1350], jaw: ['rpg-audio','metalLatch',130,2200],
    plate: ['impact-sounds','impactMetal_heavy_',70,1650], strap: ['rpg-audio','beltHandle',85,2600],
    cleat: ['impact-sounds','impactPlank_medium_',100,1900],
    rubble: ['wd1','bfh1_rock_breaking_',72,3100], stone: ['wd1','bfh1_rock_hit_',85,1950],
    grit: ['wd1','bfh1_rock_falling_',120,2700],
    wind: ['pine','yell-',52,1450,true], vent: ['fumaroles','yell-',125,6300,true],
    silk: ['rpg-audio','cloth',130,5200], spray: ['wt7','splash_',140,6300],
    foam: ['oc1','wave_',130,5300,true], wave: ['wt2','wave_',45,2300,true],
    surf: ['surf','nri-',42,1000,true],
    // Procedural textures use filtered noise and aperiodic envelopes, without oscillators.
    pressure: [null,null,42,157,true], breath: [null,null,150,930,true],
    air: [null,null,350,4900,true], arc: [null,null,730,6900,true],
    fire: [null,null,110,2450,true], thunder: [null,null,45,510,true]
};

function randomStream(name) {
    let s=2166136261;
    for (const c of name) s=Math.imul(s^c.charCodeAt(0),16777619);
    return () => {s ^= s<<13; s ^= s>>>17; s ^= s<<5; return (s>>>0)/4294967296;};
}
function filter(a, hz, high) {
    // Second-order Butterworth. No resonant boost.
    const w=Math.tan(Math.PI*hz/rate), d=1+Math.SQRT2*w+w*w;
    const b=(high?1:w*w)/d, c=high?-2:2, a1=2*(w*w-1)/d, a2=(1-Math.SQRT2*w+w*w)/d;
    let x1=0,x2=0,y1=0,y2=0;
    for(let i=0;i<a.length;i++) {
        const x=a[i], y=b*(x+c*x1+x2)-a1*y1-a2*y2;
        a[i]=y; x2=x1; x1=x; y2=y1; y1=y;
    }
}
function texture(name,n,rng) {
    const a=new Float32Array(n);
    let remaining=0, envelope=0, target=0;
    for(let i=0;i<n;i++) {
        if (--remaining<=0) {
            const burst=name==='arc' || name==='fire';
            remaining=frames(burst ? 1+9*rng() : 12+53*rng());
            target=burst ? .06+Math.pow(rng(),4) : .28+.72*rng();
        }
        envelope+=(target-envelope)*(name==='arc' ? .17 : .009);
        a[i]=(rng()*2-1)*envelope;
    }
    return a;
}
function loudest(a,ms) {
    const span=frames(ms);
    let sum=0,best=0;
    for(let i=0;i<a.length;i++){
        sum+=square(a[i])-(i<span?0:square(a[i-span]));
        best=Math.max(best,sum);
    }
    return Math.sqrt(best/Math.min(span,a.length));
}
function render(ffmpeg,work,entries,origins,dir) {
    const decoded=new Map(), sources={}, groups={};
    const run=(args,input)=>execFileSync(ffmpeg,['-nostdin','-loglevel','error',...args],{input,windowsHide:true,maxBuffer:16<<20});
    function pick(name,variant,seed) {
        const [folder,prefix]=library[name];
        if(!folder)return null;
        if(!groups[name]) {
            const base=(folder.endsWith('sounds')||folder==='rpg-audio'?'oak/':'wild/')+folder;
            const files=fs.readdirSync(path.join(work,base),{recursive:true}).filter(f=>
                path.basename(f).startsWith(prefix)&&/\.(wav|flac|mp3|ogg)$/i.test(f)).sort();
            if (!files.length) throw Error('Missing Foley '+name);
            groups[name]=files.map(f=>base+'/'+f.replaceAll('\\','/'));
        }
        const list=groups[name];
        return list[(variant+Math.floor(randomStream(seed)()*list.length))%list.length];
    }
    function load(file) {
        if(!decoded.has(file)) {
            const data=run(['-i',path.join(work,file),'-t','12',...raw,'-']);
            let a=new Float32Array(data.buffer,data.byteOffset,data.length/4);
            const peak=a.reduce((m,x)=>Math.max(m,Math.abs(x)),0);
            if(peak<.0001)throw Error('Silent recording '+file);
            const start=Math.max(0,a.findIndex(x=>Math.abs(x)>.052*peak)-frames(3));
            a=a.slice(start);
            decoded.set(file,a);
        }
        return decoded.get(file);
    }
    const log={};
    for(const [id,key] of Object.entries(events)) {
        if(['boss.duet.aim','boss.duet.surge','boss.duet.depth'].includes(id))continue; // water.cjs
        const score=scores[id];
        if(!score)throw Error('Missing score '+id);
        const [level,...layers]=score;
        for(const [variant,target] of entries[key].entries()) {
            const rng=randomStream(target);
            const mix=new Float32Array(frames(Math.max(...layers.map(l=>l[1]+l[2]))));
            const credits=sources[target]=[];
            for(const [index,[name,at,ms,gain,speed=1,env='hit']] of layers.entries()) {
                if(!library[name]) throw Error('Unknown layer '+name+' at '+id);
                const [,,lo,hi,bed]=library[name];
                const file=pick(name,variant,id+'/'+index);
                const len=frames(ms), offset=frames(at), buf=new Float32Array(len);
                if(file) {
                    credits.push(file);
                    const a=load(file);
                    const step=Math.min(speed*(.956+.088*rng()),bed?(a.length-2)/len:2);
                    const start=bed ? Math.floor(rng()*Math.max(0,a.length-len*step-2)) : 0;
                    for(let i=0;i<len;i++) {
                        const p=start+i*step, j=Math.floor(p);
                        if(j>=a.length-1)break;
                        buf[i]=a[j]+(a[j+1]-a[j])*(p-j);
                    }
                } else buf.set(texture(name,len,rng));
                filter(buf,lo,true); filter(buf,hi,false);
                const ref=loudest(buf,50);
                if(!(ref>.000002))throw Error('Empty '+name+' for '+target);
                const volume=gain*(.95+.10*rng())/ref;
                for(let i=0;i<len;i++) {
                    const t=i/len;
                    let e;
                    switch(env) {
                        case 'hit': e=Math.exp(-t*2.3); break;
                        case 'rush': e=16*square(t*(1-t)); break;
                        case 'rise': e=(.15+.85*t*t)*Math.min(1,(1-t)*10);break;
                        case 'roll': e=(.55+.45*t)*Math.min(1,(1-t)*2.5);break;
                        case 'fall': e=1-t; break;
                        case 'charge': e=(.20+.8*t)*(.6+.4*square(Math.sin((3+8*t)*Math.PI*t)));break;
                        default: throw Error(env);
                    }
                    mix[offset+i]+=buf[i]*volume*e*Math.min(1,i/frames(1.2),(len-i-1)/frames(Math.min(ms*.2,32)));
                }
            }
            filter(mix,37,true);
            const gain=level/loudest(mix,100);
            for(let i=0;i<mix.length;i++)mix[i]=.78*Math.tanh(mix[i]*gain/.78);
            if(!Number.isFinite(gain))throw Error('Invalid mix '+target);
            log[target]={event:id,ms:mix.length*1000/rate,rms100:loudest(mix,100),sources:credits};
            const dest=path.join(dir,target+'.ogg');
            fs.mkdirSync(path.dirname(dest),{recursive:true});
            run(['-y',...raw,'-i','-','-c:a','libvorbis','-q:a','5',dest],Buffer.from(mix.buffer));
            origins[target]='首领拟音/'+folderName(key)+'/'+key.slice(3);
        }
    }
    function folderName(key) {
        return {11:'冠角鹿王',12:'燃素锻造傀儡',13:'潮生双锋',14:'洛萨禁卫',15:'深沟雷鳗'}[key.slice(0,2)];
    }
    fs.writeFileSync('build/review/audio/boss-mixes.json',JSON.stringify(log,null,2));
    console.log(Object.keys(log).length+' new mixes, '+decoded.size+' source recordings');
}
module.exports=render;
