const assert = require('node:assert/strict')
const fs = require('node:fs')
const vm = require('node:vm')
const file=fs.readFileSync('C:/Users/26703/.codex/visualizations/2026/12/21/01a297f3-7d91-78a3-8d3a-21fe24317f48/pyrion-combos.html','utf8')
class Element {
  constructor(){this.children=[];this.style={};this.attributes={}}
  append(e){this.children.push(e);e.remove=()=>this.children.splice(this.children.indexOf(e),1)}
  get childElementCount(){return this.children.length}
  get lastElementChild(){return this.children.at(-1)}
  get valueAsNumber(){return Number(this.value)}
  setAttribute(k,v){this.attributes[k]=v}
}
const nodes={}
const root={querySelector(sel){
  assert.ok(file.split('<script>')[0].includes(sel.replace(/[\[\]\.]/g,'')),sel)
  if(!nodes[sel]) nodes[sel]=new Element()
  if(sel==='input'&&!nodes[sel].value) nodes[sel].value='45'
  return nodes[sel]
}}
let state,restore;
const document={getElementById:id=>{assert.ok(file.includes('id="'+id+'"'));return root},createElement:()=>new Element()}
const window={openai:{setWidgetState:s=>{state=s;return Promise.resolve()}},addEventListener:(id,cb)=>{restore=cb}}
vm.runInNewContext(file.split('<script>')[1].split('</script>')[0],{window,document})
const click=(s,i)=>nodes['[data-'+s+']'].children.at(i).onclick()
assert.ok(nodes['[data-next]'].textContent.includes('还差 3 点'))
click('branches',1)
assert.ok(nodes['[data-result]'].textContent.includes('剩余 1 / 100'))
const saved=state
for(let w=0;w<5;w++)for(let b=0;b<2;b++){
  click('weapons',w);click('branches',b)
  for(let v of [0,15,29,30,45,80,100]){
    nodes.input.value=String(v);nodes.input.oninput()
    for(const btn of nodes['[data-steps]'].children) btn.onclick()
    if(v===100) assert.ok(nodes['[data-next]'].textContent.includes('收招后'))
  }
}
restore({detail:{globals:{widgetState:saved}}})
assert.equal(nodes.input.valueAsNumber,45)
assert.ok(nodes['[data-result]'].textContent.includes('剩余 1 / 100'))
console.log('Checked controls, step selection, low stamina, all ten routes and state restore')
