// Run from the project root with node tools/workshop-models.cjs.
// Model space: one unit per texel, north faces the operator.
const fs = require('node:fs');
const assets = 'src/main/resources/assets/pyrion/';
const directions = ['north', 'east', 'south', 'west', 'up', 'down'];
const axes = [0, 1, 2];
const assemblyOnly = process.argv.includes('--assembly');
if (!assemblyOnly) require('./river-drive.cjs');
require('./canopy-textures.cjs');
const materials = new Set(fs.readdirSync(assets + 'textures/block/forge'));
const partsPath = assets + 'models/block/workshop/';
fs.mkdirSync(partsPath, { recursive: true });
function save(file, data) {
    fs.writeFileSync(file, JSON.stringify(data, null, 2) + '\n');
}

const rigs = [];
function build(id, width, depth, height, lit) {
    const kiln = id === 'kiln_core';
    const steel = id === 'pyrion_blast_furnace';
    const assembly = id === 'assembly_table';
    const parts = [];
    const moving = [];
    const ram = [];
    function add(mat, x, y, z, X, Y, Z, mark) {
        parts.push({mat, from:[x,y,z], to:[X,Y,Z], mark});
    }
    function ring(mat, x, y, z, X, Y, Z, border) {
        add(mat,x,y,z,X,Y,z+border);
        add(mat,x,y,Z-border,X,Y,Z);
        add(mat,x,y,z+border,x+border,Y,Z-border);
        add(mat,X-border,y,z+border,X,Y,Z-border);
    }
    function port(center, y) {
        add('copper',center-4,y-4,29,center+4,y+4,30);
        for (const x of [center-3,center+2]) add('steel_edge',x,y-3,30,x+1,y+3,32);
        for (const h of [y-3,y+2]) add('steel_edge',center-2,h,30,center+2,h+1,32);
        add('indigo',center-2,y-2,30,center+2,y+2,31);
    }
    if (assembly) {
        require('./assembly-model.cjs').frame(add, port, lit);
    } else if (kiln || steel) {
        require('./furnace-models.cjs')({add, ring, moving, lit, kiln});
    } else {
        // Open drop hammer. Only the left trestle rises past the work surface.
        // The right billet rests on a separate dark, horned anvil.
        for (const x of [3, 14, 26, 37]) {
            add('bark', x, 0, 4, x+7, 6, 28);
            add('lashing', x, 6, 4, x+7, 7, 28);
        }
        for (const z of [3,12,21]) {
            add('wood', 1, 7, z, 47, 10, z+8, z === 3 ? {north:'sigil_wood'} : undefined);
        }
        add('copper', 21, 4, 26, 26, 7, 29);
        port(24, 7);
        for (const z of [6,20]) {
            add('basalt', 3, 10, z, 17, 13, z+6);
            add('wood', 5, 13, z, 15, 22, z+6);
            add('madder', 5, 22, z, 15, 24, z+6);
            add('bark', 6, 24, z, 14, 26, z+6);
            add('copper', 8, 26, z, 12, 27, z+6);
        }
        add('reed', 6, 21, 5, 12, 27, 6);
        add('steel_edge', 7, 22, 4, 11, 26, 5);
        add('madder', 8, 23, 3, 10, 25, 4);
        add('indigo', 23, 10, 8, 42, 12, 24);
        add('steel_edge', 26, 12, 10, 39, 13, 22);
        add('basalt', 28, 13, 11, 37, 16, 21);
        add('indigo', 23, 16, 9, 42, 18, 23);
        add('steel_edge', 23, 18, 9, 43, 19, 23);
        add('steel_edge', 43, 17, 11, 46, 19, 21);
        add('steel_edge', 46, 18, 13, 48, 19, 19);
        for (const z of [5,25]) {
            add('hide', 18, 10, z, 33, 11, z+2);
            add('copper', 33, 10, z-1, 37, 12, z+3);
        }
        // Two weighted cloth ends hang over the apron. The wrist pin levels the die at contact.
        for (const x of [5,35]) {
            add('loom',x,3,2,x+8,10,3);
            add('madder',x+1,2,2,x+7,3,3);
            add('stud',x+3,1,2,x+5,2,3);
        }
        add('madder',5,14,5,15,19,6);
        add('indigo',4,13,4,16,14,6);
        add('stud',8,15,4,12,17,5);
        // An open fork supports the cross pin. The heel and haft move as one.
        add('steel_edge',7,22,12,11,26,13);
        add('steel_edge',7,22,19,11,26,20);
        add('bark',6,26,6,8,27,12);
        add('bark',12,26,6,14,27,12);
        moving.push(
            ['bark',2,22,14,14,26,18], ['indigo',1,21,13,2,27,19],
            ['copper',2,26,14,5,27,18], ['copper',2,21,14,5,22,18],
            ['steel_edge',7,22,13,11,26,14], ['steel_edge',7,22,18,11,26,19],
            ['wood',14,22,14,27,26,18], ['bark',14,21,14,27,22,18],
            ['reed',14,26,14,27,27,18]);
        for(const z of [13,18]) {
            moving.push(['lashing',14,21,z,17,27,z+1], ['madder',17,22,z,23,24,z+1],
                ['copper',23,21,z,25,27,z+1],['indigo',25,21,z,27,27,z+1]);
        }
        // Broad forged face, recessed inlay, wrought cheeks, bronze wedge and poll.
        ram.push(['die_face',28,19,11,37,21,21], ['indigo',26,21,10,39,22,13],
            ['indigo',26,21,19,39,22,22],['indigo',27,21,13,39,22,19],
            ['indigo',27,22,10,38,28,22], ['rolled_bronze',26,28,10,38,29,22],
            ['indigo',27,29,11,37,30,21],['steel_edge',28,30,12,36,31,20],
            ['reed',30,31,14,34,32,18], ['madder',38,23,12,39,27,20]);
        for(const z of [9,22]) {
            ram.push(['copper',27,22,z,29,28,z+1], ['copper',36,22,z,38,28,z+1],
                ['steel_edge',29,22,z,36,23,z+1], ['bark',29,24,z,36,28,z+1],
                ['loom',30,25,z===9?8:23,35,28,z===9?9:24]);
        }
    }
    if (!lit && ram.length) {
        const pieces = ram.map(([material, ...bounds]) =>
            '        new Part("' + material + '", ' + bounds.join(', ') + ')').join(',\n');
        rigs.push('    static final Part[] RAM = {\n' + pieces + '\n    };');
    }
    if (!lit && moving.length) {
        const name = steel ? 'BELL' : 'HAMMER';
        const pieces = moving.map(([material, ...bounds]) =>
            '        new Part("' + material + '", ' + bounds.join(', ') + ')').join(',\n');
        rigs.push('    static final Part[] ' + name + ' = {\n' + pieces + '\n    };');
    }
    const shell = parts.length;
    if (assembly) require('./assembly-model.cjs').rest(add);
    for (const box of moving.concat(ram)) add(...box);
    // Resting bellows and side drive in the inventory view.
    if (steel) {
        add("steel_edge", .8, 22.7, 6, 2.9, 24, 20);
        for (let y=24; y<30; y+=2) {
            add("mill_wine", .72, y, 7, 2.75, y+1, 19);
            add("indigo", 1.05, y+1, 7.75, 2.6, y+2, 18.25);
        }
        add("steel_edge", 0, 7, 7, .45, 9, 9);
        add("copper", .95, 7, 7, 1.4, 11, 9);
        add("steel_edge", .45, 10, 7.5, .9, 16, 8.5);
        add("steel_edge", .45, 16, 7.5, .9, 17, 11.5);
        add("steel_edge", .45, 17, 10.5, .9, 22.7, 11.5);
    }
    const bounds = [width*16,height*16,depth*16];
    for (const [i,box] of parts.entries()) {
        if (!materials.has(box.mat+'.png')) throw Error(box.mat);
        if (axes.some(k=>box.from[k]<0 || box.to[k]>bounds[k] || box.from[k]>=box.to[k])) throw Error(JSON.stringify(box));
        for (const prev of parts.slice(0,i)) {
            if (axes.every(k=>Math.min(box.to[k],prev.to[k])>Math.max(box.from[k],prev.from[k]))) {
                throw Error(id+' overlap '+JSON.stringify([prev,box]));
            }
        }
    }
    function makeModel(boxes, origin, scale) {
        const textures = {particle:'pyrion:block/forge/basalt'};
        const elements=[];
        for (const box of boxes) {
            const from=axes.map(k=>Math.max(0,box.from[k]-origin[k]));
            const to=axes.map(k=>Math.min(scale===1?16:bounds[k],box.to[k]-origin[k]));
            if (axes.some(k=>from[k]>=to[k])) continue;
            const faces={};
            for (const [i,side] of directions.entries()) {
                const k=[2,0,2,0,1,1][i];
                const high=[false,true,true,false,true,false][i];
                if (high?to[k]+origin[k]!==box.to[k]:from[k]+origin[k]!==box.from[k]) continue;
                const span=axes.map(k=>to[k]-from[k]);
                const u=Math.min(16,span[k===0?2:0]);
                const v=Math.min(16,span[k===1?2:1]);
                faces[side]={texture:'#'+box.mat,uv:[0,0,u,v]};
            }
            // Keep a single print continuous when its face straddles model cells.
            for (const [side, texture] of Object.entries(box.mark ?? {})) {
                if (!faces[side]) continue;
                if (!materials.has(texture + '.png')) throw Error(texture);
                const horizontal = side === 'east' ? 2 : 0;
                const uv = (axis, edge) => 16 * (box.to[axis] - origin[axis] - edge[axis])
                    / (box.to[axis] - box.from[axis]);
                textures[texture] = 'pyrion:block/forge/' + texture;
                faces[side] = {texture: '#' + texture, uv: [uv(horizontal,to), uv(1,to), uv(horizontal,from), uv(1,from)]};
            }
            textures[box.mat]='pyrion:block/forge/'+box.mat;
            const point=p=>axes.map(k=>+(scale===1?p[k]:8+(p[k]-bounds[k]/2)*scale).toFixed(4));
            elements.push({from:point(from),to:point(to),faces});
        }
        return {parent:'minecraft:block/block',textures,elements};
    }
    const variants={};
    const shapes=[];
    const count=width*depth*height;
    for (let cell=0;cell<count;cell++) {
        const name=id+'_'+cell+(lit?'_lit':'');
        if (cell<count) {
            const origin=[cell%width,Math.floor(cell/(width*depth)),Math.floor(cell/width)%depth].map(n=>16*n);
            const model=makeModel(parts.slice(0,shell),origin,1);
            if (!model.elements.length) {
                // The swinging hammer and the sail tips occupy cells with no fixed shell.
                model.elements = [];
            }
            if (!lit && (kiln || steel || assembly)) {
                const boxes=model.elements.map(e=>[...e.from,...e.to]);
                if (!boxes.length) throw Error('No selection surface at '+name);
                shapes.push('        {'+boxes.map(b=>'{'+b.join(',')+'}').join(', ')+'}');
            }
            save(partsPath+name+'.json',model);
        }
        for (const [angle,dir] of directions.slice(0,4).entries()) {
            const model='pyrion:block/workshop/'+name;
            const key='cell='+cell+',facing='+dir+',lit='+lit;
            variants[key]={model,y:angle*90};
        }
    }
    if (shapes.length) {
        const prefix='src/main/java/dev/kansamu/pyrion/';
        const template=fs.readFileSync(prefix+'ForgeShapes.java','utf8');
        const className=assembly?'AssemblyShapes':kiln?'RetortShapes':'ForgeShapes';
        const java=template.replace('class ForgeShapes','class '+className)
            .replace('new VoxelShape[SteelFurnaceBlock.CELLS]', 'new VoxelShape[BOXES.length]')
            .replace(/BOXES = \{[\s\S]*?\n    \};/,'BOXES = {\n'+shapes.join(',\n')+'\n    };');
        fs.writeFileSync(prefix+className+'.java', java);
    }
    if (!lit) {
        const model = makeModel(parts,[0,0,0],16/Math.max(...bounds));
        // The inventory model supports 22.5 degree rotations. Raise the complete
        // hammer about its cross-pin so the die clears the anvil in the silhouette.
        if (ram.length) {
            for (const element of model.elements.slice(shell)) {
                element.rotation = {origin:[3,8,8], axis:'z', angle:22.5};
            }
        }
        const size = assembly ? .82 : kiln ? .74 : steel ? .73 : .81;
        const gui = {rotation:[assembly ? 17 : 21, 207, 0], scale:[size,size,size]};
        if (ram.length) gui.translation = [0,1.1,0];
        model.display = {gui};
        save(assets+'models/item/'+id+'.json',model);
        console.log(id, count,'cells',shell,'shell cuboids',moving.length+ram.length,'animated pieces');
    }
    return variants;
}
for (const [name,w,d,h] of [['assembly_table',4,2,3],['kiln_core',3,2,3],['pyrion_blast_furnace',3,2,3],['forging_table',3,2,3]]) {
    if (assemblyOnly && name !== 'assembly_table') continue;
    const variants={...build(name,w,d,h,false),...build(name,w,d,h,true)};
    save(assets+'blockstates/'+name+'.json',{variants});
}

if (assemblyOnly) return;
const source = 'src/main/java/dev/kansamu/pyrion/WorkshopParts.java';
fs.writeFileSync(source, [
    'package dev.kansamu.pyrion;', '',
    '/** Generated by tools/workshop-models.cjs from the same parts as the inventory models. */',
    'final class WorkshopParts {',
    '    record Part(String material, int x, int y, int z, int maxX, int maxY, int maxZ) {}',
    ...rigs, '}', ''
].join('\n'));
