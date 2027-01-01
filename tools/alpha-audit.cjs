'use strict';
// Run after Gradle build. No game, downloads or third-party Node packages needed.
const fs = require('node:fs');
const path = require('node:path');
const {execFileSync} = require('node:child_process');
process.chdir(path.resolve(__dirname, '..'));
const resources = 'src/main/resources/';
const assets = 'assets/pyrion/';
const data = 'data/pyrion/';
const read = file => fs.readFileSync(file, 'utf8').replace(/^\uFEFF/, '');
const files = dir => fs.readdirSync(dir, {recursive:true, withFileTypes:true})
    .filter(entry => entry.isFile()).map(entry => path.relative('.', path.join(entry.parentPath, entry.name)).replaceAll('\\', '/'));
const failed = new Set();
const retired = /kiln_(base|chimney|hood|outlet|wide)|OutletBlock|KilnShapes|boatyard|ferry_?crab|mooring_?post|pyrion_?enricher|advanced_?enricher/i;
const version = read('gradle.properties').match(/^mod_version=(\S+)/m)[1];
const jar = `build/libs/pyrion-${version}.jar`;
const entries = new Set(execFileSync('jar', ['tf', jar], {encoding:'utf8'}).trim().split(/\r?\n/));
const required = new Set([
    'META-INF/MANIFEST.MF', 'META-INF/neoforge.mods.toml',
    'LICENSE', 'LICENSE-ASSETS.md', 'ASSETS.md', 'THIRD_PARTY_NOTICES.txt',
    'TEMPLATE_LICENSE.txt', 'dev/kansamu/pyrion/Pyrion.class', 'dev/kansamu/pyrion/PyrionClient.class',
    'dev/kansamu/fx/FxPulse.class', 'dev/kansamu/fx/FxFields.class',
    'dev/kansamu/fx/minecraft/FxFieldShader.class', 'assets/pyrion/shaders/core/tide_field.json',
    'assets/pyrion/shaders/core/tide_field.vsh', 'assets/pyrion/shaders/core/tide_field.fsh',
    'dev/kansamu/fx/FxCurve.class', 'dev/kansamu/fx/FxBatch.class', 'dev/kansamu/fx/FxMotion.class',
    'dev/kansamu/fx/FxEmitter.class', 'dev/kansamu/fx/minecraft/FxRadiance.class',
    'dev/kansamu/fx/minecraft/FxSurface.class', 'assets/pyrion/textures/fx/radiance.png',
    'assets/pyrion/fx_motion/battle/duet.json',
    'dev/kansamu/fx/FxClip.class', 'dev/kansamu/fx/FxBudget.class',
    'dev/kansamu/fx/minecraft/FxLibrary.class', 'dev/kansamu/fx/minecraft/FxCanvas.class',
    'pyrion.mixins.json', 'pyrion.opencl.mixins.json', 'data/curios/tags/item/belt.json', 'data/pyrion/curios/entities/player.json',
    'data/pyrion/curios/slots/belt.json',
    'data/curios/tags/item/necklace.json', 'data/pyrion/curios/slots/necklace.json',
    'data/curios/tags/item/bracelet.json', 'data/pyrion/curios/slots/bracelet.json',
    'data/kaleidoscope_cookery/tags/block/heat_source_blocks_without_lit.json'
]);
const resource = /^(?:assets\/(?:minecraft|pyrion)\/[\w./-]+\.(?:json|png|mcmeta|ogg|nbt)|assets\/pyrion_journal\/lang\/[a-z_]+\.json|data\/(?:minecraft|pyrion|c)\/[\w./-]+\.(?:json|nbt)|pack\.mcmeta|META-INF\/accesstransformer\.cfg)$/;
const development = /GameTest|Survey|NaturalWorld|CreateSteelLine|DebugCommand|_test\.nbt$|world_preset\/flat\.json$|(?:^|\/)(?:\.|docs\/|downloads\/)/i;
for (const name of entries) {
    if (name.endsWith('/')) continue;
    const projectClass = /^dev\/kansamu\/(?:boss|fx|pyrion)\/[\w$/]+\.class$/.test(name);
    const mesh = /^assets\/pyrion\/models\/[\w./-]+\.(?:obj|mtl)$/.test(name);
    const soundCredit = /^META-INF\/pyrion-audio\/(?:daily|field)\/(?:[\w-]+\.txt|index\.csv)$/.test(name);
    const allowed = required.has(name) || projectClass || resource.test(name) || mesh || soundCredit;
    if (!allowed || retired.test(name) || development.test(name)) failed.add(`Unexpected JAR entry ${name}`);
}
if (!/modId="flywheel"\s+type="optional"/.test(read("src/main/templates/META-INF/neoforge.mods.toml"))) failed.add("Flywheel must be optional");
for (const name of required) {
    if (!entries.has(name)) failed.add(`Missing from JAR ${name}`);
}
const localGenerators = ['tools/workshop-models.cjs', 'tools/sail-assets.cjs'].filter(file => fs.existsSync(file));
const engineVersion = read('gradle.properties').match(/^engine_version=(\S+)/m)[1];
const engineJar = `.gradle/pyrion-api/maven/dev/kansamu/engine/pyrion-engine/${engineVersion}/pyrion-engine-${engineVersion}.jar`;
const embedded = new Set(execFileSync('jar', ['tf', engineJar], {encoding:'utf8'}).trim().split(/\r?\n/)
    .filter(name => !name.endsWith('/') && /^(dev\/kansamu\/(boss|fx)\/|assets\/pyrion\/shaders\/)/.test(name)));
for (const name of embedded) if (!entries.has(name)) failed.add('Missing engine file ' + name);
for (const name of entries) if (!name.endsWith('/') && /^dev\/kansamu\/(boss|fx)\//.test(name) &&
    (!embedded.has(name) || name.includes('/fx/gl/'))) failed.add('Unexpected engine file ' + name);
for (const file of [...files('src/main/java'), ...localGenerators]) {
    if (retired.test(file) || retired.test(read(file))) failed.add(`Retired reference ${file}`);
}
const documents = new Map();
for (const file of files(resources)) {
    const key = file.slice(resources.length);
    if (development.test(key) || key.endsWith('.bbmodel')) continue;
    if (!entries.has(key)) failed.add(`Unpackaged resource ${key}`);
    if (!key.endsWith('.json')) continue;
    const text = read(file);
    if (retired.test(key) || retired.test(text)) failed.add(`Retired resource ${key}`);
    documents.set(key, JSON.parse(text));
}
const under = prefix => [...documents.keys()].filter(name => name.startsWith(prefix));
const locales = ['zh_cn', 'en_us', 'zh_tw', 'ja_jp', 'fr_fr'];
function placeholders(value) {
    let index = 0;
    return [...value.matchAll(/%(?:(\d+)\$)?s|%%/g)]
        .map(([token, explicit]) => token === '%%' ? '%' : explicit ?? String(++index))
        .sort().join(',');
}
function checkTranslations(namespace) {
    const languages = locales.map(locale => {
        const file = `assets/${namespace}/lang/${locale}.json`;
        const lang = documents.get(file);
        if (!lang || !Object.keys(lang).length) failed.add('Missing or empty ' + file);
        return lang ?? {};
    });
    const keys = new Set(languages.flatMap(lang => Object.keys(lang)));
    for (const key of keys) {
        const isJournal = /^(manual|journal|guide)\.pyrion\./.test(key);
        if (isJournal !== (namespace === 'pyrion_journal')) {
            failed.add('Misplaced translation in ' + namespace + ' ' + key);
        }
        const expected = placeholders(languages[0][key] ?? '');
        languages.forEach((lang, index) => {
            const text = lang[key];
            if (!text?.trim() || text.includes('\\n') || placeholders(text) !== expected) {
                failed.add(`Translation ${locales[index]} ${key}`);
            }
        });
    }
    return keys;
}
const gameKeys = checkTranslations('pyrion');
const journalKeys = checkTranslations('pyrion_journal');
function link(source, target) {
    if (!entries.has(target)) failed.add(`${source} -> ${target}`);
}
function visit(node, callback) {
    if (node && typeof node === 'object') {
        for (const [key,value] of Object.entries(node)) {
            if (typeof value === 'string' && value.startsWith('pyrion:')) callback(key, value.slice(7), node);
            else visit(value, callback);
        }
    }
}
const sounds = documents.get(assets+'sounds.json');
for (const [event, definition] of Object.entries(sounds)) {
    if (definition.subtitle && !gameKeys.has(definition.subtitle)) failed.add('Missing subtitle '+event);
    for (const sound of definition.sounds) {
        const name = typeof sound === 'string' ? sound : sound.name;
        if (sound.type !== 'event' && name.startsWith('pyrion:')) link(event, assets+'sounds/'+name.slice(7)+'.ogg');
    }
}
const models = under(assets+'models/');
for (const file of under(assets+'fx/')) {
    for (const layer of documents.get(file)) {
        if (layer.sprite.startsWith('pyrion:')) link(file, `${assets}textures/${layer.sprite.slice(7)}.png`);
    }
}
for (const file of under(assets+'particles/')) {
    for (const sprite of documents.get(file).textures) {
        if (sprite.startsWith('pyrion:')) link(file, `${assets}textures/particle/${sprite.slice(7)}.png`);
    }
}
const blocks = under(assets+'blockstates/');
const checkedMeshes = new Set();
function checkMesh(file, mesh) {
    link(file, mesh);
    if (checkedMeshes.has(mesh) || !fs.existsSync(resources+mesh)) return;
    checkedMeshes.add(mesh);
    for (const [,library] of read(resources+mesh).matchAll(/^mtllib\s+(\S+)/gm)) {
        const material = path.posix.join(path.posix.dirname(mesh), library);
        link(mesh, material);
        if (!fs.existsSync(resources+material)) continue;
        for (const [,sprite] of read(resources+material).matchAll(/^map_Kd\s+pyrion:(\S+)/gm)) {
            link(material, assets+'textures/'+sprite+'.png');
        }
    }
}
for (const file of [...models, ...blocks]) {
    const doc = documents.get(file);
    visit(doc, (key,id,node) => {
        if (key === 'model' && node.loader === 'neoforge:obj') checkMesh(file, assets+id);
        else if (key === 'model' || key === 'parent') link(file, `${assets}models/${id}.json`);
    });
    for (const value of Object.values(doc.textures || {})) {
        if (typeof value === 'string' && value.startsWith('pyrion:')) link(file, `${assets}textures/${value.slice(7)}.png`);
    }
}
for (const id of ['kiln_core', 'pyrion_blast_furnace']) {
    const variants = documents.get(assets+'blockstates/'+id+'.json').variants;
    if (Object.keys(variants).length !== 144) failed.add('Extra furnace states '+id);
    for (let cell=0; cell<18; cell++) for (const facing of ['north','east','south','west']) {
        for (const lit of [true,false]) {
            if (!variants[`cell=${cell},facing=${facing},lit=${lit}`]) failed.add('Missing furnace state '+id);
        }
    }
}
const unlocked = new Set();
for (const file of under(data+'advancement/')) {
    const doc = documents.get(file);
    for (const recipe of doc.rewards?.recipes || []) {
        if (!recipe.startsWith('pyrion:')) continue;
        link(file, data+'recipe/'+recipe.slice(7)+'.json');
        unlocked.add(recipe.slice(7));
    }
    if (doc.parent?.startsWith('pyrion:')) link(file,data+'advancement/'+doc.parent.slice(7)+'.json');
    for (const field of ['title','description']) {
        const key = doc.display?.[field]?.translate;
        if (key && !gameKeys.has(key)) failed.add(`Missing text ${key}`);
    }
}
const recipes = under(data+'recipe/');
const loot = under(data+'loot_table/');
for (const file of [...recipes, ...loot]) {
    const doc = documents.get(file);
    if (doc.type.startsWith('minecraft:') && file.startsWith(data+'recipe/') && !unlocked.has(file.slice((data+'recipe/').length,-5))) failed.add(`Missing recipe unlock ${file}`);
    visit(doc, (key,id,node) => {
        if (key === 'item' || key === 'id' || key === 'name' && node.type === 'minecraft:item') link(file, `${assets}models/item/${id}.json`);
        if (key === 'block') link(file, `${assets}blockstates/${id}.json`);
    });
}
for (const file of under(data+'worldgen/structure_set/')) visit(documents.get(file), (key,id) => {
    if (key === 'structure') link(file, `${data}worldgen/structure/${id}.json`);
});
console.log({json:documents.size, blocks:blocks.length, models:models.length, locales:locales.length, translations:gameKeys.size, journal:journalKeys.size, recipes:recipes.length, unlocked:unlocked.size, loot:loot.length, issues:failed.size});
if (failed.size) {
    console.error([...failed].join('\n'));
    process.exitCode = 1;
}
