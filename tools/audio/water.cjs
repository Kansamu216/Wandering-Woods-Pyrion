// The repeated blade volley needs a non-pitched warning and short transients.
// Use the field recording pack, leaving the original music project untouched.
const {execFileSync} = require('node:child_process');
const fs = require('node:fs');
const rate = 32000;
function render(ffmpeg, entries, origins, dir) {
    const run = (args, input) => execFileSync(ffmpeg, ['-nostdin','-loglevel','error', ...args], {input,windowsHide:true});
    const raw = ['-f','f32le','-ac','1','-ar',String(rate)];
    function read(name, n) {
        const sample = entries[name][n % entries[name].length];
        const data = run(['-i',dir+sample+'.ogg','-af','highpass=f=105,lowpass=f=5100',...raw,'-']);
        return new Float32Array(data.buffer, data.byteOffset, data.length/4);
    }
    function level(a, gain) {
        const rms = Math.sqrt(a.reduce((sum,x)=>sum+x*x,0)/a.length);
        return a.map(x=>x*gain/Math.max(1e-6,rms));
    }
    for (const [family, kind] of [['13/水刃对准','draw'],['13/惊澜水刃','spray'],['13/沉渊水刃','undertow']]) {
        const draw = kind === 'draw', deep = kind === 'undertow';
        for (const [n,file] of entries[family].entries()) {
            const water = level(read('under.swim',n),.58);
            const foam = level(read('step.shoal',n+2),.39);
            const out = new Float32Array(Math.round(rate*(draw ? .43 : deep ? .36 : .31)));
            let seed=8167+n, low=0, high=0;
            for(let i=0; i<out.length; i++) {
                const u=i/out.length;
                const sweep=draw ? u : Math.exp(-5*u);
                const env=draw ? u*u*(1-Math.pow(u,15)) : (1-Math.exp(-70*u))*Math.exp(-4*u)*(1-u*u);
                const noise=(seed=seed*16807%2147483647)/1073741824-1;
                high+=(noise-high)*((deep ? .1 : .19)+.4*sweep);
                low+=(high-low)*(.025+.09*sweep);
                const ripple=water[Math.floor(2200+i*(deep ? .81 : 1.19))%water.length];
                const splash=foam[Math.floor(980+i*(draw ? .72 : 1.05))%foam.length];
                out[i]=env*(ripple+(deep ? .35 : .8)*splash+(high-low)*1.5);
            }
            const mix=level(out,draw ? .085 : .105).map(x=>.88*Math.tanh(x/.88));
            run(['-y',...raw,'-i','-','-c:a','libvorbis','-q:a','5',dir+file+'.ogg'],Buffer.from(mix.buffer));
            origins[file]='water.cjs / 五区探索第三版 / under.swim + step.shoal / '+kind;
        }
    }
}
module.exports=render;
