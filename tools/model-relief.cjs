// Reapply after generating the workshop models. Only raised surfaces with clearance get a relief.
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../src/main/resources/assets/pyrion/models');
const directions = ['west','east','down','up','north','south'];
const round = n => Math.round(n*10000)/10000;
function box(from,to,texture,skip,uv) {
    const faces = {};
    for (const face of directions) if (face !== skip) faces[face] = {texture,uv};
    return {from:from.map(round),to:to.map(round),faces};
}
function clear(model,part) {
    return !model.elements.some(other => !other.rotation && other.from.every((v,i) =>
        v < part.to[i]-.001 && other.to[i] > part.from[i]+.001));
}
function trim(model,name) {
    const vessel = name.includes('/vessel/');
    const pump = name.includes('/forge/');
    const timber = name.includes('sail_') || name.includes('drive_');
    const pipe = name.includes('pipe_');
    const panel = name.includes('/workshop/') || name.startsWith('item/');
    const materials = Object.keys(model.textures ?? {});
    const choose = keys => keys.find(k => materials.includes(k));
    const edge = choose(vessel ? ['slip','hide'] : pump ? ['steel_edge','clay'] : pipe ? ['lashing','fired']
        : timber ? ['mill_hemp','ivory_slip','lashing','sage_mat'] : ['lashing','copper','steel_edge','wood','stud','ivory_slip','rim','rock']);
    if (!edge) return [];
    const extra = [];
    for (const [index,face] of directions.entries()) {
        const axis = index >> 1, sign = index%2 ? 1 : -1;
        const sides = [0,1,2].filter(n=>n!==axis);
        const normal = directions[index^1];
        const candidates = [];
        for (const e of model.elements) {
            if (!e.faces[face] || e.rotation || e.to.some((v,i)=>v<=e.from[i]) || e.faces[face].cullface) continue;
            const surface = e.faces[face].texture;
            if (/glass|sigil|pyrion|glow|light|liquid|ember|grate/.test(surface)) continue;
            const plane = sign>0 ? e.to[axis] : e.from[axis];
            if (plane < .35 || plane > 15.65) continue;
            const size = e.to.map((n,i)=>n-e.from[i]);
            const [u,v] = size[sides[0]]>size[sides[1]] ? sides : sides.slice().reverse();
            if (size[u] < (pipe ? 4 : 5) || size[v] < (pipe ? .9 : 1.5)) continue;
            const from=e.from.slice(), to=e.to.slice();
            const rim = vessel ? .22 : .17;
            from[axis]=Math.min(plane,plane+sign*rim);
            to[axis]=Math.max(plane,plane+sign*rim);
            from[u]+=.65;
            to[u]-=.65;
            from[v]+=size[v]*(pipe ? .3 : .13);
            to[v]=from[v]+Math.min(size[v]*.35, panel ? .65 : .48);
            const strip = box(from,to,'#'+edge,normal);
            if (!clear(model,strip)) continue;
            const score = size[u] + Math.abs(plane-8)*3 + (surface==='#'+edge ? -6:0);
            candidates.push({strip,score,u,v});
        }
        const best = candidates.sort((a,b)=>b.score-a.score)[0];
        if (!best || !clear({elements:extra},best.strip)) continue;
        extra.push(best.strip);
        if (panel && best.strip.to[best.u]-best.strip.from[best.u]>7) {
            const {strip,u,v}=best;
            const from=strip.from.slice(), to=strip.to.slice();
            from[u]+=.48;
            to[u]=from[u]+1.32;
            from[v]=to[v];
            to[v]+= .62;
            const lock=box(from,to,'#'+edge,normal);
            if (to[v]<=16 && clear(model,lock) && clear({elements:extra},lock)) extra.push(lock);
        }
    }
    return extra;
}
function emboss(model) {
    const details=[];
    for (const e of model.elements) {
        if (!e.faces.north || !e.faces.south || Object.keys(e.faces).length>3) continue;
        const [x,y,z]=e.from;
        const [X,Y,Z]=e.to;
        if (X-x>1.01 || Y-y>1.01) continue;
        for (const side of ['north','south']) {
            const front=side==='north';
            const layer=box([x+.04,y+.04,front?z-.19:Z],[X-.04,Y-.04,front?z:Z+.19],
                '#layer0',front?'south':'north',e.faces[side].uv);
            if (clear(model,layer)) details.push(layer);
        }
    }
    return details;
}
function flora(name) {
    const stem = (from,to,key)=>box(from,to,'#'+key);
    switch(name) {
        case 'forest_cap': return [stem([4,11,6],[5.5,11.4,7.5],'gill'),stem([6,11,5],[7,11.4,6],'gill')];
        case 'forest_star': return [stem([7.45,6,7.45],[8.55,6.6,8.55],'gill')];
        case 'forest_coral': return [stem([3,4,5.25],[4,7,6.75],'leaf'),stem([3.1,7,5.35],[3.9,8.5,6.65],'petal')];
        case 'forest_spike': return [stem([3,9,5.35],[4,10.5,6.65],'petal'),stem([3.2,10.5,5.55],[3.8,11.4,6.45],'gill')];
        default: return [stem([3.5,.4,7.5],[5.5,1.25,9.5],'leaf'),stem([2.5,1.25,7.75],[4.5,2,9.25],'leaf')];
    }
}
// Keep details on the solid parts of the atlas. The lamp and the fruit skins also contain translucent pixels.
function accents(model,name) {
    const parts=[];
    function add(from,to,material,back,uv) {
        if (!model.textures[material]) throw Error(`${name}: ${material}`);
        const part=box(from,to,'#'+material,back,uv);
        if (clear(model,part) && clear({elements:parts},part)) parts.push(part);
    }
    const id=path.basename(name);
    if (id.startsWith('rain_cache_')) {
        const metal=model.textures.gild ? 'gild' : model.textures.copper ? 'copper' : 'frame';
        for (const x of [1.5,13.5]) {
            for (const y of [1.5,5.7]) add([x,y,1.7],[x+1,y+.85,2],metal,'south');
            add([x,4.3,14],[x+1,6.6,14.3],'frame','north');
        }
    } else if (id.startsWith('forge_seal')) {
        for (const y of [5.6,10.8]) {
            add([5.6,y,2.16],[10.4,y+.6,2.5],'rim','south');
            add([5.6,y,13.5],[10.4,y+.6,13.84],'rim','north');
            add([2.16,y,5.6],[2.5,y+.6,10.4],'rim','east');
            add([13.5,y,5.6],[13.84,y+.6,10.4],'rim','west');
        }
    } else if (id==='fig_cicada') {
        for (const x of [6.25,9.05]) {
            add([x,6.5,12.23],[x+.7,8.8,12.5],'olive','south');
            add([x,4.8,12.23],[x+.7,5.65,12.5],'gold','south');
        }
    } else if (id==='cicada_shell') {
        for (const x of [6.25,8.75]) add([x,7.68,12.57],[x+1,8.11,12.8],'edge','south');
    } else if (id==='apricot_bracket') {
        for (const x of [5.5,6.8,8.1]) add([x,2.55,8.1],[x+.5,3,12.6],'cap','up',[4,5,5,7]);
    } else if (id.startsWith('cave_lamp_')) {
        const rim=model.elements[1].faces.north.uv;
        for (const y of [3.4,9.05]) {
            add([5.6,y,4.72],[10.4,y+.55,5],'skin','south',rim);
            add([5.6,y,11],[10.4,y+.55,11.28],'skin','north',rim);
        }
    } else if (id.startsWith('husk_lamp')) {
        const lip=model.elements[1].faces.north.uv;
        for (const x of [6.3,9]) add([x,11.12,5.6],[x+.7,11.84,6],'skin','south',lip);
    } else if (id==='stranded_fruit' || id==='fruit_husk') {
        const vein=model.elements[8].faces.up.uv;
        add([2.2,2.75,9.7],[4.65,3,10.25],'skin','down',vein);
        add([11.5,2.75,8.7],[14.15,3,9.25],'skin','down',vein);
    } else if (id==='amber_tassel') {
        for (const x of [6.25,9]) add([x,6,5.15],[x+.75,9,5.5],'all','south',[1,1,3,4]);
    } else if (id.startsWith('sap_knot')) {
        add([5.6,12.65,13.55],[7.2,13.45,14],'bark','south');
        add([7.7,12.25,13.55],[9,13.15,14],'bark','south');
    } else if (id.startsWith('hanging_shoot_')) {
        add([2.9,10.35,5.1],[5,11,7.3],'leaves','up');
        add([10.4,9.4,9],[12.5,10,11],'leaves','up');
    } else if (id.startsWith('lantern_bed_')) {
        add([3,1,2.68],[5.1,1.6,3],'bark','south');
        add([10,1.45,2.68],[11.5,1.9,3],'bark','south');
    } else if (id==='clay_shell') {
        for (const x of [5.5,9.5]) add([x,3.5,6.25],[x+1,3.86,9.75],'shell','down',model.elements[2].faces.up.uv);
    } else if (name==='item/glowfruit' || name==='item/resonant_fruit') {
        for (const e of model.elements) {
            const face=e.faces.north;
            if (!face || !['#light','#honey','#leaf'].includes(face.texture)) continue;
            const [x,y,z]=e.from;
            add([x+.06,y+.06,z-.18],[e.to[0]-.06,e.to[1]-.06,z],face.texture.slice(1),'south',face.uv);
        }
    } else if (id==='sail_hub' || id==='precision_sail_hub') {
        for (const x of [2.6,12.25]) {
            for (const y of [2.6,12.25]) add([x,y,-.24],[x+1.15,y+1.15,0],'soot','south',[2,2,5,5]);
        }
    } else if (id==='sail_spar_arm' || id==='mist_duct_arm' || id==='mist_duct') {
        const collar=model.elements[1];
        const z=(collar.from[2]+collar.to[2])/2;
        const mat=collar.faces.up.texture.slice(1);
        const low=collar.from[1],high=collar.to[1];
        add([6,high,z-.36],[10,high+.25,z+.36],mat,'down',[0,0,8,2]);
        add([6,low-.25,z-.36],[10,low,z+.36],mat,'up',[0,0,8,2]);
    } else if (name==='item/kiln_core') {
        for (const x of [3.1,7.7667]) add([x,2.65,2.78],[x+.46,4,3],'ivory_slip','south');
    } else if (id==='glow_amber') {
        for (const [index,face] of directions.entries()) {
            const axis=index>>1;
            const from=[6.65,6.65,6.65], to=[9.35,9.35,9.35];
            from[axis]=index%2 ? 16.025 : -.35;
            to[axis]=index%2 ? 16.35 : -.025;
            add(from,to,'light',directions[index^1],[4,4,12,12]);
        }
    } else if (/^(bent_reed|cupleaf|fan_fern)/.test(id)) {
        // A shorter off-axis leaf cluster gives the crossed planes some volume from above.
        const leaf=structuredClone(model.elements[0]);
        leaf.rotation={origin:[8,0,8],axis:'y',angle:22.5};
        leaf.from=[1,0,6.8];
        leaf.to=[12,Math.round(leaf.to[1]*.63),6.8];
        parts.push(leaf);
    } else if (['crown_stone','shed_crown','grove_sill'].includes(id) || name==='item/pyrion_tank') {
        return trim(model,name);
    }
    return parts;
}
let files=0, boxes=0;
for (const local of fs.readdirSync(root,{recursive:true})) {
    const name=local.replaceAll('\\','/').replace(/\.json$/,'');
    if (!local.endsWith('.json')) continue;
    const file=path.join(root,local);
    let text=fs.readFileSync(file,'utf8');
    const model=JSON.parse(text);
    if (!model.elements?.length || model.elements.some(e=>e.name==='pyrion_relief')) continue;
    let pieces=accents(model,name);
    if (!pieces.length && name.endsWith('_held')) pieces=emboss(model);
    else if (name.startsWith('block/forest_')) pieces=flora(path.basename(name));
    else if (name.includes('sail_canvas')) {
        for(const e of model.elements) {
            if (e.from[1]!==0 && e.to[1]!==16 || e.faces.north?.texture!=='#mill_hemp') continue;
            if (e.to[0]-e.from[0]<8) continue;
            const y=e.from[1]===0 ? .28 : 15.28;
            pieces.push(box([2,y,7.3],[14,y+.44,7.5],'#mill_sage','south'));
            pieces.push(box([2,y,8.5],[14,y+.44,8.7],'#mill_sage','north'));
        }
    } else if (!pieces.length && /\/(workshop\/|vessel\/|forge\/|sail_|precision_|drive_|pyrion_pipe|gearbox|water_wheel|pyrion_blast|forging_table|kiln_core|hand_|mist_)/.test(name)) pieces=trim(model,name);
    if (!pieces.length) continue;
    if (name.includes('sail_canvas') && !model.textures.mill_sage) {
        text=text.replace('"textures": {','"textures": {\n    "mill_sage": "pyrion:block/forge/mill_sage",');
    }
    const added=pieces.map(piece=>JSON.stringify({name:'pyrion_relief',...piece})).join(',\n    ');
    const start=text.indexOf('[',text.indexOf('"elements"'));
    let depth=1,end=start+1;
    while(depth && end<text.length) {
        if(text[end]==='[') depth++;
        if(text[end]===']') depth--;
        end++;
    }
    const output=text.slice(0,end-1).trimEnd()+',\n    '+added+'\n  '+text.slice(end-1);
    if (JSON.parse(output).elements.length!==model.elements.length+pieces.length) throw Error(name);
    fs.writeFileSync(file,output);
    boxes+=pieces.length;
    files++;
}
console.log({files,boxes});
