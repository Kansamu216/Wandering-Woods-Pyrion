// Build a fresh GameTest project. The structure switch and test preset belong only to this copy.
const fs = require('node:fs');
const path = require('node:path');
const { spawnSync } = require('node:child_process');
const project = path.resolve(__dirname, '..', '..');
const build = path.join(project, 'build');
fs.mkdirSync(build, {recursive: true});
const scratch = fs.mkdtempSync(path.join(build, 'worldgen-'));
console.log(scratch);
for (const name of ['src', 'gradle', 'gradlew.bat', 'gradlew', 'build.gradle', 'settings.gradle', 'gradle.properties', 'LICENSE', 'LICENSE-ASSETS.md']) {
    fs.cpSync(path.join(project, name), path.join(scratch, name), {recursive: true});
}
// Reuse the local dependency mirror in offline surveys.
const mirror = '.gradle/pyrion-api/maven';
if (fs.existsSync(path.join(project, mirror))) fs.cpSync(path.join(project, mirror), path.join(scratch, mirror), {recursive:true});
for (const name of ['.gradle/pyrion-api/create-1.21.1-6.0.11-346.jar', 'run/mods/jei-1.21.1-neoforge-19.64.0.455.jar']) {
    const local = path.join(project, name);
    if (fs.existsSync(local)) fs.cpSync(local, path.join(scratch, name));
}
const output = path.join(scratch, 'src/main/java/dev/kansamu/pyrion');
const tests = path.join(__dirname, 'tests');
for (const file of fs.readdirSync(tests)) {
    if (file.endsWith('.java')) {
        fs.copyFileSync(path.join(tests, file), path.join(output, file), fs.constants.COPYFILE_EXCL);
    }
}
const reverse = process.argv.includes('--reverse');
const gather = !process.argv.includes('--cache-route');
if (gather) fs.writeFileSync(path.join(scratch, 'gather-route.flag'), 'survival upgrade');
if (reverse) fs.writeFileSync(path.join(scratch, 'reverse-route.flag'), 'south to north');
const data = path.join(scratch, 'src/main/resources/data');
const preset = JSON.parse(fs.readFileSync(path.join(__dirname, 'flat.json'), 'utf8'));
preset.dimensions['pyrion:wandering_woods'] = JSON.parse(fs.readFileSync(path.join(data, 'pyrion/dimension/wandering_woods.json'), 'utf8'));
const trees = process.argv.includes('--trees');
const groves = process.argv.includes('--groves');
if (groves) {
    preset.dimensions['pyrion:grove_survey'] = {
        type: 'minecraft:overworld',
        generator: {
            type: 'minecraft:noise', settings: 'minecraft:overworld',
            biome_source: {type: 'minecraft:multi_noise', preset: 'minecraft:overworld'}
        }
    };
}
if (trees) {
    for (const name of ['trees_forward', 'trees_reverse']) {
        preset.dimensions['pyrion:' + name] = preset.dimensions['pyrion:wandering_woods'];
    }
}
const target = path.join(data, 'minecraft/worldgen/world_preset/flat.json');
fs.mkdirSync(path.dirname(target), {recursive: true});
fs.writeFileSync(target, JSON.stringify(preset, null, 2));
const log = path.join(scratch, 'worldgen.log');
const fd = fs.openSync(log, 'w');
const windows = process.platform === 'win32';
const command = windows ? ['cmd.exe', '/d', '/c', 'gradlew.bat'] : ['sh', 'gradlew'];
const result = spawnSync(command[0], [...command.slice(1), ...(process.argv.includes('--create') ? ['-PtestWithCreate'] : []), ...(process.argv.includes('--offline') ? ['--offline'] : []), '--no-configuration-cache', 'build', 'runGameTestServer', '--console=plain'], {
    cwd: scratch, stdio: ['ignore', fd, fd], windowsHide: true
});
fs.closeSync(fd);
if (result.error) throw result.error;
const text = fs.readFileSync(log, 'utf8');
for (const line of text.split(/\r?\n/)) {
    if (/HILLS seeds=|TANK_EDGE |TANK_CHECK |EXPEDITION |QUARRY |WILD landmarks=|WILD columns=|FIG brackets=|ORDER |TREES |ARCH visible |BEND |TRAIL lights=|TRAIL cells=|REGISTRY retired=|PLAN |FOREST retired_arena|STREAM |LANDING stage=0|WATERSHED |failed at|required tests|BUILD |错误:|error:/.test(line)) console.log(line);
}
const evidence = ["TANK_EDGE drained=6007 restored=144000 cells=27", "TANK_CHECK retired=27", "TANK_CHECK cells=27 total=150007 after=144000", gather ? "EXPEDITION upgraded=1 bearing=precision" : "QUARRY reward=1", "QUARRY center=", "WILD columns=7680", "FIG brackets=4 roots=6", "ARCH visible", "BEND passed", "TRAIL cells=", "TRAIL lights=8", 'REGISTRY retired=7 precision=1', 'PLAN below=', 'HILLS seeds=12 distinct=', 'STREAM water=', 'FOREST retired_arena=', 'LANDING stage=0', 'WATERSHED z=', 'required tests passed', 'BUILD SUCCESSFUL'];
evidence.push('VEYRA biomes=7 entrances=3 span=247 patches=5');
evidence.push('ATLAS side=3072', 'REGIONS samples=4 drops=4');
evidence.push('VEYRA forge=wake,arrows,thresholds,release victories=5 armor=4 bearing=250 table=1 armor_cores=4');
if (reverse) evidence.push('ORDER south-to-north');
if (trees) evidence.push('TREES matched=');
if (groves) {
    for (const biome of ['plains', 'forest']) {
        const prefix = 'GROVES ' + biome + ' ';
        evidence.push(prefix);
        console.log(text.split(/\r?\n/).find(line => line.includes(prefix)) || 'Missing ' + prefix);
    }
}
if (result.status !== 0 || !evidence.every(s => text.includes(s))) throw Error('Check ' + log);
