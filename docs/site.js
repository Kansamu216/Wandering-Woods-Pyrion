const $ = selector => document.querySelector(selector);
const photo = id => "media/" + id + ".webp";
// Small vector signs for the field guide. The site is independent of the game pack.
const shapes = {
  gem: "M3 9 8 4H16L21 9 12 21Z M3 9H21M8 4 10 9 12 21 14 9 16 4",
  leaf: "M5 18Q1 6 21 3Q20 22 5 18ZM3 21 15 9M10 14V10M10 14H15",
  drop: "M12 2Q20 11 20 14A8 8 0 0 1 4 14Q4 11 12 2ZM8 14Q8 17 11 17",
  pearl: "M21 12A9 9 0 1 1 3 12 9 9 0 1 1 21 12ZM7 11Q8 7 12 7",
  wind: "M3 10Q4 3 10 6L14 8Q18 10 21 5Q22 13 15 15Q12 16 8 13ZM3 17Q8 14 11 19L6 21Z",
  crystal: "M8 14 10 4 15 2 17 13 12 22Z M9 17 3 13 3 8 8 10 12 22 20 16 21 10 17 12 M10 4 13 7 15 2M13 7 12 19",
  hammer: "M14 7 17 10 7 21 3 18ZM7 5 12 2 22 12 18 16Z M8 14 11 17",
  note: "M5 3H16L20 7V21H5ZM15 3V8H20M9 11H16M9 15H14",
  pot: "M4 8H20Q23 18 16 19H8Q1 18 4 8ZM3 8H21V5H3ZM8 19 7 21M16 19 17 21M8 12H12",
  core: "M12 2 21 7V17L12 22 3 17V7ZM12 7 17 12 12 17 7 12Z",
  vial: "M9 3H15V9L21 17 19 21H5L3 17 9 9ZM8 3H16M7 13H17",
  ingot: "M2 14 7 6H19L22 12 16 18H4ZM2 14H15L19 6M15 14 16 18",
  blade: "M7 14 16 4 22 2 20 8 10 17ZM4 12 12 20M8 16 3 21M2 19 5 22M12 12 17 7",
  helm: "M3 18V10Q3 3 12 3T21 10V18L16 21V14H8V21ZM3 11H21M12 4V8",
  shield: "M12 2 21 6 19 16 12 22 5 16 3 6ZM12 6V17M8 10H16",
  hide: "M6 2Q12 7 18 2L22 6Q16 12 22 18L18 22Q12 17 6 22L2 18Q8 12 2 6ZM9 14 15 10",
  charm: "M4 3 12 12 20 3 M12 10 18 16 12 22 6 16Z M12 15V17",
  band: "M21 12A9 8 0 1 1 3 12 9 8 0 1 1 21 12ZM17 12A5 4 0 1 0 7 12 5 4 0 1 0 17 12ZM12 2 16 6 12 10 8 6Z"
};
const signs = {
  glowfruit: ["leaf", "#b5ef69", "萤珀果"], tide_pearl: ["pearl", "#80e7ff", "潮珠"],
  wind_floss: ["wind", "#ffbfe2", "风绒"], frost_resin: ["drop", "#9cdaff", "冻松脂"],
  sulfur_crystal: ["crystal", "#ffce56", "硫黄晶簇"], ice_gem: ["gem", "#7adaff", "冰魄石"],
  flight_core: ["core", "#ffacd4", "飞行核心"], tide_core: ["core", "#55dffd", "水息核心"],
  wind_pendant: ["charm", "#90e3ba", "穿风木坠"], ice_pendant: ["charm", "#72d2ff", "冰魄吊坠"],
  smithing_hammer: ["hammer", "#ffaf67", "锻造锤"], research_note: ["note", "#ffe59c", "研究笔记"],
  crucible: ["pot", "#e78449", "药铜坩埚"], pyrion_drive_core: ["core", "#73e7bd", "燃素驱动核心"],
  pyrion_crystal: ["crystal", "#54e7ce", "燃素晶石"], pyrion_steel_ingot: ["ingot", "#a0d2e8", "燃素钢锭"],
  pyrion_ink: ["vial", "#8a92ee", "燃素墨水"], amber_glue: ["drop", "#ffaf3a", "琥珀胶"],
  tide_vial: ["vial", "#62d2ff", "潮息露"], golem_core: ["core", "#ff8756", "傀儡核心"],
  pyrion_focus: ["gem", "#67e8bc", "聚素晶片"], driven_helmet: ["helm", "#59dcc7", "燃素动力头盔"],
  pyrion_steel_sword: ["blade", "#afd4ef", "燃素钢剑"], pyrion_steel_shield: ["shield", "#88bfd8", "燃素钢盾"],
  pyrion_steel_helmet: ["helm", "#bcdcee", "燃素钢头盔"], wind_leather: ["hide", "#f4bd82", "风纹皮革"],
  driven_sword: ["blade", "#52e4cc", "燃素动力剑"], reinforced_sword: ["blade", "#ff875c", "赤纹钢剑"],
  reinforced_helmet: ["helm", "#f89271", "赤纹钢头盔"], streak_steel_ingot: ["ingot", "#ffa061", "赤纹钢锭"],
  wind_eye: ["gem", "#9fe5aa", "风眼石"], antler_pendant: ["charm", "#ffbe89", "鹿王角坠"],
  tide_bracelet: ["band", "#7dd7fa", "潮汐手环"], ring_iron_cuff: ["band", "#c9b4ff", "鸣铁护腕"],
  amber_bracelet: ["band", "#ffc050", "萤珀手串"]
};
function sprite(id) {
  const [shape, fill, name] = signs[id];
  return `<svg class="sprite" viewBox="0 0 24 24" role="img" aria-label="${name}">
    <title>${name}</title><path d="${shapes[shape]}" fill="${fill}" fill-rule="evenodd"
    stroke="#10192e" stroke-width="1.7" stroke-linejoin="round" stroke-linecap="round"/></svg>`;
}

const regions = [
  {
    key: "veyra", title: "维拉密林", scene: "tree", icon: "glowfruit", boss: "stag",
    text: "挑灯木的枝头挂满了灯果。顺着树根往下走，藏在林子底下的矿坑里还有一条河。",
    action: "走进矿坑"
  },
  {
    key: "lossa", title: "洛萨沉城", scene: "ruins", icon: "tide_pearl", boss: "surge",
    text: "潮水淹没了整座城。游过长阶，穿过鱼群，东湾的禁卫还守在大殿前。",
    action: "潜入沉城"
  },
  {
    key: "elan", title: "埃兰群岛", scene: "falls", icon: "wind_floss", find: "风绒",
    text: "瀑布从浮岛边缘垂入云海。给胸甲装上飞行核心，去高处找一找风绒。",
    items: ["flight_core", "wind_pendant"], action: "查看群岛"
  },
  {
    key: "sova", title: "索瓦雪国", scene: "snow", icon: "frost_resin", find: "冻松脂",
    text: "雪线一路退到远处的针叶林。收些冻松脂，再带一株晶兰回工坊，试试用样品浇灌它。",
    items: ["ice_pendant", "ice_gem"], action: "查看雪国"
  },
  {
    key: "canyon", title: "地热峡谷", scene: "springs", icon: "sulfur_crystal", find: "硫黄晶簇",
    text: "温泉从赤红的岩拱下流过。沿岸找找硫黄晶簇，硅化木里还藏着能炼成赤纹钢的木芯。",
    items: ["reinforced_sword", "streak_steel_ingot"], action: "查看峡谷"
  }
];
const forest = [
  ["woods", "林下", "出了林门，先抬头看一眼树冠。巨木之间有片开阔地，带上燃素图腾，去那里找鹿鸣石。"],
  ["pitview", "盘根矿坑", "栈道绕着岩壁盘了好几圈，矿灯一路亮到水边。从这里往下看，能看见巨木的根穿过了整座矿坑。"],
  ["quarry", "悬空栈道", "走到栈道的拐角，停一停。横穿坑壁的树根下，藤蔓和矿灯后面还有几处凹进去的石窟。"],
  ["excavation", "坑底", "走到水边回头望，来时的木梯已经隐进藤叶里。池子旁边露出几道矿脉，该拿出镐了。"],
  ["hollow", "矿花", "穿过狭窄的岩洞，鸣铁矿花就长在树根旁。捎几株回工坊，和地面上采来的标本摆在一起。"],
  ["lake", "地下河", "岩层底下竟然还有一片林子。贴着水面垂下的枝条挡住了去路，沿河岸走，能看见树丛里的微光。"]
];
const sea = [
  ["seabed", "浅礁", "从白沙湾下水，鱼群在海缨树间穿梭。先沿浅礁找潮珠，备好潮息露再潜到旧城深处。"],
  ["steps", "水下长阶", "顺着礁石间的石阶潜下去。阳光还能照见旧街的花砖，再往深处，只有几盏灯勾出了屋脊。"],
  ["ruins", "旧城", "从断墙上方游过，能看出街道原来的走向。退回浅水前，记得看看墙根有没有沉城藏箱。"],
  ["tide", "石壁", "贴着石壁向上看，水面还很亮。往西礁游时，小心迎面冲过来的银枪旗鱼。"],
  ["city", "沉殿", "东湾的看台沉入海底，守门的禁卫还在。用燃素图腾触碰封印箱，留意它举盾时转向的海流。"],
  ["pool", "深沟", "这里已经看不清水面。若有几节亮光从脚下绕过去，那是深沟雷鳗的尾巴。"]
];

const crafts = [
  {
    title: "机械锻造", id: "iron", icon: "smithing_hammer",
    text: "摇动曲柄，炼出第一枚燃素钢锭。等水车带动传动轴，锻锤就能自己抬起、落下。再搭一座风塔，把空气里的燃素送进凝结室。",
    items: ["pyrion_crystal", "smithing_hammer", "pyrion_steel_ingot"]
  },
  {
    title: "研究台", id: "desk", icon: "research_note",
    text: "把两张研究台并在一起，摊开纸笔，放上药铜坩埚和一路采来的标本。羽毛笔会自己记下发现。想让同伴也学会？用燃素墨水誊一份笔记给他。",
    items: ["glowfruit", "pyrion_ink", "research_note"]
  },
  {
    title: "炼金釜", id: "brew", icon: "crucible",
    text: "先用水和燃素晶石开釜。挑灯木能炼出琥珀胶，穿风木能制成风纹皮革。等作坊忙起来，把笔记放上书架，给机械釜接好水、燃素和动力。",
    items: ["crucible", "amber_glue", "tide_vial"]
  },
  {
    title: "装备组装", id: "armor", icon: "pyrion_drive_core",
    text: "从旧锻场带回精密传动组件，搭起高级装备制作台。放好钢甲、傀儡核心、钢板与聚素晶片，再注入液态燃素。每件动力装备都有一处镶孔，出门前换好核心。",
    items: ["golem_core", "pyrion_focus", "driven_helmet"]
  }
];

const bosses = [
  {
    title: "冠角鹿王", id: "stag", place: "维拉密林 · 林间空地",
    text: "躲开鹿角，别急着回头，紧跟着落下的还有前蹄。等鹿王扎根汲取养分时，用鸣脂果打断它。带回蜕角，就能做出第一副富集轴承。"
  },
  {
    title: "锻造傀儡", id: "golem", place: "维拉密林 · 地下旧锻场",
    text: "刀举到半空，有时会停上片刻。盯住它的肩和副手，提防突然亮起的燃素刀。战斗分三阶段，拉开距离时也要留意落地后才引爆的导弹。"
  },
  {
    title: "银枪旗鱼", id: "marlin", place: "洛萨沉城 · 西礁",
    text: "帆鳍贴紧背脊，枪吻指向猎物。等它锁定，再往旁边游。把它引向礁壁，趁撞晕时还击。只剩半血的旗鱼还会掉头再冲一次。"
  },
  {
    title: "洛萨禁卫", id: "surge", place: "洛萨沉城 · 东湾沉殿",
    text: "禁卫举盾，整座沉殿的海流随之转向。看清水流的去向，借势绕过盾面，朝它背后的核心出手。"
  },
  {
    title: "深沟雷鳗", id: "eel2", place: "洛萨沉城 · 深沟",
    text: "它从下方游过，长尾绕了一圈，三处亮节开始蓄电。挥剑击中其中一处就能打断。等它沉到沟底，小心下一口从脚下袭来。"
  }
];

const equipment = [
  {
    title: "燃素钢", icons: ["pyrion_steel_sword","pyrion_steel_shield","pyrion_steel_helmet","wind_leather"],
    text: "穿风木做成握柄，风纹皮革衬进钢甲。举盾迎上挥来的刀，抓准格挡的那一刻，让对手失去平衡。"
  },
  {
    title: "动力装备", icons: ["driven_sword","driven_helmet","flight_core","tide_core"],
    text: "给头盔装上水息核心，或让胸甲带你飞上空岛。出发前拿着装备轻触燃素罐，补满这趟路要用的燃素。"
  },
  {
    title: "赤纹钢", icons: ["reinforced_sword","reinforced_helmet","streak_steel_ingot","wind_eye"],
    text: "地热峡谷里有种木头，石化后仍保留着赤色纹理。取出木芯，带回工坊加工成赤纹钢，进一步强化手里的武器和护甲。"
  },
  {
    title: "随身饰物", icons: ["antler_pendant","wind_pendant","tide_bracelet","ring_iron_cuff","amber_bracelet"],
    text: "给晶兰浇上样品，等它再次开花，收下宝石。用新材料制作手环、护腕与吊坠，佩戴在 Curios 饰品栏里。"
  }
];


function choices(container, entries, render, select, first = 0) {
  const buttons = entries.map((entry, index) => {
    const button = document.createElement("button");
    button.innerHTML = render(entry);
    button.addEventListener("click", () => activate(index));
    container.append(button);
    return button;
  });
  function activate(index) {
    buttons.forEach((button, i) => button.setAttribute("aria-pressed", i === index));
    select(entries[index], index);
  }
  activate(first);
  return activate;
}

function setPhoto(button, id, label) {
  const image = button.querySelector("img");
  image.src = photo(id);
  image.alt = label;
  button.setAttribute("aria-label", "放大查看" + label);
  button.dataset.zoom = id;
}

function sticker(id) {
  return '<span class="sticker" aria-hidden="true"><span class="cut ' + id + '"></span></span>';
}

let activeRegion;
function chooseRegion(region, index) {
  activeRegion = index;
  document.documentElement.dataset.region = region.key;
  $('meta[name="theme-color"]').content = getComputedStyle(document.documentElement).getPropertyValue("--night").trim();
  $(".landscape").src = photo(region.scene);
  $(".landscape").alt = region.title;
  $("h1").textContent = region.title;
  $(".lead").textContent = region.text;
  $(".play").textContent = region.action;
  $(".play").href = "#" + region.key;
  $(".caption").dataset.zoom = region.scene;

  const feature = $(".feature");
  const boss = bosses.find(entry => entry.id === region.boss);
  feature.href = boss ? "#boss" : "#" + region.key;
  $(".tag").textContent = boss ? boss.title : region.find;
  $(".art").innerHTML = boss ? sticker(boss.id) :
    '<span class="souvenir">' + [region.icon, ...region.items].map(sprite).join("") + '</span>';
}

const selectRegion = choices($(".thumbs"), regions, region =>
  '<img src="' + photo(region.scene) + '" alt=""><span>' + sprite(region.icon) +
  region.title + '</span>', chooseRegion, 1);
function moveRegion(delta) {
  selectRegion((activeRegion + delta + regions.length) % regions.length);
}
$(".backdrop-prev").onclick = () => moveRegion(-1);
$(".backdrop-next").onclick = () => moveRegion(1);
$(".viewbar").addEventListener("keydown", event => {
  if (event.key !== "ArrowLeft" && event.key !== "ArrowRight") return;
  event.preventDefault();
  moveRegion(event.key === "ArrowRight" ? 1 : -1);
  $('.thumbs [aria-pressed="true"]').focus({ preventScroll: true });
});

function expedition(selector, scenes) {
  const section = $(selector);
  const title = section.querySelector("h2").textContent;
  const view = section.querySelector(".photo");
  const showScene = choices(section.querySelector(".steps"), scenes, entry => entry[1], ([id, name, text]) => {
    section.querySelector("p").textContent = text;
    setPhoto(view, id, title + " · " + name);
    view.querySelector("span").textContent = name;
  }, 1);
  $(".play").addEventListener("click", () => {
    if ($(".play").hash === selector) showScene(1);
  });
}
expedition("#veyra", forest);
expedition("#lossa", sea);

const frontiers = regions.filter(region => !region.boss);
for (const region of frontiers) {
  const button = document.createElement("button");
  button.id = region.key;
  button.className = "photo";
  button.innerHTML = '<img loading="lazy" alt=""><span>' + sprite(region.icon) + region.title + '</span>';
  setPhoto(button, region.scene, region.title);
  $(".places").append(button);
}

function showArticle(selector, entry) {
  const section = $(selector);
  setPhoto(section.querySelector(".photo"), entry.id, entry.title);
  section.querySelector("h3").textContent = entry.title;
  section.querySelector("p").textContent = entry.text;
}
choices($(".stations"), crafts, entry => sprite(entry.icon) + entry.title, entry => {
  showArticle(".bench", entry);
  $(".specimens").innerHTML = entry.items.map(sprite).join("");
}, 1);
const selectBoss = choices($(".foes"), bosses, entry => sticker(entry.id) + entry.title, entry => {
  showArticle(".encounter", entry);
  $(".tactic small").textContent = entry.place;
}, 3);
$(".feature").addEventListener("click", () => {
  const boss = regions[activeRegion].boss;
  if (boss) selectBoss(bosses.findIndex(entry => entry.id === boss));
});

for (const gear of equipment) {
  const row = document.createElement("article");
  row.innerHTML = "<h3>" + gear.title + "</h3><div>" + gear.icons.map(sprite).join("") +
    "</div><p>" + gear.text + "</p>";
  $(".inventory").append(row);
}

const gallery = [
  ["tree", "维拉密林 · 夕照"], ["dawn", "林海晨光"], ...forest, ["under", "地下根林"],
  ...sea, ["water", "旧城花砖"], ["reef", "礁壁"],
  ...frontiers.map(region => [region.scene, region.title]), ["cliff", "浮岛边缘"], ["canyon", "温泉河谷"],
  ["shop", "工坊全景"], ...crafts.map(item => [item.id, item.title]),
  ...bosses.map(boss => [boss.id, boss.title]), ["bloom", "冠角鹿王 · 落叶"],
  ["volley", "锻造傀儡 · 齐射"], ["guard", "洛萨禁卫 · 长戟"]
];
const viewer = $("dialog");
let current = 0;
function showFrame(index) {
  current = (index + gallery.length) % gallery.length;
  const [id, caption] = gallery[current];
  viewer.querySelector("img").src = photo(id);
  viewer.querySelector("img").alt = caption;
  viewer.querySelector("span").textContent = caption;
}
document.querySelectorAll("[data-zoom]").forEach(button => {
  button.addEventListener("click", () => {
    showFrame(gallery.findIndex(([id]) => id === button.dataset.zoom));
    viewer.showModal();
  });
});
$(".next").onclick = () => showFrame(current + 1);
$(".prev").onclick = () => showFrame(current - 1);
$(".close").onclick = () => viewer.close();
viewer.addEventListener("click", event => {
  if (event.target === viewer) viewer.close();
});
viewer.addEventListener("keydown", event => {
  if (event.key === "ArrowLeft") showFrame(current - 1);
  if (event.key === "ArrowRight") showFrame(current + 1);
});

const menu = $(".menu");
function toggleMenu(open) {
  menu.setAttribute("aria-expanded", open);
  $("header").classList.toggle("expanded", open);
}
menu.onclick = () => toggleMenu(menu.getAttribute("aria-expanded") !== "true");
$("header").addEventListener("click", event => {
  if (event.target.closest("a")) toggleMenu(false);
});
document.addEventListener("keydown", event => {
  if (event.key === "Escape") toggleMenu(false);
});

const links = Array.from(document.querySelectorAll("nav a"));
const sections = links.map(link => $(link.hash));
function updateHeader() {
  $("header").classList.toggle("solid", scrollY > 36);
  const atEnd = scrollY + innerHeight >= document.documentElement.scrollHeight - 2;
  const active = atEnd ? sections.length - 1 :
    sections.findLastIndex(section => section.getBoundingClientRect().top <= innerHeight * .33);
  links.forEach((link, index) => {
    if (index === active) link.setAttribute("aria-current", "location");
    else link.removeAttribute("aria-current");
  });
}
addEventListener("scroll", updateHeader, { passive: true });
updateHeader();
