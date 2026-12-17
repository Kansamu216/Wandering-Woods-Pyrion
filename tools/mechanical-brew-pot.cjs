// One mesh. Object names match the frame's cell numbers, assembled around the model centre.
const fs = require('node:fs')
const base = 'src/main/resources/assets/pyrion/'
const dir = base + 'models/block/'
const model = 'mechanical_brew_pot'
const mesh = 'workshop/' + model
const paint = {
  iron:'alchemy/ironblue', pattern:'alchemy/storm', brass:'forge/old_brass', bronze:'forge/copper',
  dark:'forge/blued', coal:'forge/soot', green:'forge/vessel_glaze', sage:'forge/sage_wrap',
  wood:'forge/walnut', trim:'forge/ironwood',
  heat:'alchemy/cinder', blue:'alchemy/tide', lip:'alchemy/chased'
}
const verts = new Map(), uvs = new Map()
const cells = Array.from({length:12},()=>new Map())
const plus = (a,b)=>a.map((v,i)=>v+b[i])
const sub = (a,b)=>a.map((v,i)=>v-b[i])
const mul = (a,k)=>a.map(v=>v*k)
const unit = v=>mul(v,1/Math.hypot(...v))
const cross = ([x,y,z],[a,b,c])=>[y*c-z*b,z*a-x*c,x*b-y*a]
const up = [0,1,0]
const turn = Math.PI*2
function id(pool,values) {
  const key = values.map(v=>+v.toFixed(6)).join(' ')
  if (!pool.has(key)) pool.set(key,pool.size+1)
  return pool.get(key)
}
function quad(mat,points,u=0,v=0,U=1,V=1) {
  if (!paint[mat]) throw Error(mat)
  const [x,y,z] = mul(points.reduce(plus),1/64).map(Math.floor)
  const group = cells[Math.min(x,2) + Math.min(z,1)*3 + Math.min(y,1)*6]
  if (!group.has(mat)) group.set(mat,[])
  const corners = [[u,V],[u,v],[U,v],[U,V]]
  const indices = []
  for(let i=0;i<4;i++){
    const pt = points[i]
    if(pt.some((n,k)=>!Number.isFinite(n)||n<0||n>[48,32,32][k]))throw Error('Bounds '+pt)
    const vertex = id(verts,mul(sub(pt,[16,8,8]),1/16))
    if(indices.some(index=>index.startsWith(vertex+'/')))continue
    const uv = id(uvs,corners[i].map(t=>.003+.994*t))
    indices.push(vertex+'/'+uv)
  }
  if(indices.length<3)throw Error(mat+' '+points)
  group.get(mat).push('f '+indices.join(' '))
}
// Each section gives the half-width, height and finish at the next edge.
// The width of the front flat is a fraction of the whole vessel width.
function vessel(x, z, flat, sections) {
  const outline = [
    [-flat, -1], [flat, -1], [1, -flat], [1, flat],
    [flat, 1], [-flat, 1], [-1, flat], [-1, -flat]
  ]
  const ring = (radius, height) =>
    outline.map(([dx, dz]) => [x + radius * dx, height, z + radius * dz])

  let previous = ring(...sections[0])
  for (let i = 1; i < sections.length; i++) {
    const [radius, height, material] = sections[i]
    const [lastRadius, lastHeight] = sections[i - 1]
    const current = ring(radius, height)
    const span = Math.min(1, Math.max(.1, Math.hypot(radius - lastRadius, height - lastHeight) / 12))
    for (let j = 0; j < outline.length; j++) {
      const next = (j + 1) % outline.length
      const face = [previous[j], current[j], current[next], previous[next]]
      if (material === 'pattern' && j === 0) {
        // Keep the full inlay on the front panel, including the two sloping shoulders.
        quad('pattern', face, 0, (15.08 - height) / 7.58, 1, (15.08 - lastHeight) / 7.58)
        continue
      }
      const width = Math.hypot(...sub(current[j], current[next]))
      const lastWidth = Math.hypot(...sub(previous[j], previous[next]))
      const uSpan = Math.min(1, Math.max(width, lastWidth) / 12)
      const finish = material === 'pattern' ? 'iron' : material
      quad(finish, face, 0, .5 - span / 2, uSpan, .5 + span / 2)
    }
    previous = current
  }
}
// Swept cross sections share vertices through every bend. Endpoint rings can change diameter.
function tube(path,mat,n=8,guide=[0,0,1]){
  const centers = path.map(p=>p.slice(0,3))
  let last
  for(let j=0;j<path.length;j++){
    const p=centers[j]
    const t=unit(sub(centers[j+1]||p,centers[j-1]||p))
    const b=unit(cross(guide,t)), a=cross(t,b)
    const ring=Array.from({length:n},(_,i)=>{
      const angle=turn*(i+.5)/n
      const d=plus(mul(a,Math.cos(angle)),mul(b,Math.sin(angle)))
      return plus(p,mul(d,path[j][3]))
    })
    if(last){
      for(let i=0;i<n;i++){
        const k=(i+1)%n
        const span=Math.min(.94,Math.hypot(...sub(p,centers[j-1]))/11)
        quad(path[j][4]||mat,[last[i],ring[i],ring[k],last[k]],i/n,.5-span/2,k===0?1:k/n,.5+span/2)
      }
    }
    last=ring
  }
}
// Low octagonal walnut plinth, with a rolled bronze edge.
function plinth(y,h,border,mat){
  const xs=[2+border,5+border,43-border,46-border],zs=[3+border,6+border,26-border,29-border]
  const [a,b,c,d]=xs,[e,f,g,k]=zs
  const ring=[[a,f],[b,e],[24,e],[c,e],[d,f],[d,g],[c,k],[24,k],[b,k],[a,g]]
  for(let i=0;i<ring.length;i++){
    const [x,z]=ring[i], [X,Z]=ring[(i+1)%ring.length]
    quad(mat,[[x,y,z],[x,y+h,z],[X,y+h,Z],[X,y,Z]],0,.45,1,.55)
    for(const Y of [y,y+h]){
      let q=[[x,Y,z],[24,Y,16],[24,Y,16],[X,Y,Z]]
      if(Y===y)q.reverse()
      quad(mat,q)
    }
  }
}
plinth(0,1.31,0,'dark')
plinth(1.31,1.55,.55,'wood')
plinth(2.86,.39,.32,'brass')
plinth(3.25,.75,.15,'trim')
// The liquid surface in ApothecaryRenderer uses the same .56 corner positions.
vessel(24, 15, .56, [
  [0,4.01],[8.05,4.01,'coal'],[8.05,4.74,'dark'],[7.28,5.18,'bronze'],[7.28,6.16,'heat'],
  [8.1,6.45,'brass'],[9.12,7.5,'iron'],[10.35,8.85,'pattern'],[10.35,13.79,'pattern'],
  [9.65,15.08,'pattern'],[9.65,15.87,'bronze'],[9.65,17.44,'iron'],
  [10.35,17.72,'brass'],[10.35,18.66,'bronze'],[10,19.02,'lip'],[9.16,19.02,'brass'],
  [8.82,18.68,'bronze'],[8.82,15.52,'dark'],[9.36,12.61,'dark'],[8.57,9.52,'iron'],
  [6.3,7.85,'dark'],[0,7.85,'coal']
])
// The broad funnel stands clear of the basin. It drains along a single angled throat.
vessel(8, 8, .73, [
  [0,3.96],[4.03,3.96,'dark'],[4.03,5.85,'trim'],[3.76,6.25,'brass'],[3.76,10.45,'wood'],
  [2.3,12.05,'bronze'],[2.3,20.7,'wood'],[2.87,21.2,'brass'],[2.87,23.6,'sage'],
  [2.46,24.46,'bronze'],[2.46,25.12,'brass'],[5.64,30.66,'green'],
  [5.98,30.91,'brass'],[5.98,31.76,'bronze'],[5.75,32,'lip'],[5.11,32,'brass'],
  [5.11,31.1,'bronze'],[1.82,25.78,'sage'],[0,25.78,'coal']
])
tube([[9.4,22.65,8.5,1.9],[11,22.65,9.15,1.9],[16,20.91,11.18,1.66],[16.9,20.5,11.54,1.75,'brass'],[17.34,20.24,11.74,1.27,'dark']],'bronze')
// Gantry and mixing head.
vessel(8, 20, .78, [
  [3.48,3.94],[3.48,5.83,'dark'],[2.72,6.63,'brass'],[2.72,21.58,'wood'],[3.04,22.45,'brass'],
  [3.04,25.8,'trim'],[2.78,26.72,'bronze'],[0,26.72,'brass']
])
tube([[8,25.24,20,2.7],[11.4,25.24,20,2.7],[12.27,25.24,20,2.7,'brass'],
  [18.45,25.24,20,2.7],[19.4,25.24,19.65,2.7,'brass'],[24,25.24,15,2.7]],'trim',4,up)
vessel(24, 15, .48, [[0,21.61],[1.64,21.61,'dark'],[1.96,22.33,'brass'],[2.81,23.2,'bronze'],
  [2.81,25.74,'iron'],[2.81,26.57,'brass'],[2.36,27.22,'bronze'],[0,27.22,'iron']])
// Receiving tray and covered water conduit.
vessel(40, 8, .63, [[4.4,3.91],[4.4,5.06,'dark'],[4.03,5.39,'brass'],[4.03,6.47,'wood'],
  [4.28,6.75,'bronze'],[4.28,7.28,'brass'],[3.6,7.28,'lip'],[3.33,6.94,'bronze'],[0,6.94,'dark']])
vessel(40, 21, .42, [
  [4.36,3.94],[4.36,5.43,'trim'],[4.12,5.87,'brass'],[3.5,6.44,'bronze'],
  [4,7.41,'sage'],[4,15.89,'green'],[2.67,17.98,'bronze'],
  [2.67,18.76,'brass'],[3.35,19.08,'trim'],[3.35,20.45,'brass'],[0,20.45,'dark']
])
tube([[32.33,16.54,14.1,1.2],[33.65,18.68,13.28,1.2],[34.94,19.72,12.61,1.1],
  [36.4,20.05,11.07,1.04],[37.99,19.65,9.52,1.02],[39.36,18.52,8.42,1],
  [40,17.04,8,1],[40,15.06,8,1]],'bronze')
vessel(40, 8, .42, [[0,13.25],[.74,13.25,'coal'],[1.18,13.96,'brass'],[1.26,15.26,'iron'],[1.06,15.95,'brass']])
tube([[40,17.96,20.9,1.25],[37.23,18,20.32,1.28],[35.54,17.51,19.89,1.31],
  [34.21,16.42,19.36,1.29],[32.21,13.2,18.32,1.32]],'bronze')
tube([[46.23,8,8,1.58],[45.34,8,8,1.58],[44.8,7.36,8,1.46],[44.57,6.4,8,1.36],
  [44.57,5.47,8,1.36],[44.57,5.17,8,1.62,'brass'],[44.57,3.46,8,1.62,'trim']],'bronze')
// Sockets match workshop pipes and drive shafts at block centres.
for (const [side,surface] of [['west','dark'],['east','blue'],['south','heat']]){
  const axis = (s,r,c)=>side==='west'?[s,8,8,r,c]:side==='east'?[48-s,8,8,r,c]:[24,8,32-s,r,c]
  tube([axis(0,0),axis(.015,1.94,surface),axis(.08,2.34,'brass'),axis(.15,3.38,'dark'),
    axis(1.1,3.38,'dark'),axis(1.46,3.01,'brass'),axis(2.1,2.76,'bronze'),axis(2.42,2.1,'trim'),
    axis(side==='south'?9.9:side==='west'?5.44:2.9,2.1,'trim')],surface,8,up)
}
tube([[8,8,11,1.67],[8,8,17.82,1.67]],'trim',8,up)
tube([[8,19.7,19,1.02],[8,19.7,15.98,1.02]],'brass',8,up)
// Brass housing enclosing the rotating three-spoke wheel.
for(let i=0;i<16;i++){
  const p=(j,r,z)=>[8+Math.sin(turn*j/16)*r,19.7+Math.cos(turn*j/16)*r,z]
  const section=[[3.44,15.27],[4.18,15.27],[4.18,16.76],[3.44,16.76],[3.44,15.27]]
  for(let j=1;j<section.length;j++){
    const a=section[j-1],b=section[j]
    quad(j===1?'brass':'bronze',[p(i,...a),p(i,...b),p(i+1,...b),p(i+1,...a)],0,.26,.37,.52)
  }
}
// The front of the pot carries a hand-painted gold motif. Grouped geometry stays common to all rotations.
const obj=['# Wandering Woods: Pyrion / mechanical retort. North-facing, 16 design units per block.',
    'mtllib '+model+'.mtl', ...Array.from(verts.keys(),v=>'v '+v), ...Array.from(uvs.keys(),v=>'vt '+v)]
const materials = new Set()
for(const [index,groups] of cells.entries()){
  if(!groups.size)throw Error('Empty cell '+index)
  obj.push('o cell'+index)
  for(const [mat,faces] of groups){
    obj.push('usemtl '+mat,...faces)
    materials.add(mat)
  }
}
const library = []
for (const mat of materials) {
  if(!fs.existsSync(base+'textures/block/'+paint[mat]+'.png'))throw Error('Missing '+paint[mat])
  library.push('newmtl '+mat,'Kd 1 1 1','map_Kd pyrion:block/'+paint[mat],'')
}
fs.writeFileSync(dir+mesh+'.mtl',library.join('\n'))
fs.writeFileSync(dir+mesh+'.obj',obj.join('\n')+'\n')
const common={parent:'minecraft:block/block',loader:'neoforge:obj',model:'pyrion:models/block/'+mesh+'.obj',
    automatic_culling:false,emissive_ambient:false,ambientocclusion:false,textures:{particle:'pyrion:block/alchemy/ironblue'}}
const save=(file,data)=>fs.writeFileSync(file+'.json',JSON.stringify(data,null,2)+'\n')
save(dir+model,{...common,transform:{origin:[0,0,0],scale:.333333}})
const variants={}
for(const i of cells.keys()){
  const visibility=Object.fromEntries(cells.map((_,j)=>['cell'+j,i===j]))
  const translation=[1-i%3,.5-Math.floor(i/6),.5-Math.floor(i/3)%2]
  save(dir+mesh+'_'+i,{...common,transform:{translation},visibility})
  for(const [r,facing] of ['north','east','south','west'].entries())
    variants['cell='+i+',facing='+facing]={model:'pyrion:block/'+mesh+'_'+i,y:r*90}
}
save(base+'blockstates/'+model,{variants})
console.log(verts.size,'vertices',obj.filter(s=>s.startsWith('f ')).length,'faces')
