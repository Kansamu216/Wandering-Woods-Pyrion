// North is the operator's side. Dimensions are in sixteenths of a block.
exports.finishes = function (draw, grain) {
    const walnut = [0x241924,0x341f24,0x442629,0x59312c,0x703c30,0x824934,0x995b3e,0xb97a51];
    const brass = [0x462a26,0x67402a,0x925731,0xad713d,0xc38b51,0xe7b66d,0xffda95];
    const red = [0x361927,0x521c2c,0x672334,0x7a293b,0x903743,0xa3484c];
    function timber(x, y) {
        // Growth rings curve around a single knot. Light and dark follow the same grain.
        const dx = x - 20, dy = y - 17;
        const r = dx*dx + 6*dy*dy;
        if (r < 13) return 1;
        const line = (y + Math.round(3*Math.exp(-r/140)) + (x > 26 && y < 7 ? 1 : 0)) % 16;
        return [5,4,4,3,2,4,5,4,3,3,4,4,5,3,2,3][line] + grain(x >> 2, line + 7) % 3 - 1;
    }
    draw('forge/walnut', walnut, timber, 32);
    draw('forge/blued', [0x171623,0x22212e,0x2b2a39,0x373847,0x464858,0x606271,0x807e81], (x,y) => {
        const n = grain((x+(y&3))>>2, (y>>1)+63) % 9;
        return [5,3,2,3,3,2,2,3,2,2,3,3,3,2,2,1][y%16] + (n<2 ? -1 : n>6 ? 1 : 0);
    }, 32);
    draw('forge/old_brass', brass, (x,y) => {
        const wear = grain(x>>1, y+47) % 11;
        return [5,4,3,2,2,3,3,2,3,4,3,2,2,3,2,1][y%16] + (wear<2 ? -1 : wear>8 ? 1 : 0);
    },32);
    const weave = (x,y) => 2 + grain(x, (y+(x&1))>>1)%2 + (x%6===0 ? 1 : 0);
    draw('forge/cochineal', red, weave,32);
    // Narrow prints have their own aspect ratios, independent of the square atlas tiles.
    draw('forge/quill_drawer', walnut, (x,row) => {
        const y = row >> 2;
        const edge = Math.min(x,31-x,y,7-y);
        if (edge === 0) return y===7 ? 1 : 6;
        if (edge === 1) return y===6 ? 5 : 2;
        return timber(x, y + (x>18 ? 1 : 0));
    },32);
    draw('forge/marquetry', [...walnut,...brass], (x,row) => {
        const y = row >> 2;
        if (y === 0 || y === 7) return y===0 ? 6 : 1;
        const reed = Math.min(x,31-x);
        if (reed === 1 || reed === 14) return 2;
        if (reed === 2 && (y === 3 || y === 4)) return 13;
        if (reed >= 4 && reed <= 12 && y===4) return 11;
        const leaf = (reed===6 || reed===10) && y===3 || (reed===5 || reed===9) && y===2;
        if (leaf || reed===8 && y===5) return 12;
        return 2 + grain(x>>1, y+9)%2;
    },32);
    draw('forge/quill_stile', walnut, (col,y) => {
        const x = col>>2;
        const edge = Math.min(x,7-x);
        if (edge===0) return x===0 ? 6 : 1;
        if (edge===1) return 2;
        if (Math.abs(y-15) + 3*edge === 10) return 6;
        return timber(y, x+17);
    },32);
    // Asymmetric quill embroidered on the centre of the apron, with a split vane.
    const pattern = [
        '..................',
        '---.---.---.---.--',
        '..................',
        '..............++..',
        '....+.......+##+..',
        '...+*+....+###*+..',
        '....+....+#.#*#+..',
        '........+#..*+#...',
        '.......###.*.#+...',
        '......+#..*+++....',
        '......+#.*...+....',
        '.....+#.*.+++.....',
        '.....+#*++....+...',
        '.....+*......+*+..',
        '.....*........+...',
        '....#.............',
        '...+....+#+.......',
        '..+....+.*.+......',
        '........+#+.......',
        '..................'
    ];
    draw('forge/quill_apron', [...red,0xae6c3d,0xd49c54,0xf3c779,0xffe6ad], (x,y) => {
        const u=Math.floor(x*24/32), v=Math.floor(y*20/32);
        const selvage = Math.min(u,23-u);
        if (selvage===0) return 0;
        if (selvage===1) return v%4===3 ? 3 : 6;
        const stitch=pattern[v][u-3];
        if (stitch && stitch!=='.') return ({'-':6,'+':7,'#':8,'*':9})[stitch];
        return weave(x,y) + (u===4 || u===18 ? 1 : 0);
    },32);
};

function cabinet(add,port) {
    for (const x of [3,42]) {
        // Inset plinths and raised-panel drawers with separate bail handles.
        add('blued',x,0,4,x+19,1.5,28);
        add('old_brass',x+.5,1.5,4.5,x+18.5,2,27.5);
        add('walnut',x+1,2,5,x+18,3,27);
        add('ironwood',x+.5,3,5,x+18.5,11,27);
        add('blued',x+.5,3,3,x+18.5,3.75,5);
        for (const stile of [x+.5,x+16]) {
            add('walnut',stile,3.75,3.25,stile+2.5,11,5, {north:'quill_stile'});
            for (const y of [4,9.75]) add('old_brass',stile+.15,y,3,stile+2.35,y+.55,3.25);
        }
        for (const y of [4,7.5]) {
            add('walnut',x+3.25,y,3.5,x+15.75,y+3.25,5,{north:'quill_drawer'});
            for (const pin of [x+7.5,x+10.75]) {
                add('blued',pin-.2,y+1,3.15,pin+.95,y+2.25,3.5);
                add('old_brass',pin,y+1,2.5,pin+.75,y+2,3.15);
            }
            add('old_brass',x+7.5,y+.75,2,x+11.5,y+1.35,2.5);
        }
        add('walnut',x+2,4,27,x+17,10,27.5);
    }
    add('blued',1,4,5,3.5,11,12);
    add('old_brass',.5,5,5,1,11,11);
    add('steel_edge',0,6,6,.5,10,10);
    add('ironwood',21.5,9.5,5,42.5,11,27);
    add('walnut',21.5,5,23,42.5,9.5,27);
    add('blued',19,3,27.5,29,11,29);
    add('old_brass',21.5,5,27,29,10,27.5);
    port(24,7);
    // Three chamfers lead from the heavy cabinet into a thin flush work surface.
    add('blued',2,11,3,62,12,29);
    add('old_brass',1.5,12,2.5,62.5,12.5,29.5);
    add('walnut',1,12.5,2,63,13.75,30);
    add('ironwood',1.5,13.75,2.5,62.5,14.25,29.5);
    for (const x of [1,59]) {
        add('blued',x,12,1.5,x+4,13.75,2);
        add('old_brass',x+1.5,12.25,1.25,x+2.5,13.25,1.5);
    }
    // A narrow woven pennant hangs in the open space between the cabinets.
    add('cochineal',26,4,1.4,38,14.5,2,{north:'quill_apron'});
    add('cochineal',26,13.75,2,38,14.5,2.5);
    add('cochineal',26,14.25,2.5,38,14.5,5);
    for (let i=0;i<4;i++) add('cochineal',27+i,3.5-i*.5,1.4,37-i,4-i*.5,2);
    for (const x of [26.5,36.5]) add('old_brass',x,12.75,1.1,x+1,14.25,1.4);
    add('old_brass',31,1.5,1.4,33,2,2);
}

function vial(add) {
    // The glass and liquid between these retainers are level-dependent.
    add('blued',3,14.25,9,13,15.25,20);
    add('walnut',3.5,15.25,9.5,12.5,16.5,19.5);
    add('old_brass',4,16.5,10,12,17,19);
    add('blued',4.5,17,10.5,11.5,18,18.5);
    add('old_brass',4,18,10,12,18.5,19);
    add('blued',4.5,18.5,17.75,11.5,27.5,18.5);
    for (const x of [4.5,10.75]) {
        add('old_brass',x,18.5,10.25,x+.75,27.5,11.25);
        add('blued',x,18.5,16.75,x+.75,27.5,17.75);
    }
    add('old_brass',4,27.5,10,12,28,19);
    add('blued',4.5,28,10.5,11.5,29,18.5);
    add('old_brass',5,29,11,11,29.5,18);
    add('walnut',5.75,29.5,12,10.25,30.5,17);
    add('blued',6.5,30.5,13,9.5,31.75,16);
    add('old_brass',6,31.75,12.5,10,32.25,16.5);
    add('cochineal',7,32.25,13.5,9,33,15.5);
    add('old_brass',6.5,23,18.5,9.5,26,20);
    add('copper',7,23.5,20,9,25.5,24.5);
    add('blued',6.5,23,24.5,9.5,26,27.5);
    add('copper',7,17,25,9,23,27);
    add('old_brass',6,14.25,24,10,17,28);
    add('copper',10,15.25,25,22,16.75,26.5);
    add('blued',22,14.25,24,26,17.5,28);
    for (const x of [11,19]) add('old_brass',x,14.25,24.5,x+1,15.25,27);
}

function trestle(add) {
    add('blued',49,14.25,14,62,16,28);
    add('walnut',50,16,15,61,17.5,27);
    add('old_brass',51,17.5,17,60,18,27);
    add('blued',52,18,18,59,20,26);
    add('walnut',52.5,20,19,58.5,39,26,{north:'quill_stile',east:'quill_stile'});
    add('ironwood',51.5,20,20,52.5,36,25);
    add('blued',52,39,18,59,42.5,26);
    add('blued',52,33,16,59,39,19);
    add('old_brass',53,34,14,58,39,16);
    for (const y of [20.5,30.75]) add('old_brass',52.5,y,18.5,58.5,y+.75,19);
    add('old_brass',53.5,34.5,26,57.5,38.5,27);
    add('blued',54,35,27,57,38,28);
    // Sliding counterweight, supported outside the column on a double cord.
    add('blued',59,40,18,62,42.5,24);
    for (const z of [19,22]) add('lashing',60.5,19,z,61,40,z+.5);
    add('old_brass',59.5,18,18.5,61.75,19,23);
    add('blued',60,17.5,18.5,61,18,23);
    // Slim rail under a tapered timber beam, with a recessed brass fillet.
    add('blued',14,42.5,13,60,43.25,23);
    add('walnut',13,43.25,12.5,61,45.5,23.5);
    add('old_brass',14,45.5,13,60,45.875,23);
    add('ironwood',15,45.875,13.5,59,46.5,22.5);
    add('walnut',39,46.5,15,58,47.25,21);
    add('old_brass',51,47.25,16,56,47.75,20);
    add('steel_edge',16,41.75,13,49,42.5,17);
    for (const x of [13,36,59]) add('blued',x,43.25,12,x+2,45.5,12.5);
    for (const x of [15,25.5,38,48.5]) add('walnut',x,43.25,12.25,x+10.5,45.5,12.5,{north:'marquetry'});
    for (const x of [13.5,36.5,59.5]) add('old_brass',x,43.875,11.75,x+1,44.875,12);
    add('old_brass',15,41,13,16,42.5,17);
    add('blued',45,40,18,49,42.5,23);
    add('old_brass',48.5,41,12.5,49.5,41.75,17.5);
}

exports.frame = function(add,port) {
    cabinet(add,port);
    vial(add);
    trestle(add);
    // Recessed leather bed, gleaming runners, and the fixed part of the telescoping die.
    add('cochineal',16,14.25,5,48,14.5,18);
    for (const z of [6.5,14.5]) {
        add('blued',17,14.5,z,47,15,z+1);
        for (const x of [16,47]) add('old_brass',x,14.5,z-.5,x+1,15.5,z+1.5);
    }
    add('blued',27.75,14.5,7.5,36.25,15,14.5);
    add('walnut',28.5,15,7,35.5,16.25,15);
    add('old_brass',29,16.25,8,35,16.75,14);
    add('blued',29.5,16.75,8.5,34.5,17,13.5);
    // Low tool well at the back edge; its contents leave the central sightline free.
    add('walnut',36,14.25,24,48,15.5,28);
    for (const [x,cloth,h] of [[37,'cochineal',1.75],[40,'mill_hemp',2.5],[43,'lashing',3.25]]) {
        add(cloth,x,15.5,25,x+2.25,15.5+h,27.25);
        add('old_brass',x-.125,15.5+h,24.875,x+2.375,15.875+h,27.375);
    }
};

// Inventory silhouette, at the same centres as the articulated renderer.
exports.rest = function(add) {
    for (const x of [18,43]) {
        add('blued',x,15,6.5,x+3,16.25,15.5);
        add('old_brass',x+.65,16.25,9,x+2.35,19.75,13);
        add('walnut',x,19.75,9,x+3,21,13);
    }
    add('blued',29,17,9,35,18.25,13);
    add('blued',19,39,11,24,41.75,16);
    add('old_brass',20,36,10,23,39,13);
    add('pyrion',21,34.5,10.5,22,36,11.5);
    add('pyrion',5.25,18.5,11.25,10.75,25.5,17);
    add('blued',54,35,12,57,38,14);
    for (const row of [-1,1]) {
        const y=36.5+row*6;
        add('old_brass',52.5,y-.75,10,58.5,y+.75,12);
        const x=55.5+row*6;
        add('old_brass',x-.75,33.5,10,x+.75,39.5,12);
        for (const col of [-1,1]) {
            const cornerX=55.5+col*4.5, cornerY=36.5+row*4.5;
            add('walnut',cornerX-1.5,cornerY-1.5,10,cornerX+1.5,cornerY+1.5,12);
        }
    }
    add('blued',50.25,36,10.5,60.75,37,11.5);
    add('blued',55,31.25,10,56,36,11.5);
    add('blued',55,37,10,56,41.75,11.5);
    add('old_brass',54,35,9,57,38,10);
};
