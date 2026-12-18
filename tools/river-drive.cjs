// Geometry in axle-local coordinates. X points along the positive world axis.
const fs = require('node:fs');
const zlib = require('node:zlib');
const assets = 'src/main/resources/assets/pyrion/';
function chunk(type, bytes) {
    const buffer = Buffer.alloc(bytes.length + 12);
    buffer.writeUInt32BE(bytes.length);
    buffer.write(type, 4);
    bytes.copy(buffer, 8);
    buffer.writeUInt32BE(zlib.crc32(buffer.subarray(4, -4)), buffer.length - 4);
    return buffer;
}
// Mineral pigments. Discontinuous streaks follow the wood and the woven border.
function pigment(name, palette, woven) {
    const pixels = Buffer.alloc(16 * 49);
    let seed = 8734;
    const rand = () => (seed = seed * 16807 % 2147483647) / 2147483647;
    for (let y = 0; y < 16; y++) {
        let tone = 2;
        for (let x = 0; x < 16; x++) {
            if (rand() < .36) tone = Math.floor(rand() * 3) + 1;
            let index = y % 8 === 7 ? 0 : y % 8 === 0 ? 3 : tone;
            if (woven) {
                const chevron = Math.abs(x % 8 - 4);
                index = y % 8 === chevron + 1 ? 4 : y % 8 === chevron + 2 ? 0 : tone;
            }
            pixels.writeUIntBE(parseInt(palette[index], 16), y * 49 + x * 3 + 1, 3);
        }
    }
    const header = Buffer.from([0,0,0,16,0,0,0,16,8,2,0,0,0]);
    const png = Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',header),chunk('IDAT',zlib.deflateSync(pixels)),chunk('IEND',Buffer.alloc(0))]);
    fs.writeFileSync(assets+'textures/block/forge/'+name+'.png',png);
}
pigment('river',['293441','374965','475b78','596d86']);
pigment('reed',['6b452a','946338','ae8146','cb9f5d']);
pigment('wave_band',['232f3c','35465e','43556f','536580','dac79e'],true);
pigment('madder',['48232b','6d3236','873c3e','994c43']);
pigment('loom',['44232f','622f3b','783747','893f4a','dab87c'],true);
pigment('fern', ['263e28','405d35','547647','739254']);
pigment('flax', ['ab854c','dcc590','e6d4a5','f7e5bd']);
pigment('braid', ['304428','485f30','577442','77934a','ebc571'],true);
const shaft = [
    ['wood',-8,-2,-2,8,2,2], ['rolled_bronze',-7,-2.5,-2.5,-5,2.5,2.5],
    ['rolled_bronze',5,-2.5,-2.5,7,2.5,2.5], ['lashing',-2,-2.3,-2.3,2,2.3,2.3],
    ['ivory_slip',-5,2,-1,-2,2.3,1], ['indigo',2,2,-1,5,2.3,1]
];
const crank = [
    ['wood',-8,-2,-2,-1,2,2],shaft[1],['indigo',-1,-2,-2,1,6,2],
    ['reed',1,-1,-1,2,1,1],['copper',1,3.5,-1.5,2,6.5,1.5],
    ['steel_edge',2,-.65,-.65,2.42,.65,.65],
    ['reed',-1.18,1.4,-.44,-1,4.5,.44]
];
// The sleeve turns freely on the offset pin. X is the axle and the grip rests at Y=5.
const grip = [
    ['lashing',2.25,4,-1,7,6,1],['madder',7,3.75,-1.25,7.7,6.25,1.25],
    ['copper',2,3.75,-1.25,2.25,6.25,1.25],['steel_edge',7.7,4.4,-.6,8,5.6,.6],
    ['ivory_slip',2.7,5.25,-1.16,3.6,5.8,-1]
];
const hub = [shaft[0],shaft[1],shaft[2],['bark',-4,-4,-4,4,4,4],
    ['reed',-5,-3.5,-3.5,-4,3.5,3.5],['reed',4,-3.5,-3.5,5,3.5,3.5]];
// Paired cheeks carry an open scoop. The lower lip and trailing lip have different heights.
const bucket = [
    ['wood',-1.5,3.8,-1.4,1.5,15,1.4],['lashing',-2,10,-1.8,2,12,1.8],
    ['reed',-3.5,13,-1.6,3.5,15,1.6], ['river',-4,15,-5,4,17,5],
    ['wood',-4,17,-5,4,22,-3.5],['reed',-4,17,3.5,4,19,5],
    ['ivory_slip',-4,22,-5,4,23,-3.5]
];
for (const x of [-6,4]) {
    bucket.push(['bark',x,14,-5.79,x+2,16,5.79], ['river',x,16,-5,x+2,21,5],
        ['reed',x,21,-5,x+2,22,5]);
    const outside=x<0?-6.5:6;
    bucket.push(['wave_band',outside,16,-4,outside+.5,21,4]);
    bucket.push(['copper',outside,14.5,-.85,outside+.5,15.8,.85]);
    const strap = x < 0 ? -2.65 : 2.65;
    bucket.push(['bark',strap-.6,17,-5.3,strap+.6,22,-5],
        ['copper',strap-.43,19.1,-5.56,strap+.43,20.25,-5.3]);
}
bucket.push(['ivory_slip',-1.55,8.9,-1.47,1.55,9.5,1.47]);
// Open mortised cage. The three keyed rotors run inside the rails with a half-pixel clearance.
const cage = [['indigo',-3,-3,-3,3,3,3]];
for (const x of [-8, 5]) for (const z of [-8, 5]) {
    cage.push(['bark',x,-7,z,x+3,7,z+3]);
    for (const y of [-8,7]) cage.push(['copper',x,y,z,x+3,y+1,z+3]);
}
for (const y of [-7.75,5.75]) for(const edge of [-7.75,5.75]) {
    cage.push(['wood',-5,y,edge,5,y+2,edge+2]);
    cage.push(['wood',edge,y,-5,edge+2,y+2,5]);
}
const spindle = [];
for (const sign of [-1,1]) {
    const axle = (mat,x,X,h) => spindle.push([mat,sign>0?x:-X,-h,-h,sign>0?X:-x,h,h]);
    axle('indigo',3,4.4,2.6);
    axle('reed',4.4,5.6,3.1);
    axle('wood',5.6,7.25,2.25);
    axle('die_face',7.25,8,1.8);
    for (const tooth of [-4.4,3.1]) {
        const a = sign>0 ? 4.4 : -5.6;
        spindle.push(['copper',a,tooth,-1,a+1.2,tooth+1.3,1],
            ['copper',a,-1,tooth,a+1.2,1,tooth+1.3]);
    }
}
const groups = {shaft,crank,grip,hub,bucket,cage,spindle};
// Cull only a face fully covered by one solid in this rigid group. The sleeve
// and the eccentric shaft, for example, can move independently at their seam.
function exposedFaces(piece, group) {
    // Match Direction.ordinal() in WorkshopFaces.bit.
    const normals = [[1,-1],[1,1],[2,-1],[2,1],[0,-1],[0,1]];
    let mask = 0;
    for (const [index,[axis,sign]] of normals.entries()) {
        const plane = piece[axis + (sign > 0 ? 4 : 1)];
        const hidden = group.some(other => {
            if (piece === other) return false;
            const low = other[axis + 1], high = other[axis + 4];
            if (sign > 0 ? low > plane || high <= plane : low >= plane || high < plane) return false;
            return [0,1,2].every(k => k === axis ||
                other[k+1] <= piece[k+1] && other[k+4] >= piece[k+4]);
        });
        if (!hidden) mask |= 1 << index;
    }
    return mask;
}
const arrays = Object.entries(groups).map(([name,boxes]) => {
    const rows = boxes.map(piece => {
        const [mat,...bounds] = piece;
        return '        new Piece(Pyrion.id("block/forge/'+mat+'"), '+bounds.map(v=>v+'f').join(', ')+', '+exposedFaces(piece, boxes)+')';
    });
    return '    static final Piece[] '+name.toUpperCase()+' = {\n'+rows.join(',\n')+'\n    };';
});
fs.writeFileSync('src/main/java/dev/kansamu/pyrion/RiverParts.java',[
    'package dev.kansamu.pyrion;', '', '// Generated from tools/river-drive.cjs.',
    'final class RiverParts {',
    '    record Piece(net.minecraft.resources.ResourceLocation material, float x, float y, float z, float X, float Y, float Z, int faces) {}',
    ...arrays,'}',''].join('\n'));
function item(name, boxes, scale) {
    const textures={particle:'pyrion:block/forge/wood'};
    const elements=boxes.map(([mat,x,y,z,X,Y,Z,angle])=>{
        textures[mat]='pyrion:block/forge/'+mat;
        const point=p=>p.map(n=>+(8+n*scale).toFixed(4));
        const faces={};
        for(const side of ['up','down','north','south','west','east']) {
            const end=side==='west'||side==='east';
            faces[side]={texture:'#'+mat,uv:[0,0,end?Z-z:X-x,side==='up'||side==='down'?Z-z:Y-y]};
        }
        return {from:point([x,y,z]),to:point([X,Y,Z]),faces,
            rotation:angle?{origin:[8,8,8],axis:'x',angle}:undefined};
    });
    fs.writeFileSync(assets+'models/block/'+name+'.json',JSON.stringify({parent:'minecraft:block/block',textures,elements},null,2)+'\n');
}
const wheel=hub.slice();
for(let i=0;i<8;i++) for(const [mat,x,y,z,X,Y,Z] of bucket) {
    let a=y,b=z,c=Y,d=Z;
    for(let j=0;j<Math.floor(i/2);j++) [a,b,c,d]=[-d,a,-b,c];
    wheel.push([mat,x,a,b,X,c,d,i%2*45]);
    if(Math.hypot(Math.max(Math.abs(y),Math.abs(Y)),Math.max(Math.abs(z),Math.abs(Z)))>24) throw Error('wheel clearance');
}
item('water_wheel',wheel,1/3);
item('drive_shaft',shaft,1);
item('hand_crank',crank.concat(grip),1);
const gearbox = cage.slice();
for(const piece of spindle) {
    const [mat,x,y,z,X,Y,Z]=piece;
    gearbox.push(piece,[mat,y,x,z,Y,X,Z],[mat,z,y,x,Z,Y,X]);
}
item('gearbox',gearbox,1);
module.exports=groups;
