// Split a release without changing event registration, root-level metadata or IDE assets.
'use strict';
const fs = require('node:fs'), path = require('node:path'), assert = require('node:assert/strict');
const [source, cache, dest] = process.argv.slice(2);
const audio = 'assets/pyrion/sounds/', manifest = 'assets/pyrion/sounds.json';
const read = f=>JSON.parse(fs.readFileSync(f,'utf8'));
const events = read(path.join(source,manifest)), lite = structuredClone(events), score = {};
const expected = new Set(), music = new Set();
for (const [name,event] of Object.entries(events)) {
    const track = name.startsWith('music.');
    if (track) {
        lite[name].sounds=[]; // keep a registered, weight-zero event so vanilla music can continue
        score[name]={...event,replace:true};
    }
    for (const s of event.sounds) {
        const id=s.name||s;
        assert(/^pyrion:[a-z0-9_./-]+$/.test(id) && !id.includes('..'),id);
        const file=id.substring(7)+'.ogg';
        assert.equal(track,file.startsWith('album/music/'),name);
        if (track) {assert(s.stream,name); music.add(file);}
        expected.add(file);
    }
}
const report=read(path.join(cache,'report.json'));
assert.deepEqual(new Set(report.map(x=>x.file)),expected);
const oggFiles=dir=>new Set(fs.readdirSync(dir,{recursive:true}).filter(f=>f.endsWith('.ogg')).map(f=>f.replaceAll('\\','/')));
assert.deepEqual(oggFiles(path.join(source,audio)),expected,'Missing or orphaned input audio');
assert.deepEqual(oggFiles(path.join(cache,'sounds')),expected,'Stale compact cache. Rebuild with clean audioRelease.');
assert(music.size>0 && Object.keys(score).length>=music.size);
for(const row of report) {
    const f=path.join(cache,'sounds',row.file);
    assert.equal(fs.statSync(f).size,row.encoded,row.file);
    assert.equal(fs.statSync(path.join(source,audio,row.file)).size,row.original,row.file);
    assert(row.encoded<=row.original && Math.abs(row.driftMs)<0.15 && row.peak<0,row.file);
}
for (const edition of ['full','lite','score']) {
    const root=path.join(dest,edition);
    // This directory contains only generated overlays. The Gradle Sync tasks own the actual trees.
    fs.mkdirSync(path.join(root,'assets/pyrion'),{recursive:true});
    fs.writeFileSync(path.join(root,manifest),JSON.stringify(edition==='score'?score:edition==='lite'?lite:events)+'\n');
}
for (const [id,def] of Object.entries(events)) assert.deepEqual((score[id]??lite[id]).sounds,def.sounds,id);
console.log(`Verified ${expected.size} sounds, ${Object.keys(events).length} events, ${music.size} music tracks / ${Object.keys(score).length} music events`);
