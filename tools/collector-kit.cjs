// Prototype in texels, Y up. Core, bearing and rotor share a Z axis.
const parts = {};
function part(id, build) {
    const boxes = [];
    build((...box) => boxes.push(box));
    parts[id] = boxes;
}
const wood='ironwood', oak='mill_oak', rope='mill_hemp', red='mill_wine', green='mill_sage';
part('bearing', b => {
    b(wood,-8,-8,-4,8,8,4);
    for(const z of [-6,4]) b('pewter',-6,-6,z,6,6,z+2);
    b('steel_edge',-4,-4,-8,4,4,-6);
    b('steel_edge',-4,-4,6,4,4,8);
    b('soot',-2,-2,-8.2,2,2,-8);
    for (const x of [-8,6]) b('lashing',x,-8,-5,x+2,8,5);
    b('steel_edge',-8,-8,-7,8,-6,7);
});
part('core', b => {
    b(wood,-7,-6,-7,7,6,7);
    for(const y of [-8,6]) b(green,-8,y,-8,8,y+2,8);
    for(const x of [-8,7]) {
        b('sage_mat',x,-6,-5,x+1,6,5);
        b('mill_stitch',x-.1,-4,-4,x+1.1,4,4);
    }
    for(const z of [-8,7]) b('copper',-6,-6,z,6,6,z+1);
    b('soot',-3,-3,-8.1,3,3,-8);
    b(rope,-4,8,-4,4,8.5,4);
    b('pyrion',-2,8.5,-2,2,9,2);
});
part('spindle',b=>{
    b(oak,-2,-2,-6,2,2,8);
    b(wood,-5,-5,-6,5,5,0);
    b('copper',-4,-4,-7,4,4,-6);
    b('pyrion',-2,-2,-8,2,2,-7);
    b('braid',-3,-3,4,3,3,7);
});
// One panel per radial block. The second panel repeats the pattern and spar.
part('sail',b=>{
    b(wood,-1,0,-2,1,16,1);
    b('mill_linen',1,1,-1,10,15,0);
    for (const y of [0,15]) b(oak,1,y,-1,11,y+1,1);
    b(red,10,1,-1,12,15,0);
    b(green,1,10,-1.25,10,14,-1);
    for(const [x,y,w] of [[2,8,2],[4,6,2],[6,4,2],[8,2,2]]) b(red,x,y,-1.3,x+w,y+2,-1);
    b(rope,-1.4,12,-2.3,1.4,14,1.3);
    b(rope,9,14,-1.4,12,16,1.3);
});
part('duct',b=>{
    b('willow_beam',-3,-8,-3,3,8,3);
    for (const y of [-8,6]) b(wood,-4,y,-4,4,y+2,4);
    b('sage_wrap',-3.5,-2,-3.5,3.5,2,3.5);
    b(red,-1,-6,-3.1,1,6,-3);
});
part('chamber',b=>{
    for(const x of [-7,4]) for(const z of [-7,4]) b(wood,x,0,z,x+3,5,z+3);
    b('basalt',-8,3,-8,8,5,8);
    b('madder',-7,5,-7,7,11,7);
    b('wave_band',-7,11,-7,7,14,7);
    b('copper',-6,14,-6,6,15,6);
    b('pyrion',-4,15,-4,4,16,4);
    for (const x of [-7,5]) for(const z of [-6,4]) b('willow_beam',x,14,z,x+2,27,z+2);
    for(const [y,r,h,m] of [[17,1,2,'pyrion'],[19,2,3,'pyrion'],[22,3,2,'pyrion'],[24,2,2,'ember'],[26,5,1,'copper'],[27,8,2,green],[29,6,2,'sage_mat'],[31,4,1,wood]]) b(m,-r,y,-r,r,y+h,r);
    b(wood,-4,5,-8,4,12,-7);
    b('copper',-3,6,-9,3,11,-8);
    b('pyrion',-2,7,-9.2,2,10,-9);
    b(rope,-1,6,-9.3,1,8,-9.2);
});
module.exports=parts;
