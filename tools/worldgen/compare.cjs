// Compare player-relevant landmarks across two independently generated worlds.
const fs = require('node:fs/promises');
const path = require('node:path');
const exec = require('node:util').promisify(require('node:child_process').execFile);

async function sample(args) {
    const launcher = path.join(__dirname, 'verify.cjs');
    const {stdout} = await exec(process.execPath, [launcher, ...args], {windowsHide: true});
    const lines = stdout.split(/\r?\n/);
    console.log(lines.filter(s => /worldgen-|QUARRY |WILD |ORDER |FIG brackets|tests passed|BUILD /.test(s)).join('\n'));
    return lines[0];
}

async function main() {
    const results = await Promise.allSettled([sample([]), sample(['--reverse'])]);
    for (const result of results) {
        if (result.status === 'rejected') {
            console.error(result.reason.stdout || result.reason.message);
            process.exitCode = 1;
        }
    }
    if (process.exitCode) return;
    for (const file of ['tall-stems.txt', 'fig-landmarks.txt', 'fig-details.txt', 'quarry-route.txt']) {
        const reads = await Promise.allSettled(results.map(r => fs.readFile(path.join(r.value, file), 'utf8')));
        const [a,b] = reads.map(r => {
            if (r.status === 'rejected') throw r.reason;
            return new Set(r.value.split(/\r?\n/).filter(Boolean));
        });
        const changes = [...a].filter(s => !b.has(s)).concat([...b].filter(s => !a.has(s)));
        console.log(file, a.size, b.size, 'delta', changes.length, changes.slice(0, 5));
        if (!a.size || !b.size || changes.length) process.exitCode = 1;
    }
}
main().catch(e => { console.error(e); process.exitCode = 1; });
