from pathlib import Path
from collections import defaultdict,Counter
import json,csv,re
root=Path(__file__).resolve().parents[2]
out=root/'docs/closeout'
out.mkdir(exist_ok=True,parents=True)
res=root/'src/main/resources'
data=res/'data/pyrion'
assets=res/'assets/pyrion'
def read(p): return json.loads(p.read_text(encoding='utf-8-sig'))
def lists(mode):
    with (root/f'run-gametest/content-{mode}.tsv').open(encoding='utf-8') as f:
        return list(csv.reader(f,delimiter='\t'))
def write(name,head,rows):
    with (out/name).open('w',encoding='utf-8-sig',newline='') as f:
        w=csv.writer(f)
        w.writerow(head)
        w.writerows(rows)
def joined(ls):return ' / '.join(sorted(set(ls)))
modes={m:lists(m) for m in ['base','flywheel','create']}
langs={p.stem:read(p) for p in (assets/'lang').glob('*.json')}
matrix={}
for m,rows in modes.items():
    matrix[m]={(t,k):cl for t,k,lang,cl,rel in rows if t in ('item','entity','block')}
    print(m,dict(Counter(r[0] for r in rows)))
if not all(matrix[m].keys()==matrix['base'].keys() for m in modes):raise ValueError('Registry ID mismatch')
docs={p.relative_to(data/'recipe').with_suffix('').as_posix():read(p) for p in (data/'recipe').rglob('*.json')}
sources,uses,vis,book,stations,loot=[defaultdict(set) for _ in range(6)]
def item(s):return s.removeprefix('pyrion:')
recipe_rows=[]
loaded={m:{r[1]:r[2:] for r in rows if r[0]=='recipe'} for m,rows in modes.items()}
for k in sorted(set(docs).union(*loaded.values())):
    d=docs.get(k,{})
    active=[m for m in modes if k in loaded[m]]
    if not active and not d.get('neoforge:conditions'):raise ValueError('Missing unconditional recipe '+k)
    recipe_rows.append([k,d.get('type'),*['已加载' if m in active else '未加载' for m in modes],
                        loaded['create'].get(k,['',''])[1],loaded['create'].get(k,['','',''])[2],
                        json.dumps(d.get('neoforge:conditions',[]),ensure_ascii=False)])
write('recipes.csv',['配方ID','序列化器','本体','加飞轮','加机械动力','联动主产物','联动原料候选','数据包加载条件'],recipe_rows)
for t,k,lang,cl,rel in modes['create']:
    if t not in ('recipe','journal'):continue
    if t=='recipe':
        sources[item(cl)].add(k)
        dest=uses
        label=k
    else:
        book[k].add(lang)
        stations[item(cl)].add(k)
        dest=vis
        label=lang+' → '+k
    for n in re.split(r'[,|]',rel):
        if n.startswith('pyrion:'):dest[item(n)].add(label)
def drops(obj,source):
    if isinstance(obj,list):
        for v in obj:drops(v,source)
    if isinstance(obj,dict):
        if obj.get('type')=='minecraft:item' and obj.get('name','').startswith('pyrion:'):loot[item(obj['name'])].add(source)
        for v in obj.values():drops(v,source)
for p in (data/'loot_table').rglob('*.json'):drops(read(p),p.relative_to(data/'loot_table').with_suffix('').as_posix())
all_rows=[]
for t,k,lang,cl,rel in modes['create']:
    if t not in ('block','entity','item'): continue
    info=[t,k,langs['zh_cn'].get(lang,lang),matrix['base'][t,k],cl,rel,joined(l for l,x in langs.items() if lang not in x)]
    if t=='item':
        info.extend([joined(x[k]) for x in (sources,uses,book,vis,stations,loot)])
        if not uses[k] and not vis[k] and not rel and cl in ('Item','SampleVial',''):
            print('review',k,info[2])
    else: info.extend(['']*6)
    all_rows.append(info)
write('registry.csv',['类别','ID','简中名或翻译键','本体类','机械动力环境类','关联物品或方块','缺少名称的语言','配方产出','配方原料','手记制作页','手记用途','作为操作台','掉落表来源（含条件掉落）'],all_rows)
print('missing names', [x[1] for x in all_rows if x[6]])
print('conditional', [x[0] for x in recipe_rows if x[4]=='未加载'])

