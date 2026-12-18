// Use the same 16 x 16 grid as the inventory icon. An outline pixel belongs
// to the icon only. The object gets its rim from the sides of the material.
const handViews = ['firstperson_righthand','firstperson_lefthand','thirdperson_righthand','thirdperson_lefthand'];

function halfDepth(key) {
    if (!key || key === ' ' || key === 'k') return 0;
    if (key === 'y') return .25;
    if ('wVvt'.includes(key)) return .375;
    if ('ghGH'.includes(key)) return .875;
    if (key === 'C') return 1;
    if ('ombj'.includes(key)) return .75;
    if ('ABLl'.includes(key)) return .625;
    return .5;
}

// Sprites sometimes use the outline to join the string to a nock or a
// limb to the stock. Restore only enclosed links with a neighbouring UV.
function links(rows) {
    return rows.map((row,y)=>row.map((key,x)=>{
        if (halfDepth(key)) return {key,x,y};
        if (key !== 'k') return null;
        for (const [dx,dy] of [[1,0],[0,1],[1,1],[1,-1]]) {
            const a = rows[y-dy]?.[x-dx];
            const b = rows[y+dy]?.[x+dx];
            if (halfDepth(a) && halfDepth(b)) {
                const sign = halfDepth(a) < halfDepth(b) ? -1 : 1;
                return {key:sign<0?a:b,x:x+sign*dx,y:y+sign*dy};
            }
        }
        return null;
    }));
}

function geometry(rows, liveSocket = false) {
    const elements = [];
    const cells = links(rows);
    const depth = (x,y) => halfDepth(cells[y]?.[x]?.key);
    const uv = (x,y) => [x,y,x+1,y+1];
    function face(x,y) {
        const sample = cells[y][x];
        const side = {texture:'#layer0',uv:uv(sample.x,sample.y)};
        if (liveSocket && sample.key === 'C') side.tintindex = 1;
        return side;
    }
    for (const [y,row] of rows.entries()) {
        for (const x of row.keys()) {
            const half = depth(x,y);
            if (!half) continue;
            const front = face(x,y);
            const faces = {north:front,south:front};
            if (half > depth(x-1,y)) faces.west = front;
            if (half > depth(x+1,y)) faces.east = front;
            if (half > depth(x,y-1)) faces.up = front;
            if (half > depth(x,y+1)) faces.down = front;
            elements.push({from:[x,15-y,8-half],to:[x+1,16-y,8+half],faces});

            // A single-pixel diagonal would meet only at a corner. Bridge just
            // that joint, recessed on both sides, with the adjoining material.
            for (const dx of [-1,1]) {
                if (depth(x+dx,y) || depth(x,y+1)) continue;
                const joint = Math.min(half,depth(x+dx,y+1));
                if (!joint) continue;
                const left = dx < 0 ? x-.5 : x+1;
                const side = dx < 0 ? 'west' : 'east';
                const rim = face(x+dx,y+1);
                elements.push({
                    from:[left,15-y,8-joint+.125],to:[left+.5,15.5-y,8+joint-.125],
                    faces:{north:rim,south:rim,up:rim,[side]:rim}
                });
            }
        }
    }
    return elements;
}

module.exports = {geometry, handViews};
