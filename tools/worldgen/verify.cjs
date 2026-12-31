// Build a fresh GameTest project. The structure switch and test preset belong only to this copy.
const fs = require('node:fs');
const path = require('node:path');
const { spawnSync } = require('node:child_process');
const fullDriven = process.argv.includes('--full-driven');
const fullReinforced = process.argv.includes('--full-reinforced');
const full = fullDriven || fullReinforced;
if (full && ((fullDriven && fullReinforced) || ['--driven', '--reinforced', '--enchanted'].some(flag => process.argv.includes(flag))))
    throw Error('Choose one full loadout separately from --driven, --reinforced and --enchanted.');
const brace = process.argv.includes('--brace');
if (brace && ['--habit', '--rigid', '--chase', '--miss-guard'].some(flag => process.argv.includes(flag)))
    throw Error('--brace needs the stag and guard free of other combat controls.');
const rigid = process.argv.includes('--rigid');
const habit = rigid || process.argv.includes('--habit');
if (habit && ['--chase', '--miss-guard', '--miss-eel'].some(flag => process.argv.includes(flag)))
    throw Error('--habit runs all five fights with counters enabled. Run chase and deliberate misses separately.');
const project = path.resolve(__dirname, '..', '..');
const build = path.join(project, 'build');
fs.mkdirSync(build, {recursive: true});
const scratch = fs.mkdtempSync(path.join(build, 'worldgen-'));
console.log(scratch);
for (const name of [
    'src', 'gradle', 'gradlew.bat', 'gradlew', 'build.gradle', 'settings.gradle',
    'gradle.properties', 'LICENSE', 'LICENSE-ASSETS.md', 'ASSETS.md',
    'THIRD_PARTY_NOTICES.txt', 'TEMPLATE_LICENSE.txt'
]) {
    fs.cpSync(path.join(project, name), path.join(scratch, name), {recursive: true});
}
// Reuse the local dependency mirror in offline surveys.
const mirror = '.gradle/pyrion-api/maven';
if (fs.existsSync(path.join(project, mirror))) fs.cpSync(path.join(project, mirror), path.join(scratch, mirror), {recursive:true});
for (const name of ['.gradle/pyrion-api/create-1.21.1-6.0.11-346.jar', 'run/mods/jei-1.21.1-neoforge-19.64.0.455.jar']) {
    const local = path.join(project, name);
    if (fs.existsSync(local)) fs.cpSync(local, path.join(scratch, name));
}
fs.copyFileSync(path.join(__dirname, 'init.gradle'), path.join(scratch, 'init.gradle'));
const output = path.join(scratch, 'src/main/java/dev/kansamu/pyrion');
const waterControls = process.argv.includes('--water-controls');
if (waterControls) {
    if (process.argv.some(arg => ['--habit','--rigid','--chase','--miss-guard','--miss-eel','--brace','--enchanted',
            '--driven','--reinforced','--full-driven','--full-reinforced'].includes(arg))
            || process.env.PYRION_FIGHT_DRIVEN === '1')
        throw Error('--water-controls requires the default steel loadout and no standalone control flags.');
    fs.copyFileSync(path.join(__dirname, 'controls', 'WaterControlsGameTest.java'),
        path.join(output, 'WaterControlsGameTest.java'), fs.constants.COPYFILE_EXCL);
}
const tests = path.join(__dirname, 'tests');
for (const file of fs.readdirSync(tests)) {
    if (file.endsWith('.java')) {
        fs.copyFileSync(path.join(tests, file), path.join(output, file), fs.constants.COPYFILE_EXCL);
    }
}
const enchanted = process.argv.includes("--enchanted");
const chase = process.argv.includes('--chase');
const missEel = process.argv.includes('--miss-eel');
const missGuard = process.argv.includes('--miss-guard');
const delay = Number(process.argv.find(a => a.startsWith('--delay='))?.slice(8) ?? 0);
if (!Number.isInteger(delay) || delay < 0 || delay > 12) throw Error('Expected --delay=0..12 ticks');
const reinforced = fullReinforced || process.argv.includes('--reinforced');
if (reinforced && enchanted) throw Error('Use --reinforced separately from --enchanted.');
const driven = full || reinforced || process.argv.includes('--driven') || process.env.PYRION_FIGHT_DRIVEN === '1';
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
const result = spawnSync(command[0], [...command.slice(1), '-I', 'init.gradle', '-PengineSource=' + path.resolve(process.env.PYRION_ENGINE_SOURCE || '../Pyrion-Engine'), ...(process.argv.includes('--create') ? ['-PtestWithCreate'] : []), ...(process.argv.includes('--offline') ? ['--offline'] : []), '--no-configuration-cache', 'build', 'runGameTestServer', '--console=plain'], {
    cwd: scratch, env: {...process.env, PYRION_FIGHT_RIGID: rigid ? '1' : '0', PYRION_FIGHT_HABIT: habit ? '1' : '0',
        PYRION_FIGHT_BRACE: brace ? '1' : '0',
        PYRION_FIGHT_FULL: full ? '1' : '0', PYRION_FIGHT_MISS_GUARD: missGuard ? '1' : '0',
        PYRION_FIGHT_MISS_EEL: missEel ? '1' : '0', PYRION_EVADE_DELAY: String(delay), PYRION_FIGHT_ENCHANTED: enchanted ? "1" : "0", PYRION_FIGHT_CHASE: chase ? '1' : '0', PYRION_FIGHT_REINFORCED: reinforced ? '1' : '0', PYRION_FIGHT_DRIVEN: driven ? '1' : '0'}, stdio: ['ignore', fd, fd], windowsHide: true
});
fs.closeSync(fd);
if (result.error) throw result.error;
const text = fs.readFileSync(log, 'utf8');
for (const line of text.split(/\r?\n/)) {
    if (/EQUIPMENT |ELAN |SOVA seed=|CANYON seed=|TRANSITION totals seed=|ASCENT |OUTPOSTS seed=|DYNAMIC (win|habit|brace|control|miss-eel|miss-guard|core|skip) |LOSSA salvage=|HILLS seeds=|TANK_EDGE |TANK_CHECK |EXPEDITION |QUARRY |WILD landmarks=|WILD columns=|FIG brackets=|ORDER |TREES |ARCH visible |BEND |TRAIL lights=|TRAIL cells=|REGISTRY retired=|PLAN |FOREST retired_arena|STREAM |LANDING stage=0|WATERSHED |failed at|required tests|BUILD |错误:|error:/.test(line)) console.log(line);
}
const evidence = ["TANK_EDGE drained=6007 restored=144000 cells=27", "TANK_CHECK retired=27", "TANK_CHECK cells=27 total=150007 after=144000", gather ? "EXPEDITION upgraded=1 bearing=precision" : "QUARRY reward=1", "QUARRY center=", "WILD columns=7680", "FIG brackets=4 roots=6", "ARCH visible", "BEND passed", "TRAIL cells=", "TRAIL lights=1 stones=1 retired=6", 'REGISTRY retired=7 precision=1', 'PLAN below=', 'HILLS seeds=12 distinct=', 'STREAM water=', 'FOREST retired_arena=', 'LANDING stage=0', 'WATERSHED z=', 'required tests passed', 'BUILD SUCCESSFUL'];
// Measurements are compared in the review. Do not require defective behaviour to persist.
evidence.push('EQUIPMENT workshop cores=4 focus=2', 'EQUIPMENT swell=', 'EQUIPMENT anvil=minecraft:mending', 'EQUIPMENT anvil=minecraft:unbreaking',
    'EQUIPMENT landing=0 ', 'EQUIPMENT landing=1 ', 'EQUIPMENT tank=0 ', 'EQUIPMENT offhand=full ', 'EQUIPMENT spread=');
evidence.push('VEYRA biomes=7 entrances=3 span=247 patches=5');
evidence.push('ATLAS side=3072', 'REGIONS samples=4 drops=4');
evidence.push('ELAN seed=', 'SOVA seed=', 'CANYON seed=', 'TRANSITION totals seed=');
evidence.push('VEYRA forge=wake,arrows,thresholds,release victories=5 armor=4 bearing=250 table=1 armor_cores=4');
evidence.push('ASCENT MARLIN steps=', 'ASCENT GUARD steps=', 'ASCENT EEL steps=');
evidence.push('OUTPOSTS seed=', 'LOSSA salvage=2 trials=3 victories=6 payouts=3 personal=3 route=open conch=verified');
const fightHealth = {STAG: 320, FORGE: 555, MARLIN: 840, GUARD: 800, EEL: 800};
for (const [name, expectedHealth] of Object.entries(fightHealth)) {
    const miss = (missEel && name === 'EEL') || (missGuard && name === 'GUARD');
    const gear = full ? (reinforced ? 'full-reinforced' : 'full-driven')
        : miss ? 'steel' : enchanted ? "enchanted" : ['STAG', 'FORGE'].includes(name) ? 'diamond' : reinforced ? 'reinforced' : driven ? 'driven' : 'steel';
    const bracing = brace && (name === 'STAG' || name === 'GUARD');
    const label = bracing ? 'brace' : habit ? 'habit' : miss ? 'miss-' + name.toLowerCase() : chase ? 'control' : 'win';
    const summary = text.split(/\r?\n/).find(line => line.includes('DYNAMIC ' + label + ' ' + name + ' ') && line.includes('gear=' + gear + ' '));
    if (!summary)
        throw Error('Missing ' + name + ' (' + gear + ') in ' + log);
    const stats = Object.fromEntries(summary.split(/\s+/).filter(s => s.includes('=')).map(s => s.split('=')));
    if (+stats.maxBoss !== expectedHealth)
        console.warn(name + ' expected ' + expectedHealth + ' HP, got ' + stats.maxBoss + ' in ' + log);
    if (full) {
        const capacity = reinforced ? 1500 : 1000;
        const underwater = !['STAG', 'FORGE'].includes(name);
        const fuel = ['helmetFuel', 'swordFuel', 'shieldFuel'];
        if (stats.difficulty !== 'NORMAL' || +stats.armor !== (reinforced ? 22 : 20)
                || +stats.toughness !== (reinforced ? 16 : 12) || +stats.attack !== (reinforced ? 8.5 : 7.5)
                || +stats.reinforcedPieces !== (reinforced ? 6 : 0) || +stats.initialFuelEach !== capacity
                || fuel.some(k => !Number.isInteger(+stats[k]) || +stats[k] < 0 || +stats[k] > capacity)
                || +stats.helmetUsed !== capacity - +stats.helmetFuel || +stats.vials !== 0
                || (label === 'win' && !(+stats.hpHits > 0 && +stats.boss === 0 && +stats.hp > 0)))
            throw Error('Invalid full loadout or combat result for ' + name + ' in ' + log);
        if (underwater && !(+stats.minAir > 0 && +stats.helmetUsed > 0 && +stats.helmetUsed % 25 === 0
                && +stats.breathingTicks > 0 && +stats.breathingTicks <= +stats.t + 1))
            throw Error('Missing Tide helmet oxygen evidence for ' + name + ' in ' + log);
    }
    if (bracing) {
        const metrics = ['t', 'shieldTicks', 'blockingTicks', 'closeBlockingTicks', 'longestBlock', 'braceSwings',
            'swings', 'wounds', 'taken', 'bossLoss', 'blockingWounds', 'blockingLoss', 'hp', 'boss', 'low'];
        const outcome = +stats.boss <= 0 ? 'kill' : +stats.hp <= 0 ? 'death' : 'timeout';
        if (metrics.some(key => !Number.isFinite(+stats[key]) || +stats[key] < 0)
                || stats.chase !== 'false' || +stats.evades !== 0 || stats.result !== outcome
                || +stats.period !== 32 || +stats.braceSwings < 1 || +stats.braceSwings > +stats.swings
                || +stats.shieldTicks > +stats.t || +stats.blockingTicks > +stats.shieldTicks
                || +stats.closeBlockingTicks < 1 || +stats.closeBlockingTicks > +stats.blockingTicks
                || +stats.longestBlock < 10 || +stats.longestBlock > +stats.blockingTicks
                || +stats.blockingWounds > +stats.wounds || +stats.blockingLoss > +stats.taken
                || (+stats.blockingWounds > 0) !== (+stats.blockingLoss > 0))
            throw Error('Invalid brace trial for ' + name + ' in ' + log);
        if (!(+stats.wounds > 0 && +stats.bossLoss > 0 && +stats.taken >= +stats.bossLoss && +stats.low < 20))
            throw Error('No HP loss against sustained shield for ' + name + ' in ' + log);
    }
    if (habit) {
        const metrics = ['t', 'low', 'taken', 'wounds', 'period', 'habitTicks', 'strafeTicks',
            'habitSwings', 'habitHits', 'habitTaken', 'habitWounds', 'consecutiveBeats', 'counters', 'boss', 'hp'];
        const outcome = stats.killed === 'true' ? 'kill' : stats.died === 'true' ? 'death' : 'timeout';
        if (stats.pressure !== 'true' || stats.chase !== 'false' || stats.result !== outcome
                || stats.rigid !== String(rigid) || (rigid && +stats.evades !== 0)
                || stats.killed !== String(+stats.boss <= 0) || stats.died !== String(+stats.hp <= 0)
                || metrics.some(key => !Number.isFinite(+stats[key]) || +stats[key] < 0)
                || +stats.habitTicks < 1 || +stats.period < 1 || +stats.habitWounds > +stats.wounds
                || +stats.consecutiveBeats > +stats.habitSwings || +stats.habitTicks > +stats.t
                || +stats.habitHits > +stats.habitSwings || +stats.strafeTicks > +stats.habitTicks)
            throw Error('Incomplete habit trial for ' + name + ' in ' + log);
        if (rigid && full && (name === 'STAG' || name === 'GUARD')
                && !(+stats.strafeTicks > 0 && +stats.habitWounds > 0 && +stats.habitTaken > 0))
            throw Error('No damage during fixed circling for ' + name + ' in ' + log);
    }
    if (label === 'control' && !(stats.chase === 'true' && +stats.boss > 0 && ['death', 'timeout'].includes(stats.result)))
        throw Error('Chase must leave ' + name + ' alive in ' + log);
    if (name === 'GUARD') {
        if (!(+stats.coreBreaks >= 0 && +stats.coreDamage >= 0 && +stats.minutes >= 0 && +stats.low >= 0))
            throw Error('Missing GUARD metrics in ' + log);
        if (miss && !(+stats.skippedCore > 0 && stats.skippedFlood === 'true' && +stats.floods > 0
                && ['kill', 'death'].includes(stats.result))) throw Error('Incomplete missed core in ' + log);
    }
    if (name === 'EEL') {
        for (const key of ['shocks', 'rebounds', 'shockHits', 'reboundHits']) {
            if (!/^\d+$/.test(stats[key])) throw Error('Missing EEL ' + key + ' in ' + log);
        }
        if (miss) {
            const shock = +stats.missedShockLoss, rebound = +stats.missedReboundLoss;
            const lethalShock = stats.result === 'death' && shock > 0 && +stats.hp === 0;
            if (!(+stats.skippedCharge > 0 && stats.skippedShock === 'true' && +stats.shocks > 0
                    && ((stats.skippedRebound === 'true' && +stats.rebounds > 0) || lethalShock)
                    && shock >= 0 && rebound >= 0 && shock + rebound > 0 && shock + rebound <= +stats.taken + 0.001
                    && (shock === 0 || +stats.shockHits > 0) && (rebound === 0 || +stats.reboundHits > 0)
                    && ['kill', 'death', 'timeout'].includes(stats.result)))
                throw Error('No verified HP penalty from the deliberately missed charge in ' + log);
        }
    }
}
if (waterControls) {
    const trials = text.split(/\r?\n/).filter(s => /^DYNAMIC (win|habit|brace|control|miss-guard|miss-eel) (GUARD|EEL) /.test(s));
    for (const boss of ['GUARD', 'EEL']) {
        for (const strategy of ['NORMAL', 'CIRCLE', 'BRACE', 'MISS', 'CHASE']) {
            if (strategy === 'BRACE' && boss === 'EEL') continue;
            const rows = trials.filter(row => row.includes(' ' + boss + ' ') && row.includes(' strategy=' + strategy + ' '));
            const bad = () => { throw Error('Incomplete ' + boss + ' ' + strategy + ' in ' + log); };
            if (rows.length !== 1) bad();
            const stats = Object.fromEntries(rows[0].split(/\s+/).filter(s => s.includes('=')).map(s => s.split('=')));
            if (stats.gear !== 'steel' || !(+stats.t > 0 && +stats.taken >= 0)) bad();
            if (strategy === 'CIRCLE' && !(+stats.strafeTicks > 0 && stats.rigid === 'true' && +stats.evades === 0)) bad();
            if (strategy === 'BRACE' && !(+stats.blockingTicks > 0 && +stats.evades === 0)) bad();
            if (strategy === 'CHASE' && !(+stats.boss > 0 && ['death','timeout'].includes(stats.result))) bad();
            if (strategy === 'MISS' && !(boss === 'GUARD' ? stats.skippedFlood === 'true' && +stats.floods > 0 :
                    stats.skippedShock === 'true' && +stats.missedShockLoss + +stats.missedReboundLoss > 0)) bad();
        }
    }
}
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
