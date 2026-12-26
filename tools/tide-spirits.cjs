// Original 128px material atlas for LossaSpiritModel, four tiles per row.
const fs = require('node:fs');
const zlib = require('node:zlib');
const {root} = require('./field-pixels.cjs');
function chunk(type, bytes) {
    const part = Buffer.alloc(12 + bytes.length);
    part.writeUInt32BE(bytes.length);
    part.write(type, 4);
    bytes.copy(part, 8);
    part.writeUInt32BE(zlib.crc32(part.subarray(4,-4)), 8 + bytes.length);
    return part;
}
function mix(a,b,f) {
    return [16,8,0].reduce((c,k) => c*256+Math.round(((a>>k)&255)*(1-f)+((b>>k)&255)*f),0);
}
for (const deep of [false,true]) {
    const gold = deep ? 0x9aebff : 0xffb543, sea = deep ? 0x3260cf : 0x13c1b6;
    const dark = deep ? 0x14163e : 0x103c55, gem = deep ? 0x53faff : 0xffeb88;
    const masks = deep ? ['KKKKKK','AKKKKA','KKKKKK','KKKKKK','AKKKKA','BGKKGB']
                       : ['PPPPPP','PGKKGP','KKKKKK','KKKKKK','BKKKKB','PGKKGP'];
    const ink = {K:dark,G:gold,B:sea,E:gem,P:0xf3faf6,A:0x68bfff};
    for (const glow of [false,true]) {
        const data = Buffer.alloc(128*513), header=Buffer.alloc(13);
        header.writeUInt32BE(128); header.writeUInt32BE(128,4); header[8]=8; header[9]=6;
        for(let y=0;y<48;y++) for(let x=0;x<128;x++) {
            const tile = (x>>5)+4*Math.floor(y/24), u=x%32, v=y%24;
            const grain = ((u*29+v*51+(u^v)*3)%23)/23;
            const stripe = (u+Math.round(1.3*Math.sin(.72*v)))%5===1;
            const edge = u%4===0;
            let c, light = false;
            switch(tile) {
                case 0: {
                    const key = u>=6 && u<12 && v>=6 && v<12 ? masks[v-6][u-6] : 'K';
                    light=key==='E'; c=ink[key]; break;
                }
                case 1: c=mix(deep?0x75bcfa:0x69a9bb,0xfffff5,.32+grain*.42);break;
                case 2: c=mix(dark,sea,.09+.3*grain+(stripe?.18:0));break;
                case 3: c=mix(deep?0x4562af:0xb85426,gold,.52+.43*grain); if(edge)c=mix(c,0xffffeb,.43); break;
                case 4: c=mix(gem,0xffffff,grain*.83); light=true;break;
                case 5: c=mix(sea,deep?0x78faff:0x92fff5,grain*.25+(stripe?.45:.05)); break;
                case 6: c=mix(deep?0x3448c4:0x058998,0x97ffff,Math.min(.95,.06*v+(stripe?.25:.06))); light=stripe&&v>4; break;
                case 7: c=mix(0x0b1a39,dark,grain); break;
            }
            if(!glow || light) data.writeUInt32BE(c*256+255, y*513+1+4*x);
        }
        fs.writeFileSync(root+'textures/entity/tide_spirit_'+(deep?'depth':'surge')+(glow?'_glow':'')+'.png',
            Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',header),
                chunk('IDAT',zlib.deflateSync(data)),chunk('IEND',Buffer.alloc(0))]));
    }
}
