// Both models face north. One coordinate unit equals one Minecraft texel.
module.exports = function furnace({add, ring, moving, lit, kiln}) {
    const heat = lit ? 'hot_coal' : 'soot';
    const hot = lit ? 'ember' : 'hearth';
    function drum(mat, x, z, y, top, width, depth, corner, mark) {
        add(mat,x-width,y,z-depth+corner,x+width,top,z+depth-corner);
        add(mat,x-width+corner,y,z-depth,x+width-corner,top,z-depth+corner,mark);
        add(mat,x-width+corner,y,z+depth-corner,x+width-corner,top,z+depth);
    }
    if (kiln) {
        // White slip and oxblood bands on a belly kiln. The fuel grate is recessed.
        drum('basalt',24,16,0,3,23,15,4);
        drum('fired',17,16,3,6,15,14,4);
        drum('clay',17,16,6,14,14,12,4);
        add(heat,10,6,3,24,13,4);
        for (const x of [9,23]) add('hearth',x,6,1,x+2,13,3);
        for (const x of [12,15,18,21]) add('soot',x,6,2,x+1,10,3);
        add('fired',11,12,1,23,14,3);
        add('ivory_slip',13,13,3,21,14,4);
        drum('hearth',17,16,14,16,16,14,5);
        drum('fired',17,16,16,18,15,13,4);
        drum('ivory_slip',17,16,18,25,16,14,5,{north:'sigil_glaze'});
        drum('madder',17,16,25,27,16,14,5);
        drum('porcelain',17,16,27,30,15,13,4);
        drum('clay',17,16,30,32,13,11,4);
        add('loom',10,19,30,24,24,31);
        for (const z of [1,30]) {
            for (const x of [7,25]) add('madder',x,19,z,x+2,24,z+1);
        }
        for (const x of [0,33]) add('loom',x,19,12,x+1,24,20);
        // Smoke flue behind the separate loading throat.
        drum('fired',12,22,32,35,7,6,2);
        drum('clay',12,22,35,42,5,5,1);
        drum('ivory_slip',12,22,42,44,6,6,2);
        ring('hearth',6,44,16,18,47,28,2);
        add('soot',8,44,18,16,45,26);
        add('hearth',14,32,6,29,34,16);
        // Lower the operator-facing lip between two shoulders so the charge stays visible.
        function throat(mat, x, y, z, X, Y, middle) {
            add(mat,x,y,14,X,Y,16);
            add(mat,x,y,z+2,x+2,Y,14);
            add(mat,X-2,y,z+2,X,Y,14);
            add(mat,x,y,z,17,Y,z+2);
            add(mat,27,y,z,X,Y,z+2);
            if (middle > y) add(mat,17,y,z,27,middle,z+2);
        }
        throat('fired',13,34,4,30,37,35);
        throat('ivory_slip',12,37,3,31,39,37);

        add(hot,15,34,6,28,35,14);
        // Gravity chute ends over a sealed gauge on the right.
        add('hearth',32,27,10,41,28,16);
        add('fired',32,28,15,41,30,16);
        add('fired',32,28,10,33,30,11);
        add('fired',40,28,10,41,30,11);
        drum('basalt',40,15,3,6,7,10,3);
        drum('fired',40,15,6,8,6,9,3);
        drum('clay',40,15,8,20,5,8,2);
        drum('hearth',40,15,20,22,6,9,3);
        drum('ivory_slip',40,15,22,24,5,7,2);
        ring('fired',36,24,9,44,26,17,1);
        add('soot',38,9,6,42,19,7);
        for(let y=10;y<=18;y+=2) add('ivory_slip',42,y,6,43,y+1,7);
        // Exhaust of the receiver rises separately behind the chute.
        add('hearth',36,24,18,43,27,22);
        add('clay',37,27,18,42,34,22);
        add('ivory_slip',36,34,17,43,36,23);
        add('soot',37,36,18,42,37,22);
        add('fired',31,8,16,35,12,20);
        add('fired',20,6,28,28,11,32);
        add('hearth',0,6,6,3,10,10);
        add('hearth',46,6,6,48,10,10);
        add('hearth',45,8,7,46,10,10);
        add('hearth',32,32,12,38,33,18);
        add('hearth',34,30,12,37,32,16);
        return;
    }
    // Forged gantry: twin charcoal legs, red ceramic feed riser, moving dosing bell.
    drum('basalt',24,16,0,3,24,15,4);
    drum('indigo',24,16,3,6,22,13,3);
    drum('pewter',24,16,6,7,22,13,3);
    drum('basalt',24,16,7,11,22,13,3);
    add('soot',15,7,2,33,11,3);
    for(const x of [16,20,24,28]) add(heat,x,8,1,x+3,10,2);
    add('indigo',2,11,4,46,13,28);
    add('steel_edge',13,13,6,35,15,23);
    add('hearth',15,15,7,33,16,22);
    add(hot,17,16,8,31,17,21);
    for (const x of [4,36]) {
        add('pewter',x-1,13,7,x+9,16,25);
        add('indigo',x,16,9,x+8,32,24, x === 36 ? {east:'sigil_metal'} : undefined);
        add('basalt',x+1,16,7,x+7,32,9);
        add('steel_edge',x+3,16,6,x+5,32,7);
        for(const y of [17,28]) add('rolled_bronze',x,y,5,x+8,y+2,6);
        add('pewter',x-1,32,7,x+9,35,25);
        add('indigo',x,35,9,x+8,38,24);
        add('loom',x+1,32,6,x+7,35,7);
        add('steel_edge',x+2,38,12,x+6,40,21);
    }
    add('basalt',13,13,23,35,32,27);
    for (const x of [16,22,28]) add('indigo',x,17,22,x+4,31,23);
    add('indigo',13,32,6,35,36,26);
    add('indigo',16,30,7,32,32,21);
    add('pewter',12,36,7,36,38,25);
    drum('indigo',24,16,38,41,10,8,3);
    drum('madder',24,16,41,44,8,7,2);
    drum('steel_edge',24,16,44,45,9,8,2);
    ring('basalt',17,45,9,31,48,23,2);
    add('soot',19,45,11,29,46,21);
    add('steel_edge',18,29,9,30,30,19);
    // Axle at the left front. The intake at right rear feeds a protected red line.
    add('indigo',1.5,4,4,2,12,12);
    add("indigo",.55,30,6,4,31.5,21);
    add("copper",1.1,31.5,9,4,32,18);
    add('pewter',46,4,20,48,12,28);
    add('madder',39,13,28,43,32,30);
    add('pewter',38,31,25,44,34,28);
    add('madder',24,33,26,38,35,28);
    add('madder',35,33,25,38,35,26);
    for(const y of [15,24]) add('indigo',38,y,27,44,y+2,28);
    add('pewter',17,11,0,31,12,4);
    for(const x of [17,30]) add('indigo',x,12,0,x+1,13,4);
    moving.push(['indigo',18,23,8,30,25,20],
        ['die_face',17,22,7,31,23,21],['madder',19,21,9,29,22,19],['steel_edge',22,20,12,26,21,16],
        ['rolled_bronze',20,23,7,28,25,8], ['indigo',23,23,6,25,25,7]);
};
