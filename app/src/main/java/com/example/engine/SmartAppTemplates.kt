package com.example.engine

/**
 * Domain-aware, Liquid Glass styled offline app generator for Goldy App Maker.
 * Replaces generic boilerplate with real interactive multi-tab mobile apps
 * persisted in localStorage — zero alert() popups, zero external CDNs.
 */
object SmartAppTemplates {

    private fun esc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    fun generate(prompt: String, userName: String): String {
        val rawTitle = prompt.trim().ifBlank { "My App" }.take(40)
        val title = esc(rawTitle)
        val owner = esc(userName.ifBlank { "Faiz" })
        val lower = rawTitle.lowercase()

        return when {
            lower.containsAny(
                "cafe", "coffee", "chai", "tea", "restaurant", "food", "pizza", "burger",
                "bakery", "menu", "dhaba", "kitchen", "biryani", "snack", "juice", "raman"
            ) -> cafeApp(title, owner)

            lower.containsAny(
                "gym", "fitness", "workout", "exercise", "yoga", "diet", "health", "cal", "muscle"
            ) -> fitnessApp(title, owner)

            lower.containsAny(
                "expense", "budget", "money", "kharcha", "hisab", "finance", "wallet", "upi", "bank"
            ) -> expenseApp(title, owner)

            lower.containsAny(
                "shop", "store", "mart", "ecom", "fashion", "cloth", "shoe", "watch",
                "gadget", "product", "cart", "buy", "sell", "boutique"
            ) -> shopApp(title, owner)

            else -> generalLiquidApp(title, owner)
        }
    }

    private fun String.containsAny(vararg keys: String): Boolean = keys.any { this.contains(it) }

    /**
     * Applies quick offline live edits in Skydive Live IDE without needing a cloud/local LLM server.
     */
    fun applyLiveEdit(existingHtml: String, instruction: String): String {
        val lower = instruction.lowercase()
        var out = existingHtml
        if (lower.containsAny("gold", "golden", "yellow", "amber")) {
            out = out.replace("#38bdf8", "#f0c674").replace("#4ade80", "#f0c674")
                .replace("#818cf8", "#d4a84f").replace("--gold:#f0c674", "--gold:#f5c542")
        } else if (lower.containsAny("cyan", "blue", "sky", "neon")) {
            out = out.replace("#f0c674", "#38bdf8").replace("#c48b3b", "#0284c7")
                .replace("#4ade80", "#38bdf8")
        } else if (lower.containsAny("green", "emerald", "mint")) {
            out = out.replace("#f0c674", "#4ade80").replace("#38bdf8", "#4ade80")
        } else if (lower.containsAny("pink", "rose", "purple", "violet")) {
            out = out.replace("#f0c674", "#f472b6").replace("#38bdf8", "#c084fc")
        } else if (lower.containsAny("light", "white theme", "bright")) {
            out = out.replace("background:#060609", "background:#f5f5f7")
                .replace("color:#f8f7f4", "color:#111116")
                .replace("color:#f8fafc", "color:#111116")
        }
        if (lower.containsAny("contact", "form", "feedback", "enquiry", "inquiry") &&
            !out.contains("id=\"goldyContactCard\"")
        ) {
            val snippet = """
                <div id="goldyContactCard" style="max-width:492px;margin:18px auto 96px;padding:16px;border-radius:20px;background:rgba(20,22,30,.9);border:1px solid rgba(255,255,255,.18);color:#f8fafc;font-family:-apple-system,sans-serif">
                  <h3 style="font-size:16px;margin-bottom:8px">Contact & Quick Feedback</h3>
                  <input placeholder="Your name" style="width:100%;padding:10px;border-radius:10px;border:1px solid rgba(255,255,255,.16);background:#0f1016;color:#fff;margin-bottom:8px">
                  <input placeholder="Phone or email" style="width:100%;padding:10px;border-radius:10px;border:1px solid rgba(255,255,255,.16);background:#0f1016;color:#fff;margin-bottom:8px">
                  <button onclick="this.textContent='Sent! ✓';this.style.background='#4ade80';this.style.color='#000'" style="width:100%;padding:11px;border:none;border-radius:12px;background:#fff;color:#000;font-weight:800;cursor:pointer">Send Message</button>
                </div>
            """.trimIndent()
            out = if (out.contains("</body>")) out.replace("</body>", "$snippet\n</body>") else "$out\n$snippet"
        }
        return out
    }

    private fun cafeApp(title: String, owner: String): String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no">
<title>$title</title>
<style>
*{box-sizing:border-box;margin:0;padding:0;-webkit-tap-highlight-color:transparent}
:root{--bg:#060609;--glass:rgba(24,22,28,.78);--border:rgba(255,255,255,.14);--gold:#f0c674;--ink:#f8f7f4;--muted:#a1a1aa;--ok:#4ade80}
body{background:radial-gradient(circle at 20% 0%,#261d14 0%,#09090d 42%,#040406 100%);color:var(--ink);font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;min-height:100vh;padding-bottom:136px}
.topbar{position:sticky;top:0;z-index:20;display:flex;align-items:center;justify-content:space-between;padding:14px 16px;background:rgba(8,8,12,.76);backdrop-filter:blur(18px);border-bottom:1px solid var(--border)}
.brand{display:flex;align-items:center;gap:10px}
.logo{width:38px;height:38px;border-radius:12px;background:linear-gradient(135deg,#f0c674,#c48b3b);color:#000;display:grid;place-items:center;font-weight:900;font-size:18px}
.brand h1{font-size:17px;letter-spacing:-.2px}
.brand p{font-size:11px;color:var(--muted)}
.pill{background:rgba(240,198,116,.14);border:1px solid rgba(240,198,116,.38);color:var(--gold);font-size:10px;font-weight:700;padding:5px 10px;border-radius:999px}
main{max-width:520px;margin:0 auto;padding:14px}
.hero{background:linear-gradient(145deg,rgba(240,198,116,.18),rgba(20,16,14,.85));border:1px solid rgba(240,198,116,.28);border-radius:24px;padding:18px;margin-bottom:14px}
.hero h2{font-size:21px;line-height:1.2;margin-bottom:6px}
.hero p{font-size:12px;color:#d6d3d1}
.hero-meta{display:flex;gap:8px;margin-top:12px;flex-wrap:wrap}
.chip-info{font-size:11px;background:rgba(255,255,255,.08);padding:4px 10px;border-radius:999px}
.search{width:100%;padding:12px 14px;border-radius:16px;border:1px solid var(--border);background:var(--glass);color:var(--ink);font-size:14px;outline:none;margin-bottom:12px}
.search:focus{border-color:var(--gold)}
.cats{display:flex;gap:8px;overflow-x:auto;padding-bottom:6px;margin-bottom:10px;scrollbar-width:none}
.cats::-webkit-scrollbar{display:none}
.cat{border:1px solid var(--border);background:rgba(255,255,255,.05);color:var(--muted);padding:8px 14px;border-radius:999px;font-size:12px;font-weight:600;white-space:nowrap;cursor:pointer}
.cat.active{background:var(--ink);color:#000;border-color:var(--ink)}
.grid{display:grid;gap:10px}
.item{display:flex;gap:12px;align-items:center;background:var(--glass);border:1px solid var(--border);border-radius:20px;padding:12px;backdrop-filter:blur(12px)}
.thumb{width:58px;height:58px;border-radius:16px;display:grid;place-items:center;font-size:26px;flex-shrink:0;background:linear-gradient(135deg,#2a2118,#141318);border:1px solid rgba(255,255,255,.1)}
.info{flex:1;min-width:0}
.info h3{font-size:14px;font-weight:700;margin-bottom:2px}
.info p{font-size:11px;color:var(--muted);margin-bottom:5px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
.price{font-size:14px;font-weight:800;color:var(--gold)}
.qty-box{display:flex;align-items:center;gap:6px}
.btn-add{background:var(--ink);color:#000;border:none;border-radius:999px;padding:7px 14px;font-size:12px;font-weight:800;cursor:pointer}
.qbtn{width:28px;height:28px;border-radius:50%;border:1px solid var(--border);background:#1b1b22;color:#fff;font-size:15px;font-weight:700;cursor:pointer}
.qval{min-width:16px;text-align:center;font-weight:700;font-size:13px}
.cart-bar{position:fixed;left:12px;right:12px;bottom:76px;z-index:25;max-width:496px;margin:0 auto;display:none;align-items:center;justify-content:space-between;background:linear-gradient(90deg,#f0c674,#f7e0a8);color:#000;padding:12px 16px;border-radius:20px;box-shadow:0 12px 30px rgba(0,0,0,.55);cursor:pointer}
.cart-bar.show{display:flex}
.cart-bar strong{font-size:14px}
.nav{position:fixed;left:14px;right:14px;bottom:10px;z-index:22;max-width:492px;margin:0 auto;height:58px;border-radius:29px;background:rgba(16,16,22,.84);backdrop-filter:blur(22px);border:1px solid rgba(255,255,255,.22);display:flex;align-items:center;padding:4px}
.nav button{flex:1;height:100%;border:none;background:none;color:var(--muted);font-size:12px;font-weight:700;border-radius:25px;cursor:pointer}
.nav button.active{background:#fff;color:#000}
.sheet{position:fixed;inset:0;background:rgba(0,0,0,.72);backdrop-filter:blur(6px);z-index:40;display:none;align-items:flex-end;justify-content:center}
.sheet.open{display:flex}
.sheet-card{width:100%;max-width:520px;max-height:85vh;overflow-y:auto;background:#101016;border:1px solid rgba(255,255,255,.18);border-radius:28px 28px 0 0;padding:18px}
.sheet-card h3{font-size:18px;margin-bottom:12px;display:flex;justify-content:space-between;align-items:center}
.row{display:flex;justify-content:space-between;align-items:center;padding:9px 0;border-bottom:1px solid rgba(255,255,255,.07);font-size:13px}
.inp{width:100%;background:#181820;border:1px solid var(--border);color:#fff;padding:11px 12px;border-radius:12px;margin-top:8px;font-size:13px;outline:none}
.cta{width:100%;margin-top:14px;padding:14px;border:none;border-radius:16px;background:var(--gold);color:#000;font-weight:800;font-size:14px;cursor:pointer}
.toast{position:fixed;top:66px;left:50%;transform:translateX(-50%);background:#fff;color:#000;padding:8px 16px;border-radius:999px;font-size:12px;font-weight:700;z-index:60;opacity:0;pointer-events:none;transition:opacity .2s}
.toast.show{opacity:1}
.empty{text-align:center;color:var(--muted);padding:34px 16px;font-size:13px}
.order-card{background:var(--glass);border:1px solid var(--border);border-radius:18px;padding:14px;margin-bottom:10px}
.badge-ok{color:var(--ok);font-size:11px;font-weight:700}
</style>
</head>
<body>
<header class="topbar">
  <div class="brand">
    <div class="logo">☕</div>
    <div><h1>$title</h1><p>Curated for $owner</p></div>
  </div>
  <span class="pill">OPEN NOW</span>
</header>
<div class="toast" id="toast"></div>

<main id="viewMenu">
  <section class="hero">
    <h2>Fresh brews, warm bites, zero wait.</h2>
    <p>Tap any item to build your order. Use code <strong>GOLD10</strong> for 10% off.</p>
    <div class="hero-meta">
      <span class="chip-info">⭐ 4.9 Rating</span>
      <span class="chip-info">⚡ 12 min prep</span>
      <span class="chip-info">📍 Dine-in & Takeaway</span>
    </div>
  </section>
  <input class="search" id="searchBox" placeholder="Search latte, cold coffee, brownie…">
  <div class="cats" id="cats"></div>
  <div class="grid" id="menuGrid"></div>
</main>

<main id="viewOrders" style="display:none">
  <h2 style="font-size:19px;margin-bottom:12px">Your Orders</h2>
  <div id="ordersList"></div>
</main>

<main id="viewInfo" style="display:none">
  <div class="hero">
    <h2>About $title</h2>
    <p>Crafted offline by Goldy App Maker for $owner. All cart & order data stays saved on your phone.</p>
    <div class="hero-meta">
      <span class="chip-info">8 AM – 11 PM</span>
      <span class="chip-info">Code: GOLD10</span>
      <span class="chip-info">UPI / Cash / Card</span>
    </div>
  </div>
  <button class="cta" onclick="clearData()" style="background:#23232c;color:#fff;border:1px solid var(--border)">Reset Saved Orders</button>
</main>

<div class="cart-bar" id="cartBar" onclick="openCheckout()">
  <div><strong id="cartSummary">0 items • ₹0</strong><div style="font-size:11px;opacity:.75">Tap to review & place order</div></div>
  <strong>Checkout →</strong>
</div>

<nav class="nav">
  <button class="active" onclick="switchTab('Menu',this)">Menu</button>
  <button onclick="switchTab('Orders',this)">Orders</button>
  <button onclick="switchTab('Info',this)">Info</button>
</nav>

<div class="sheet" id="checkoutSheet" onclick="if(event.target===this)closeCheckout()">
  <div class="sheet-card">
    <h3>Your Order <button onclick="closeCheckout()" style="background:none;border:none;color:#fff;font-size:18px;cursor:pointer">✕</button></h3>
    <div id="cartLines"></div>
    <input class="inp" id="custName" value="$owner" placeholder="Your name">
    <input class="inp" id="orderMode" placeholder="Table # or Takeaway note (e.g., Table 4)">
    <input class="inp" id="promoInp" placeholder="Promo code (try GOLD10)" oninput="renderCart()">
    <div class="row" style="border:none;font-size:15px;font-weight:800;padding-top:12px"><span>Total</span><span id="finalTotal">₹0</span></div>
    <button class="cta" onclick="placeOrder()">Place Order</button>
  </div>
</div>

<script>
const MENU = [
  {id:1,name:'Caramel Latte',cat:'Hot',price:189,desc:'Espresso, velvety steamed milk & golden caramel',icon:'☕'},
  {id:2,name:'Classic Cappuccino',cat:'Hot',price:159,desc:'Rich double shot with thick micro-foam',icon:'🍵'},
  {id:3,name:'Masala Cutting Chai',cat:'Hot',price:79,desc:'Cardamom, ginger & slow-brewed Assam leaves',icon:'🫖'},
  {id:4,name:'Iced Cold Coffee',cat:'Cold',price:199,desc:'Chilled espresso shake topped with cream',icon:'🥤'},
  {id:5,name:'Belgian Chocolate Mocha',cat:'Cold',price:229,desc:'Dark cocoa, espresso & crushed ice',icon:'🧋'},
  {id:6,name:'Classic Matcha Tonic',cat:'Cold',price:219,desc:'Japanese ceremonial matcha over citrus fizz',icon:'🌿'},
  {id:7,name:'Grilled Cheese Panini',cat:'Bites',price:249,desc:'Sourdough, aged cheddar & herb butter',icon:'🥪'},
  {id:8,name:'Fudge Walnut Brownie',cat:'Bites',price:169,desc:'Warm dark chocolate brownie square',icon:'🍫'}
];
const CATS = ['All','Hot','Cold','Bites'];
let activeCat='All', q='', cart=JSON.parse(localStorage.getItem('cafe_cart')||'{}');
let orders=JSON.parse(localStorage.getItem('cafe_orders')||'[]');

function toast(msg){const t=document.getElementById('toast');t.textContent=msg;t.classList.add('show');setTimeout(()=>t.classList.remove('show'),1700)}
function save(){localStorage.setItem('cafe_cart',JSON.stringify(cart));localStorage.setItem('cafe_orders',JSON.stringify(orders))}
function renderCats(){
  document.getElementById('cats').innerHTML=CATS.map(c=>'<button class="cat '+(c===activeCat?'active':'')+'" onclick="activeCat=\''+c+'\';renderCats();renderMenu()">'+c+'</button>').join('');
}
function changeQty(id,delta){
  cart[id]=(cart[id]||0)+delta;
  if(cart[id]<=0)delete cart[id];
  save();renderMenu();renderCartBar();
}
function renderMenu(){
  const list=MENU.filter(i=>(activeCat==='All'||i.cat===activeCat)&&(!q||i.name.toLowerCase().includes(q)||i.desc.toLowerCase().includes(q)));
  document.getElementById('menuGrid').innerHTML=list.length?list.map(i=>{
    const qty=cart[i.id]||0;
    const ctrl=qty?'<div class="qty-box"><button class="qbtn" onclick="changeQty('+i.id+',-1)">−</button><span class="qval">'+qty+'</span><button class="qbtn" onclick="changeQty('+i.id+',1)">+</button></div>':'<button class="btn-add" onclick="changeQty('+i.id+',1)">Add</button>';
    return '<div class="item"><div class="thumb">'+i.icon+'</div><div class="info"><h3>'+i.name+'</h3><p>'+i.desc+'</p><div class="price">₹'+i.price+'</div></div>'+ctrl+'</div>';
  }).join(''):'<div class="empty">No menu items match your search.</div>';
}
function totals(){
  let cnt=0,sub=0;
  Object.keys(cart).forEach(k=>{const it=MENU.find(x=>x.id==k);if(it){cnt+=cart[k];sub+=it.price*cart[k]}});
  const promo=(document.getElementById('promoInp')?.value||'').trim().toUpperCase()==='GOLD10'?Math.round(sub*0.1):0;
  const gst=Math.round((sub-promo)*0.05);
  return {cnt,sub,promo,gst,total:sub-promo+gst};
}
function renderCartBar(){
  const t=totals(),bar=document.getElementById('cartBar');
  document.getElementById('cartSummary').textContent=t.cnt+' item'+(t.cnt===1?'':'s')+' • ₹'+t.total;
  bar.classList.toggle('show',t.cnt>0);
}
function renderCart(){
  const t=totals();
  const lines=Object.keys(cart).map(k=>{
    const it=MENU.find(x=>x.id==k);
    return it?'<div class="row"><span>'+it.name+' × '+cart[k]+'</span><strong>₹'+(it.price*cart[k])+'</strong></div>':'';
  }).join('');
  document.getElementById('cartLines').innerHTML=lines+
    (t.promo?'<div class="row" style="color:var(--ok)"><span>Promo GOLD10</span><span>−₹'+t.promo+'</span></div>':'')+
    '<div class="row"><span>GST (5%)</span><span>₹'+t.gst+'</span></div>';
  document.getElementById('finalTotal').textContent='₹'+t.total;
}
function openCheckout(){renderCart();document.getElementById('checkoutSheet').classList.add('open')}
function closeCheckout(){document.getElementById('checkoutSheet').classList.remove('open')}
function placeOrder(){
  const t=totals();if(!t.cnt)return;
  const name=document.getElementById('custName').value.trim()||'$owner';
  const note=document.getElementById('orderMode').value.trim()||'Takeaway';
  const summary=Object.keys(cart).map(k=>{const it=MENU.find(x=>x.id==k);return it?it.name+' x'+cart[k]:''}).filter(Boolean).join(', ');
  orders.unshift({id:'ORD-'+Math.floor(1000+Math.random()*9000),time:new Date().toLocaleTimeString([],{hour:'2-digit',minute:'2-digit'}),name,note,summary,total:t.total});
  cart={};save();closeCheckout();renderMenu();renderCartBar();renderOrders();
  toast('Order placed! Preparing fresh ☕');
  switchTab('Orders',document.querySelectorAll('.nav button')[1]);
}
function renderOrders(){
  document.getElementById('ordersList').innerHTML=orders.length?orders.map(o=>
    '<div class="order-card"><div class="row" style="border:none;padding:0 0 6px"><strong>'+o.id+'</strong><span class="badge-ok">✓ Confirmed • '+o.time+'</span></div><div style="font-size:12px;color:#d4d4d8;margin-bottom:6px">'+o.summary+'</div><div class="row" style="border:none;padding:0;font-size:12px;color:var(--muted)"><span>'+o.name+' • '+o.note+'</span><strong style="color:var(--gold);font-size:14px">₹'+o.total+'</strong></div></div>'
  ).join(''):'<div class="empty">No orders yet. Add something delicious from the menu!</div>';
}
function switchTab(tab,btn){
  ['Menu','Orders','Info'].forEach(t=>document.getElementById('view'+t).style.display=t===tab?'block':'none');
  document.querySelectorAll('.nav button').forEach(b=>b.classList.remove('active'));
  btn.classList.add('active');
  if(tab==='Orders')renderOrders();
}
function clearData(){orders=[];cart={};save();renderMenu();renderCartBar();renderOrders();toast('Cleared saved orders')}
document.getElementById('searchBox').addEventListener('input',e=>{q=e.target.value.trim().toLowerCase();renderMenu()});
renderCats();renderMenu();renderCartBar();renderOrders();
</script>
</body>
</html>
    """.trimIndent()

    private fun fitnessApp(title: String, owner: String): String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no">
<title>$title</title>
<style>
*{box-sizing:border-box;margin:0;padding:0}
body{background:radial-gradient(circle at 80% 0%,#0f291e 0%,#07080a 48%);color:#f8fafc;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;padding:16px 14px 86px}
.hdr{display:flex;justify-content:space-between;align-items:center;margin-bottom:14px}
.hdr h1{font-size:21px}.badge{background:rgba(74,222,128,.16);color:#4ade80;border:1px solid rgba(74,222,128,.35);font-size:10px;font-weight:700;padding:4px 10px;border-radius:999px}
.timer{background:rgba(16,18,22,.85);border:1px solid rgba(255,255,255,.15);border-radius:24px;padding:18px;text-align:center;margin-bottom:14px}
.time{font-size:44px;font-weight:800;font-variant-numeric:tabular-nums;color:#4ade80}
.trow{display:flex;gap:8px;justify-content:center;margin-top:12px}
button{border:1px solid rgba(255,255,255,.18);background:#1b1f27;color:#fff;padding:9px 16px;border-radius:999px;font-weight:700;font-size:12px;cursor:pointer}
button.pri{background:#4ade80;color:#000;border-color:#4ade80}
.card{display:flex;justify-content:space-between;align-items:center;background:rgba(18,20,25,.82);border:1px solid rgba(255,255,255,.12);border-radius:18px;padding:14px;margin-bottom:10px}
.card.done{opacity:.55;border-color:rgba(74,222,128,.4)}
.bar{height:8px;background:#1f2937;border-radius:99px;overflow:hidden;margin:10px 0 6px}
.fill{height:100%;background:linear-gradient(90deg,#4ade80,#38bdf8);width:0%;transition:width .25s}
</style>
</head>
<body>
<div class="hdr"><div><h1>$title</h1><div style="font-size:11px;color:#94a3b8">Coach plan for $owner</div></div><span class="badge" id="pct">0% DONE</span></div>
<div class="timer">
  <div style="font-size:11px;color:#94a3b8;letter-spacing:1px">REST TIMER</div>
  <div class="time" id="clock">01:00</div>
  <div class="trow">
    <button class="pri" onclick="toggle()" id="tBtn">Start</button>
    <button onclick="setSec(60)">60s</button>
    <button onclick="setSec(90)">90s</button>
    <button onclick="resetT()">Reset</button>
  </div>
</div>
<div class="card" style="display:block">
  <div style="display:flex;justify-content:space-between;font-size:13px"><strong>Water Intake</strong><span id="wTxt">0 / 8 glasses</span></div>
  <div class="bar"><div class="fill" id="wFill"></div></div>
  <button class="pri" onclick="addWater()" style="margin-top:6px">+ Add Glass</button>
</div>
<div id="exList"></div>
<script>
const EX=[
  {n:'Push-ups',s:'3 sets × 15 reps'},
  {n:'Bodyweight Squats',s:'3 sets × 20 reps'},
  {n:'Dumbbell Rows',s:'3 sets × 12 reps'},
  {n:'Plank Hold',s:'3 sets × 45 sec'},
  {n:'Jumping Jacks',s:'3 sets × 30 sec'}
];
let done=JSON.parse(localStorage.getItem('fit_done')||'{}'),water=+(localStorage.getItem('fit_water')||0);
let sec=60,base=60,iv=null;
function fmt(s){return String(Math.floor(s/60)).padStart(2,'0')+':'+String(s%60).padStart(2,'0')}
function render(){
  const d=Object.values(done).filter(Boolean).length;
  document.getElementById('pct').textContent=Math.round((d/EX.length)*100)+'% DONE';
  document.getElementById('wTxt').textContent=water+' / 8 glasses';
  document.getElementById('wFill').style.width=Math.min(100,(water/8)*100)+'%';
  document.getElementById('exList').innerHTML=EX.map((e,i)=>'<div class="card '+(done[i]?'done':'')+'"><div><strong>'+e.n+'</strong><div style="font-size:12px;color:#94a3b8">'+e.s+'</div></div><button class="'+(done[i]?'':'pri')+'" onclick="tog('+i+')">'+(done[i]?'Done ✓':'Mark')+'</button></div>').join('');
}
function tog(i){done[i]=!done[i];localStorage.setItem('fit_done',JSON.stringify(done));render()}
function addWater(){water=(water>=12)?0:water+1;localStorage.setItem('fit_water',water);render()}
function setSec(s){base=s;sec=s;document.getElementById('clock').textContent=fmt(sec)}
function resetT(){clearInterval(iv);iv=null;sec=base;document.getElementById('tBtn').textContent='Start';document.getElementById('clock').textContent=fmt(sec)}
function toggle(){
  if(iv){clearInterval(iv);iv=null;document.getElementById('tBtn').textContent='Start';return}
  document.getElementById('tBtn').textContent='Pause';
  iv=setInterval(()=>{sec=Math.max(0,sec-1);document.getElementById('clock').textContent=fmt(sec);if(sec===0){clearInterval(iv);iv=null;document.getElementById('tBtn').textContent='Done!'}},1000);
}
render();
</script>
</body>
</html>
    """.trimIndent()

    private fun expenseApp(title: String, owner: String): String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no">
<title>$title</title>
<style>
*{box-sizing:border-box;margin:0;padding:0}
body{background:#06070a;color:#f8fafc;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;padding:16px 14px 40px}
.bal{background:linear-gradient(135deg,#181c28,#0d0f14);border:1px solid rgba(255,255,255,.16);border-radius:24px;padding:18px;margin-bottom:14px}
.bal small{color:#94a3b8;font-size:11px;letter-spacing:.6px}
.bal h2{font-size:32px;margin:4px 0 10px}
.row2{display:grid;grid-template-columns:1fr 1fr;gap:10px}
.box{background:rgba(255,255,255,.05);padding:10px 12px;border-radius:14px;font-size:12px}
input,select{width:100%;background:#13151d;border:1px solid rgba(255,255,255,.14);color:#fff;padding:11px;border-radius:12px;margin-bottom:8px;font-size:13px}
button{width:100%;background:#fff;color:#000;border:none;padding:12px;border-radius:14px;font-weight:800;cursor:pointer;margin-bottom:14px}
.tx{display:flex;justify-content:space-between;align-items:center;background:#101218;border:1px solid rgba(255,255,255,.1);padding:12px;border-radius:16px;margin-bottom:8px}
.inc{color:#4ade80;font-weight:800}.exp{color:#f87171;font-weight:800}
</style>
</head>
<body>
<h1 style="font-size:20px;margin-bottom:12px">$title <span style="font-size:11px;color:#94a3b8">• $owner</span></h1>
<div class="bal">
  <small>NET BALANCE</small>
  <h2 id="net">₹0</h2>
  <div class="row2">
    <div class="box"><div style="color:#94a3b8">Income</div><strong class="inc" id="incT">₹0</strong></div>
    <div class="box"><div style="color:#94a3b8">Spent</div><strong class="exp" id="expT">₹0</strong></div>
  </div>
</div>
<input id="label" placeholder="Title (e.g., Chai, Freelance, Metro)">
<div class="row2">
  <input id="amt" type="number" placeholder="Amount ₹">
  <select id="type"><option value="exp">Expense (−)</option><option value="inc">Income (+)</option></select>
</div>
<button onclick="addTx()">+ Save Entry</button>
<div id="txList"></div>
<script>
let txs=JSON.parse(localStorage.getItem('goldy_txs')||'[{"id":1,"l":"Pocket / Opening","a":5000,"t":"inc"},{"id":2,"l":"Cold Coffee","a":190,"t":"exp"}]');
function render(){
  let i=0,e=0;txs.forEach(x=>x.t==='inc'?i+=x.a:e+=x.a);
  document.getElementById('incT').textContent='₹'+i;
  document.getElementById('expT').textContent='₹'+e;
  document.getElementById('net').textContent='₹'+(i-e);
  document.getElementById('txList').innerHTML=txs.map(x=>'<div class="tx"><div><strong>'+x.l+'</strong><div style="font-size:11px;color:#94a3b8">'+(x.t==='inc'?'Income':'Expense')+'</div></div><div style="display:flex;align-items:center;gap:10px"><span class="'+x.t+'">'+(x.t==='inc'?'+':'−')+'₹'+x.a+'</span><span onclick="del('+x.id+')" style="color:#71717a;cursor:pointer">✕</span></div></div>').join('');
}
function addTx(){
  const l=document.getElementById('label').value.trim(),a=+document.getElementById('amt').value,t=document.getElementById('type').value;
  if(!l||!a)return;txs.unshift({id:Date.now(),l,a,t});localStorage.setItem('goldy_txs',JSON.stringify(txs));
  document.getElementById('label').value='';document.getElementById('amt').value='';render();
}
function del(id){txs=txs.filter(x=>x.id!==id);localStorage.setItem('goldy_txs',JSON.stringify(txs));render()}
render();
</script>
</body>
</html>
    """.trimIndent()

    private fun shopApp(title: String, owner: String): String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no">
<title>$title</title>
<style>
*{box-sizing:border-box;margin:0;padding:0}
body{background:#060609;color:#f8fafc;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;padding:14px 14px 90px}
header{display:flex;justify-content:space-between;align-items:center;margin-bottom:14px}
.grid{display:grid;grid-template-columns:1fr 1fr;gap:10px}
.p{background:rgba(20,20,26,.85);border:1px solid rgba(255,255,255,.12);border-radius:20px;padding:12px}
.art{height:92px;border-radius:14px;background:linear-gradient(135deg,#1f2330,#0e0f15);display:grid;place-items:center;font-size:36px;margin-bottom:8px}
.p h3{font-size:13px;margin-bottom:2px}.price{color:#38bdf8;font-weight:800;font-size:14px;margin-bottom:8px}
button{width:100%;border:none;border-radius:12px;background:#fff;color:#000;font-weight:800;font-size:12px;padding:8px;cursor:pointer}
.bag{position:fixed;left:14px;right:14px;bottom:14px;background:linear-gradient(90deg,#38bdf8,#818cf8);color:#000;padding:13px 16px;border-radius:18px;display:flex;justify-content:space-between;font-weight:800}
</style>
</head>
<body>
<header><div><h1 style="font-size:19px">$title</h1><div style="font-size:11px;color:#94a3b8">Storefront for $owner</div></div><span id="wishTxt" style="font-size:12px;color:#f472b6">♥ 0</span></header>
<div class="grid" id="grid"></div>
<div class="bag" id="bag"><span id="bagTxt">Bag: 0 items</span><span id="bagAmt">₹0</span></div>
<script>
const P=[
  {id:1,n:'Stealth Hoodie',p:1499,i:'🧥'},{id:2,n:'Noir Sneakers',p:2899,i:'👟'},
  {id:3,n:'Liquid Watch',p:3499,i:'⌚'},{id:4,n:'Studio Buds',p:1999,i:'🎧'},
  {id:5,n:'Canvas Tote',p:699,i:'👜'},{id:6,n:'Shades Pro',p:899,i:'🕶️'}
];
let bag=JSON.parse(localStorage.getItem('shop_bag')||'{}');
function add(id){bag[id]=(bag[id]||0)+1;localStorage.setItem('shop_bag',JSON.stringify(bag));render()}
function render(){
  let c=0,t=0;Object.keys(bag).forEach(k=>{const x=P.find(a=>a.id==k);if(x){c+=bag[k];t+=x.p*bag[k]}});
  document.getElementById('bagTxt').textContent='Bag: '+c+' item'+(c===1?'':'s');
  document.getElementById('bagAmt').textContent='₹'+t;
  document.getElementById('grid').innerHTML=P.map(x=>'<div class="p"><div class="art">'+x.i+'</div><h3>'+x.n+'</h3><div class="price">₹'+x.p+'</div><button onclick="add('+x.id+')">'+(bag[x.id]?'In Bag ('+bag[x.id]+')':'Add to Bag')+'</button></div>').join('');
}
render();
</script>
</body>
</html>
    """.trimIndent()

    private fun generalLiquidApp(title: String, owner: String): String = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no">
<title>$title</title>
<style>
*{box-sizing:border-box;margin:0;padding:0}
body{background:radial-gradient(circle at 15% 0%,#1a1d2b 0%,#060609 50%);color:#f8fafc;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif;min-height:100vh;padding:16px 14px 90px}
.hdr{display:flex;justify-content:space-between;align-items:center;margin-bottom:14px}
.hdr h1{font-size:21px}.tag{background:rgba(255,255,255,.1);border:1px solid rgba(255,255,255,.22);padding:5px 10px;border-radius:999px;font-size:10px;font-weight:700}
.card{background:rgba(20,22,30,.78);border:1px solid rgba(255,255,255,.14);border-radius:20px;padding:14px;margin-bottom:10px;backdrop-filter:blur(14px)}
.row{display:flex;gap:8px;margin-bottom:12px}
input{flex:1;background:rgba(24,26,34,.9);border:1px solid rgba(255,255,255,.18);color:#fff;padding:12px;border-radius:14px;font-size:13px;outline:none}
button.pri{background:#fff;color:#000;border:none;border-radius:14px;padding:0 16px;font-weight:800;cursor:pointer}
.item{display:flex;align-items:center;justify-content:space-between;gap:10px}
.done{text-decoration:line-through;opacity:.5}
.pill{font-size:11px;padding:5px 10px;border-radius:999px;border:1px solid rgba(255,255,255,.2);background:none;color:#fff;cursor:pointer}
</style>
</head>
<body>
<div class="hdr"><div><h1>$title</h1><div style="font-size:11px;color:#94a3b8">Liquid Studio • $owner</div></div><span class="tag" id="stat">0 / 0</span></div>
<div class="row">
  <input id="inp" placeholder="Add a new item in $title…">
  <button class="pri" onclick="add()">Add</button>
</div>
<div id="list"></div>
<script>
const KEY='goldy_app_'+${title.hashCode()};
let items=JSON.parse(localStorage.getItem(KEY)||'[{"id":1,"t":"Launch $title","d":true},{"id":2,"t":"Customize layout & items","d":false}]');
function save(){localStorage.setItem(KEY,JSON.stringify(items))}
function render(){
  const d=items.filter(x=>x.d).length;
  document.getElementById('stat').textContent=d+' / '+items.length+' done';
  document.getElementById('list').innerHTML=items.map(x=>'<div class="card item"><span class="'+(x.d?'done':'')+'" onclick="tog('+x.id+')" style="flex:1;cursor:pointer">'+x.t+'</span><button class="pill" onclick="tog('+x.id+')">'+(x.d?'Undo':'Done')+'</button><button class="pill" onclick="del('+x.id+')">✕</button></div>').join('');
}
function add(){const v=document.getElementById('inp').value.trim();if(!v)return;items.unshift({id:Date.now(),t:v,d:false});document.getElementById('inp').value='';save();render()}
function tog(id){items=items.map(x=>x.id===id?{...x,d:!x.d}:x);save();render()}
function del(id){items=items.filter(x=>x.id!==id);save();render()}
render();
</script>
</body>
</html>
    """.trimIndent()
}
