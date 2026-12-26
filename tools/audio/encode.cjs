// node tools/audio/encode.cjs <audio session outputs> <ffmpeg>  (stage.ps1 first)
const fs = require("fs"), path = require("path"), cp = require("child_process");
const [, , source, ffmpeg] = process.argv;
const build = 'build/review/audio', output = build + '/encoded/';
const entries = {}, jobs = [], origins = {};
function add(id, file, target, mono) {
    const dest = output + target + '.ogg';
    fs.mkdirSync(path.dirname(dest), { recursive:true });
    (entries[id] ??= []).push(target);
    origins[target] = path.relative(source, file).replaceAll('\\','/');
    // Use the session's naming and variant counts only. Never fall back to the old synth WAV.
    if (/^fx\/1[1-5]\//.test(target)) return;
    if (fs.existsSync(dest) && fs.statSync(dest).mtimeMs >= fs.statSync(file).mtimeMs && fs.statSync(dest).size > 1000) return;
    if (file.endsWith('.ogg')) fs.copyFileSync(file, dest);
    else jobs.push([file, dest, mono]);
}
function track(dir, n) {
    const found = fs.readdirSync(source + '/' + dir).filter(x => x.startsWith(String(n).padStart(2,'0') + '_') && x.endsWith('.flac'));
    if (found.length !== 1) throw Error(dir + n);
    return source + '/' + dir + '/' + found[0];
}
const score = 'theme workshop study forest_path night stream quarry underriver bay lossa elan sova canyon encounter crown_stag ember_oath guard eel duet home rain ascent moon'.split(' ');
score.forEach((key,i) => {
    const n = i + 1;
    const file = n === 23 ? source + '/第五版/月落幡榕/moonlit_banyan.ogg'
        : n === 16 ? source + '/第三版/燃素锻造傀儡_最后的炉心/last_furnace_core.ogg'
        : track(n >= 15 && n <= 19 ? '第二版/无损配乐' : '配乐', n);
    add('music.' + key, file, 'music/' + key, false);
});
'gate steel study lossa elan sova canyon retreat stag forge guard eel duet surface harvest night'.split(' ').forEach((key,i) =>
    add('phrase.' + key, track('短乐句', i+1), 'phrase/' + key, false));
for (const [key,n] of Object.entries({workshop:1,night:3,rain:4,creek:5,quarry:6,cavern:7,trench:10,ice:13,steam:15}))
    add('beds.' + key, track('环境声', n), 'beds/' + key, false);
for (const pack of ['daily','field']) {
    const dir = build + '/' + pack;
    for (const file of fs.readdirSync(dir,{recursive:true}).sort()) {
        if (!file.endsWith('.ogg')) continue;
        const target = file.replaceAll('\\','/').slice(0,-4);
        if (pack === 'daily' && /^(step|under|trail|grow)\//.test(target)) continue;
        const key = target.replace(/_\d+$/,'').replaceAll('/','.');
        add(key, dir + '/' + file, target, !target.startsWith('beds/'));
    }
}
const groups = {};
for (const folder of fs.readdirSync(source+'/音效')) {
    const group = folder.slice(0,2);
    if (!['04','05','08','09','11','12','13','14','15'].includes(group)) continue;
    for (const file of fs.readdirSync(source + '/音效/' + folder).sort()) {
        if (!file.endsWith('.wav')) continue;
        const name = group + '/' + file.replace(/(_\d+)?\.wav$/,'');
        const sub = (groups[name] ??= []);
        const slug = 'fx/' + group + '/' + require("crypto").createHash('sha256').update(name).digest('hex').slice(0,12) + '_' + (sub.length+1);
        add(name, source + '/音效/' + folder + '/' + file, slug, true);
        sub.push(slug);
    }
}
const count = jobs.length;
async function worker() {
    while (jobs.length) {
        const [file, dest, mono] = jobs.shift();
        await new Promise((ok,bad) => cp.execFile(ffmpeg,['-v','error','-y','-i',file,'-map_metadata','-1','-ar',mono?'32000':'44100',
            '-ac',mono?'1':'2','-c:a','libvorbis','-q:a',mono?'4':'5',dest],{windowsHide:true},(err)=>err?bad(err):ok()));
    }
}
Promise.all(Array.from({length:4}, worker)).then(()=>{
    require('./water.cjs')(ffmpeg, entries, origins, output);
    require('./boss.cjs')(ffmpeg, path.resolve(source, '../work'), entries, origins, output);
    fs.writeFileSync(build+'/catalog.json',JSON.stringify({entries,origins},null,2));
    console.log(count+' encodes, '+Object.keys(entries).length+' families, '+Object.keys(origins).length+' assets');
});
