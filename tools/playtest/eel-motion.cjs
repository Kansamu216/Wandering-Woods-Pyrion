'use strict';
// node tools/playtest/eel-motion.cjs 631 633 [p0-...]
const fs = require('node:fs');
const path = require('node:path');

function rows(dir, name) {
    return fs.readFileSync(path.join(dir, name), 'utf8').trim().split(/\r?\n/).map(line => line.split(','));
}

function frameRate(dir) {
    const [header, ...frames] = rows(dir, 'frames.csv');
    const time = header.indexOf('t_ns');
    const duration = header.indexOf('duration_ns');
    let end = 0;
    for (const frame of frames) {
        const start = Number(frame[time]);
        const span = Number(frame[duration]);
        if (start !== end || !Number.isSafeInteger(span) || span <= 0)
            throw Error(dir + '/frames.csv 时间轴不连续或时长无效');
        end = start + span;
    }
    if (!frames.length) throw Error(dir + '/frames.csv 缺少帧');
    return (frames.length * 1e9 / end).toFixed(2);
}

function subtract(a, b) {
    return a.map((value, i) => value - b[i]);
}

function p95(values) {
    values.sort((a, b) => a - b);
    return values[Math.ceil(values.length * .95) - 1];
}

function analyze(arg) {
    if (!/^(p0-)?\d+$/.test(arg)) throw Error('无效编号 ' + arg);
    const id = arg.replace(/^p0-/, '');
    const dir = path.resolve(__dirname, '../../build/review/p0/p0-' + id, 'screenshots');
    const segments = new Map();
    const counts = new Map();
    const slip = new Map();
    const drift = new Map();
    // Each trace starts with the head, followed by all links in anatomical order.
    const samples = rows(dir, 'motion.csv');
    const links = (samples[0].length - 2) / 3 - 1;
    if (links !== 14 && links !== 20) throw Error(dir + '/motion.csv 需要 14 或 20 节');
    const nodes = links === 20 ? [2, 6, 10, 14] : [2, 6, 10];
    let previous, velocity, segment, start, key;

    for (const [index, row] of samples.entries()) {
        const move = row[0];
        const age = Number(row[1]);
        const coords = row.slice(2).map(Number);
        if (!move || coords.length !== (links + 1) * 3 || row.some(s => !s.trim()) ||
                !Number.isInteger(age) || !coords.every(Number.isFinite))
            throw Error(dir + '/motion.csv 无效行 ' + (index + 1));
        const points = Array.from({length: links + 1}, (_, i) => coords.slice(i * 3, i * 3 + 3));
        if (move !== previous?.move || age <= previous.age) {
            const count = (counts.get(move) || 0) + 1;
            counts.set(move, count);
            key = count === 1 ? move : move + count;
            segment = {speed: [], acceleration: []};
            segments.set(key, segment);
            if (move !== 'SHOCK' || previous?.move !== 'CHARGE') start = points;
        } else if (age !== previous.age + 1) {
            throw Error(dir + '/motion.csv 缺刻 ' + move + ' ' + age);
        }

        // Assign boundary jumps to the incoming move so a snap cannot disappear.
        if (previous) {
            const step = subtract(points[links], previous.points[links]);
            segment.speed.push(Math.hypot(...step));
            if (velocity) segment.acceleration.push(Math.hypot(...subtract(step, velocity)));
            velocity = step;

            // Horizontal head displacement perpendicular to the previous neck axis.
            if (previous.move === move && ['SWIM', 'ABYSS', 'HUNT', 'COIL'].includes(move)) {
                const [dx,,dz] = subtract(points[0], previous.points[0]);
                const [x,,z] = subtract(previous.points[0], previous.points[1]);
                const axis = Math.hypot(x, z);
                if (axis > 1e-8) {
                    if (!slip.has(key)) slip.set(key, {side: 0, length: 0});
                    const travel = slip.get(key);
                    travel.side += Math.abs(dx * z - dz * x) / axis;
                    travel.length += Math.hypot(dx, dz);
                }
            }
        }
        // Keep the same world-space reference through the CHARGE -> SHOCK transition.
        if (move === 'CHARGE' || move === 'SHOCK') {
            for (const link of nodes) {
                const distance = Math.hypot(...subtract(points[link + 1], start[link + 1]));
                drift.set(key, Math.max(drift.get(key) || 0, distance));
            }
        }
        previous = {move, age, points};
    }
    return {id, links, segments, slip, drift, fps: frameRate(dir)};
}

function summarize(args) {
    const runs = args.map(analyze);
    const keys = new Set(runs.flatMap(run => [...run.segments.keys()]));
    function line(label, field, format) {
        const cells = [];
        for (const key of keys) {
            if (!runs.some(run => run[field].has(key))) continue;
            const values = runs.map(run => run[field].has(key) ? format(run[field].get(key)) : '-');
            cells.push(key + '=' + values.join('/'));
        }
        console.log(label + '  ' + (cells.join(' ') || '-'));
    }
    console.log('批次与采样率  ' + runs.map(run => run.id + '(' + run.links + '节)=' + run.fps + 'fps').join(' / '));
    line('尾尖速度范围 格/刻', 'segments', ({speed}) => speed.length
        ? Math.min(...speed).toFixed(2) + '~' + Math.max(...speed).toFixed(2) : '-');
    line('尾尖加速度p95 格/刻²', 'segments', ({acceleration}) =>
        acceleration.length ? p95(acceleration).toFixed(3) : '-');
    line('巡游横滑占比', 'slip', ({side, length}) => length ? (100 * side / length).toFixed(1) + '%' : '-');
    line('电节最大漂移 格', 'drift', value => value.toFixed(4));
}

try {
    summarize(process.argv.length > 2 ? process.argv.slice(2) : ['631', '633']);
} catch (error) {
    console.error(error.message);
    process.exitCode = 1;
}