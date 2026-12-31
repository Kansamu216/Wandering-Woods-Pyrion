// Run at the repository root. Pass an ffmpeg path for full decode validation.
const fs = require('node:fs');
const {execFile}=require('node:child_process');
const root='src/main/resources/assets/pyrion/', java='src/main/java/dev/kansamu/pyrion/';
const read=p=>fs.readFileSync(p,'utf8');
const events=JSON.parse(read(root+'sounds.json'));
const ids=(file,re)=>[...read(java+file+'.java').matchAll(re)].map(m=>m[1]);
const extra=new Set(ids('AudioEvents',/"([a-z0-9_.]+)"/g));
const registry=new Set([...extra,...ids('PyrionSounds',/= sound\("([^"]+)"\)/g)]);
for(const name of registry) if(!events[name]) throw Error('Missing manifest entry '+name);
for(const name of fs.readdirSync(java).filter(file=>file.endsWith('.java'))) {
    const code=read(java+name);
    for(const [,key] of code.matchAll(/AudioBank\.get\("([a-z0-9_.]+)"\)/g))
        if(!extra.has(key)) throw Error(name+' missing AudioBank registration for '+key);
}
const files=new Set();
for(const [key,event] of Object.entries(events)) {
    if(!registry.has(key)||!event.sounds.length) throw Error('Missing registration or empty event '+key);
    for(const item of event.sounds) {
        const id=item.name||item;
        if(!/^pyrion:[\w./-]+$/.test(id) || id.includes('..')) throw Error('Unexpected file '+id);
        const file=id.slice(7)+'.ogg';
        const data=fs.readFileSync(root+'sounds/'+file);
        const vorbis=data.indexOf(Buffer.from('\x01vorbis'));
        if(data.toString('ascii',0,4)!=='OggS'||vorbis<0) throw Error(file+' is not Vorbis');
        if(file.startsWith('album/')) {
            const music=/^album\/(music|beds|phrase)\//.test(file);
            if(!!item.stream!==music || data[vorbis+11] !== 1 || data.readUInt32LE(vorbis+12) !== 6000)
                throw Error(file+' channels='+data[vorbis+11]+' rate='+data.readUInt32LE(vorbis+12)+' stream='+!!item.stream);
        }
        files.add(file);
    }
}
for (const rel of fs.readdirSync(root+'sounds',{recursive:true})) {
    if (rel.endsWith('.ogg') && !files.has(rel.replaceAll('\\','/'))) throw Error('Orphan '+rel);
}
console.log(registry.size+' registered events, '+files.size+' files, '+[...files].filter(f=>f.startsWith('album/')).length+' album files');
const ffmpeg=process.argv[2], pending=[...files];
async function decode() {
    while(pending.length) {
        const name=pending.pop();
        await new Promise((ok,bad)=>execFile(ffmpeg,['-nostdin','-v','error','-xerror','-i',root+'sounds/'+name,'-f','null','-'],
            {windowsHide:true}, (err,out,stderr)=>err||stderr.trim()?bad(Error(name+' '+(stderr||err))):ok()));
    }
}
if(ffmpeg) Promise.all(Array.from({length:4},decode)).then(()=>console.log('Decoded '+files.size+' clips'));
