const fs = require('node:fs');
const path = require('node:path');
const kit = require('./collector-kit.cjs');
const root = path.join(__dirname, '../src/main/resources');
function write(name, value) {
    const file = path.join(root, name + '.json');
    fs.mkdirSync(path.dirname(file), {recursive:true});
    fs.writeFileSync(file, JSON.stringify(value, null, 2) + '\n');
}
const assets = 'assets/pyrion/';
const data = 'data/pyrion/';
function model(name, boxes, dx=0, dy=0, dz=0) {
    const textures = {particle:'pyrion:block/forge/'+boxes[0][0]};
    const elements = boxes.map(([m,x,y,z,X,Y,Z]) => {
        textures[m] = 'pyrion:block/forge/'+m;
        const faces = {};
        for (const face of ['north','south','east','west','up','down']) faces[face] = {texture:'#'+m,uv:[0,0,16,16]};
        if (name.startsWith('mist_duct') && m === 'willow_beam') {
            textures.lined_bore = 'pyrion:block/forge/lined_bore';
            faces.north.texture = '#lined_bore';
            if (name === 'mist_duct') faces.south.texture = '#lined_bore';
        }
        return {from:[x+dx,y+dy,z+dz],to:[X+dx,Y+dy,Z+dz],faces};
    });
    write(assets+'models/block/'+name,{parent:'minecraft:block/block',textures,elements});
}
// One fitting per junction. Straight runs have a continuous bore and a single binding.
function linkModels(name,wood,band,core) {
    const beam=[wood,6,6,0,10,10,16];
    const wrap=[band,5.5,5.5,7,10.5,10.5,9];
    model(name,[beam,wrap]);
    model(name+'_joint',[[core,5,5,5,11,11,11]]);
    model(name+'_arm',[[wood,6,6,0,10,10,3],[band,5.625,5.625,3,10.375,10.375,5]]);
    const multipart=[];
    const rotations=[{x:90},{x:270},{},{y:180},{y:270},{y:90}];
    const straight=new Map([[3,{x:90}],[12,{}],[48,{y:90}]]);
    const junctions=Array.from({length:65},(_,i)=>i).filter(i=>!straight.has(i));
    function add(values,model,rotation) {
        multipart.push({when:{links:values.join('|')},apply:{model:'pyrion:block/'+model,...rotation}});
    }
    for(const [mask,rotation] of straight) add([mask],name,rotation);
    add(junctions,name+'_joint',{});
    rotations.forEach((rotation,index)=>add(junctions.filter(mask=>mask & (1<<index)),name+'_arm',rotation));
    write(assets+'blockstates/'+name,{multipart});
}
linkModels('sail_spar','mill_oak','lashing','ironwood');
linkModels('mist_duct','willow_beam','mill_wine','sage_wrap');
model('sail_joint', [['mill_oak',6.5,6.5,0,9.5,9.5,6],['lashing',6,6,2,10,10,4],['ironwood',6,6,6,10,10,7.5]]);
function sailName(mask) {
    return mask ? 'sail_canvas_'+mask : 'sail_canvas';
}
// Resolve the embroidery once. Each texel has one owner and each exposed hem
// has one edge, including the corners where three materials meet.
function canvas(mask, boxes) {
    const pixels = Array.from({length:16},()=>Array(16));
    for (const box of [...boxes].sort((a,b)=>a[6]-b[6])) {
        const [,x,y,,X,Y] = box;
        for(let row=y;row<Y;row++) pixels[row].fill(box,x,X);
    }
    const elements=[];
    const textures={particle:'pyrion:block/forge/mill_linen'};
    for (const [material] of boxes) textures[material]='pyrion:block/forge/'+material;
    for(let y=0;y<16;y++) for(let x=0;x<16;x++) {
        const box=pixels[y][x];
        if (!box) continue;
        let X=x+1, Y=y+1;
        while(X<16 && pixels[y][X]===box) X++;
        while(Y<16 && pixels[Y].slice(x,X).every(value=>value===box)) Y++;
        for(let row=y;row<Y;row++) pixels[row].fill(null,x,X);
        const [material,left,bottom,,right,top]=box;
        const u=value=>16*(value-left)/(right-left);
        const v=value=>16*(top-value)/(top-bottom);
        const texture='#'+material;
        const faces={
            north:{texture,uv:[16-u(X),v(Y),16-u(x),v(y)]},
            south:{texture,uv:[u(x),v(Y),u(X),v(y)]}
        };
        if(x===0 && !(mask&1)) faces.west={texture,uv:[0,16-Y,2,16-y]};
        if(X===16 && !(mask&2)) faces.east={texture,uv:[0,16-Y,2,16-y]};
        if(y===0 && !(mask&4)) faces.down={texture,uv:[x,0,X,2]};
        if(Y===16 && !(mask&8)) faces.up={texture,uv:[x,0,X,2]};
        elements.push({from:[x,y,7.5],to:[X,Y,8.5],faces});
    }
    write(assets+'models/block/'+sailName(mask),{parent:'minecraft:block/block',textures,elements});
}
for (let mask=0; mask<16; mask++) {
    const boxes=[['mill_linen',0,0,7.5,16,16,8.5]];
    function weave(material,x,y,w,h,layer) {
        const depth=.5+layer*.1;
        boxes.push([material,x,y,8-depth,x+w,y+h,8+depth]);
    }
    // Continuous hems on exposed edges, with stepped chevrons at the ends.
    for (const right of [false,true]) {
        if (mask & (right?2:1)) continue;
        weave('mill_sage',right?13:0,0,3,16,1);
        weave('ironwood',right?15:0,0,1,16,2);
        for(const y of [3,11]) weave('mill_hemp',right?14:0,y,2,2,3);
    }
    for (const top of [false,true]) {
        if (mask & (top?8:4)) continue;
        const edge = (dist,h)=>top?16-dist-h:dist;
        weave('mill_wine',0,edge(0,3),16,3,4);
        weave('mill_hemp',0,edge(0,1),16,1,5);
        for(let i=0;i<2;i++) {
            weave('mill_wine',4+i,edge(3+i,1),8-i*2,1,4);
            weave('mill_hemp',6+i,edge(2+i,1),4-i*2,1,5);
        }
        weave('mill_wine',7,edge(5,1),2,1,4);
    }
    if(mask===15) {
        for(let row=0;row<7;row++) {
            const width=7-2*Math.abs(row-3);
            weave('mill_sage',8-width,1+2*row,width*2,2,1);
            if(width>=3) weave('mill_hemp',10-width,1+2*row,width*2-4,2,2);
            if(width>=5) weave('mill_wine',12-width,1+2*row,width*2-8,2,3);
        }
    } else if((mask&12)===12 && (mask&3)!==0) {
        const x=(mask&1)?11:3;
        weave('mill_sage',x,0,2,16,1);
        weave('mill_wine',x-1,6,4,4,2);
        weave('mill_hemp',x,7,2,2,3);
    }
    canvas(mask,boxes);
}
model('sail_hub', [...kit.core,['ironwood',-4,-4,-9,4,4,-8.1],['pyrion',-2,-2,-9.2,2,2,-9],['steel_edge',-3,-3,8,3,3,8.5]],8,8,8);
const precision = JSON.parse(fs.readFileSync(path.join(root,assets+'models/block/sail_hub.json'),'utf8'));
precision.textures.mill_sage = 'pyrion:block/forge/copper';
write(assets+'models/block/precision_sail_hub', precision);
// The same faceted model is drawn in hand, in the inventory and in the world.
write(assets+'models/block/mist_still',{textures:{particle:'pyrion:block/forge/mill_oak'},elements:[]});
write(assets+'models/block/mist_still_item',{
    parent:'minecraft:builtin/entity',textures:{particle:'pyrion:block/forge/mill_oak'},
    display:{
        gui:{rotation:[24,210,0],scale:[.83,.83,.83]},
        ground:{translation:[0,3,0],scale:[.4,.4,.4]},
        fixed:{rotation:[0,180,0],scale:[.85,.85,.85]},
        thirdperson_righthand:{rotation:[60,180,0],translation:[0,3,0],scale:[.45,.45,.45]},
        firstperson_righthand:{rotation:[0,210,0],scale:[.55,.55,.55]}
    }
});
const names = {
    precision_sail_hub:['精制富集轴承','Precision Sail Bearing',null,1],
    sail_hub:['富集轴承','Enrichment Bearing',['CPC','SXS','CPC'],1],
    sail_spar:['帆骨','Sail Spar',[' S ',' P ',' S '],4],
    sail_canvas:['集风帆布','Collector Canvas',['SWS','SFS'],4],
    mist_duct:['燃素雾导管','Mist Duct',['PPP','CCC'],6],
    mist_still:['燃素凝结室','Mist Condenser',['CCC','S S',' T '],1]
};
const keys={C:'copper_ingot',P:'#planks',X:'pyrion:pyrion_crystal',S:'stick',W:'#wool',F:'pyrion:tough_thread',T:'terracotta'};
for(const [name,[zh,en,pattern,count]] of Object.entries(names)) {
    const id='pyrion:'+name;
    const block='pyrion:block/'+name;
    let variants={'':{model:block}};
    if(name==='sail_hub' || name==='precision_sail_hub') {
        variants={};
        for(const [facing,x,y] of [['north',0,0],['east',0,90],['south',0,180],['west',0,270],['up',270,0],['down',90,0]]) {
            variants['facing='+facing]={model:block,x,y};
        }
    }
    if(name==='sail_canvas') {
        const multipart=[];
        for(const [axis,rotation,negative,positive] of [
            ['z',{},{},{y:180}], ['x',{y:90},{y:270},{y:90}], ['y',{x:90},{x:90},{x:270}]
        ]) {
            for(let mask=0;mask<16;mask++) {
                multipart.push({when:{axis,join:String(mask)},apply:{model:'pyrion:block/'+sailName(mask),...rotation}});
            }
            multipart.push({when:{axis,mount:'1|3'},apply:{model:'pyrion:block/sail_joint',...negative}});
            multipart.push({when:{axis,mount:'2|3'},apply:{model:'pyrion:block/sail_joint',...positive}});
        }
        write(assets+'blockstates/'+name,{multipart});
    } else if(name!=='mist_duct' && name!=='sail_spar') write(assets+'blockstates/'+name,{variants});
    const item = {parent:block+(name==='mist_still'?'_item':'')};
    if (name !== 'mist_still') {
        const [pitch,yaw,size] = name.endsWith('_hub') ? [24,210,.63]
            : name === 'sail_canvas' ? [14,201,.87] : [24,238,.91];
        item.display = {gui:{rotation:[pitch,yaw,0],scale:[size,size,size]}};
    }
    write(assets+'models/item/'+name,item);
    const conditions=[{condition:'minecraft:survives_explosion'}];
    if(name==='mist_still') conditions.push({condition:'minecraft:block_state_property',block:id,properties:{top:'false'}});
    write(data+'loot_table/blocks/'+name,{type:'minecraft:block',pools:[{rolls:1,conditions,entries:[{type:'minecraft:item',name:id}]}]});
    if (!pattern) continue; // Precision bearings are forged.
    const key={};
    for(const ch of pattern.join('').trim()) if(ch!==' ') {
        const k=keys[ch];
        key[ch]=k.startsWith('#')?{tag:'minecraft:'+k.slice(1)}:{item:k.includes(':')?k:'minecraft:'+k};
    }
    write(data+'recipe/'+name,{type:'minecraft:crafting_shaped',pattern,key,result:{id,count}});
}
for(const [i,locale] of ['zh_cn','en_us'].entries()) {
    const file=assets+'lang/'+locale;
    const lang=JSON.parse(fs.readFileSync(path.join(root,file+'.json'),'utf8').replace(/^\uFEFF/,''));
    for(const [name,labels] of Object.entries(names)) lang['block.pyrion.'+name]=labels[i];
    const messages={invalid:['先在轴承正面放帆骨并连接帆布，半径最多 8 格，轴长最多 12 格，合计最多 192 件','Attach a spar and canvas. Max radius 8, depth 12, 192 parts.'],blocked:['请检查 %s 处的空间与权限','Check clearance and access at %s'],ready:['已组装 · %s 片帆布 · 负载 %s','Assembled · %s sails · load %s'],edit:['帆架已复位，可以改搭','Sail frame restored for editing']};
    messages.stopped=['已停转 · 负载 %s · 检查轴承背面的动力','Stopped · load %s · Check rear drive'];
    messages.disconnected=['请用燃素雾导管从轴承侧面连接凝结室','Connect the bearing side to a condenser with mist ducts'];
    messages.full=['凝结室空间不足，请检查出液口','Condenser full · Check liquid output'];
    messages.obstruction=['帆架受阻 · 请清空 %s，清除后自动恢复','Rotor obstructed at %s · Clear to resume'];
    messages.unloaded=['帆架跨入未加载区块，等待区块加载','Waiting for rotor chunks to load'];
    messages.progress=['帆布 %s 片 · 浓度 %s%% · 本批 %s%% · %s mB','%s sails · %s%% concentration · %s%% complete · %s mB'];
    messages.example=['创造模式潜行右键空富集轴承，装上示例帆架','Creative: sneak-use an empty enrichment bearing to fit sample sails'];
    for(const [key,value] of Object.entries(messages)) lang['pyrion.sail.'+key]=value[i];
    write(file,lang);
}
