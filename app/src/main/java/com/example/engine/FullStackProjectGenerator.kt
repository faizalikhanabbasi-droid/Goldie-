package com.example.engine

import android.content.Context
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ProjectFile(val path: String, val content: String)

data class GeneratedProject(
    val name: String,
    val summary: String,
    val files: List<ProjectFile>,
    val domain: String,
    val source: String = "OFFLINE ENGINE"
) {
    val standaloneHtml: String
        get() {
            val css = files.filter { it.path.endsWith(".css") }.joinToString("\n") { it.content }
            val js = files.filter { it.path.endsWith(".js") }.joinToString("\n") { it.content }
            val base = files.firstOrNull { it.path.endsWith("index.html") }?.content
                ?: "<!DOCTYPE html><html><body></body></html>"
            return base
                .replace("<!--GOLDY_CSS-->", "<style>\n$css\n</style>")
                .replace("<!--GOLDY_JS-->", "<script>\n$js\n</script>")
        }
}

/**
 * Production-grade multi-file app/website generator.
 * Ships full working domain blueprints (food delivery, marketplace, generic SaaS)
 * that run completely offline in WebView, and can also assemble AI-generated
 * multi-file projects from Gemini using a robust file-marker protocol.
 */
object FullStackProjectGenerator {
    private const val TAG = "FullStackProjectGenerator"

    /**
     * True when the user is asking for a real app/website/product build rather than a
     * generic code question. Domain blueprints (Zomato/Amazon class) always match.
     */
    fun matches(prompt: String): Boolean {
        val lower = prompt.lowercase()
        val domainHit = lower.containsAny(
            "zomato", "swiggy", "food delivery", "delivery app", "restaurant app", "order food",
            "amazon", "flipkart", "ecommerce", "e-commerce", "marketplace", "shopping app",
            "online store", "cart app", "shop app", "grocery", "bigbasket", "blinkit", "zepto",
            "ola", "uber", "taxi", "ride booking", "netflix", "youtube clone", "instagram clone",
            "whatsapp clone", "twitter clone", "facebook", "airbnb", "booking", "hotel",
            "fitness app", "gym app", "recipe app", "notes app", "music app", "finance app",
            "wallet", "bank app", "quiz app", "chat app", "dating app", "travel app", "news app",
            "blog", "portfolio", "dashboard", "admin panel", "crm", "inventory", "pos ",
            "kirana", "dukaan", "store", "website", "web app", "webapp", "landing page"
        )
        val buildVerb = lower.containsAny(
            "make", "build", "create", "design", "generate", "banao", "bana", "banaa",
            "banaye", "banaiye", "develop", "code", "ready", "chahiye", "chahie"
        )
        val appWord = lower.containsAny("app", "application", "website", "site", "platform", "software", "portal")
        return domainHit || (appWord && buildVerb)
    }

    fun generate(prompt: String, userName: String): GeneratedProject {
        val lower = prompt.lowercase()
        val owner = userName.ifBlank { "Faiz" }
        return when {
            lower.containsAny("zomato", "swiggy", "food delivery", "delivery app", "restaurant app", "order food", "biryani", "pizza app", "cafe app", "menu app") ->
                foodDeliveryProject(prompt.trim().ifBlank { "Goldy Eats" }, owner)
            lower.containsAny("amazon", "flipkart", "ecommerce", "e-commerce", "marketplace", "shopping app", "online store", "cart app", "shop app") ->
                marketplaceProject(prompt.trim().ifBlank { "Goldy Mart" }, owner)
            else -> genericProject(prompt.trim().ifBlank { "My App" }, owner)
        }
    }

    private fun String.containsAny(vararg keys: String): Boolean = keys.any { contains(it) }

    private fun htmlShell(title: String, themeAttr: String, body: String): String = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<meta name="theme-color" content="#0b0b10">
<title>$title</title>
<!--GOLDY_CSS-->
</head>
<body $themeAttr>
<div id="app"></div>
<div id="toast" class="toast"></div>
<div id="modal" class="modal-backdrop" onclick="if(event.target===this)closeModal()"><div id="modalBody" class="modal-card"></div></div>
<!--GOLDY_JS-->
</body>
</html>
"""

    private val sharedBaseCss = """
:root{--bg:#0b0b10;--surface:#15151d;--surface2:#1d1d28;--line:rgba(255,255,255,.10);--text:#f6f6f8;--muted:#9a9aa8;--gold:#f5c542;--red:#ef4444;--green:#34d399;--blue:#38bdf8;--radius:16px}
body.light{--bg:#f6f6f9;--surface:#fff;--surface2:#f0f0f5;--line:rgba(0,0,0,.10);--text:#15151b;--muted:#666678}
*{box-sizing:border-box;margin:0;padding:0;-webkit-tap-highlight-color:transparent}
body{background:var(--bg);color:var(--text);font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;min-height:100vh;padding-bottom:76px}
button,input,select{font:inherit;color:inherit}
button{cursor:pointer;border:none;background:none}
.app-shell{max-width:1080px;margin:0 auto;padding:0 14px}
.topbar{position:sticky;top:0;z-index:30;background:color-mix(in srgb,var(--bg) 88%,transparent);backdrop-filter:blur(16px);border-bottom:1px solid var(--line);padding:12px 14px}
.topbar-in{max-width:1080px;margin:0 auto;display:flex;align-items:center;gap:10px}
.brand{font-weight:900;font-size:18px;letter-spacing:-.4px;display:flex;align-items:center;gap:7px;white-space:nowrap}
.brand b{color:var(--gold)}
.search{flex:1;display:flex;align-items:center;gap:8px;background:var(--surface);border:1px solid var(--line);border-radius:999px;padding:9px 14px;min-width:0}
.search input{flex:1;background:none;border:none;outline:none;font-size:13px;min-width:0}
.icon-btn{width:36px;height:36px;border-radius:50%;background:var(--surface);border:1px solid var(--line);display:grid;place-items:center;font-size:16px;flex-shrink:0;position:relative}
.badge-count{position:absolute;top:-4px;right:-4px;background:var(--gold);color:#111;font-size:10px;font-weight:800;min-width:17px;height:17px;border-radius:9px;display:grid;place-items:center;padding:0 4px}
.hero{border-radius:22px;padding:24px 20px;margin:14px 0;background:linear-gradient(125deg,#262016,#191923 60%,#12121b);border:1px solid var(--line);position:relative;overflow:hidden}
.hero h1{font-size:26px;line-height:1.15;letter-spacing:-.6px;max-width:520px}
.hero p{color:var(--muted);font-size:13px;margin-top:8px;max-width:480px;line-height:1.5}
.hero .cta{margin-top:16px;display:flex;gap:8px;flex-wrap:wrap}
.pill{padding:9px 16px;border-radius:999px;background:var(--gold);color:#111;font-weight:800;font-size:12px}
.pill.ghost{background:var(--surface2);color:var(--text);border:1px solid var(--line)}
.section-title{font-size:16px;font-weight:800;margin:18px 0 10px;display:flex;align-items:center;justify-content:space-between}
.section-title small{color:var(--muted);font-weight:500;font-size:11px}
.chips{display:flex;gap:7px;overflow-x:auto;padding-bottom:4px;scrollbar-width:none}
.chips::-webkit-scrollbar{display:none}
.chip{padding:7px 13px;border-radius:999px;background:var(--surface);border:1px solid var(--line);font-size:12px;white-space:nowrap;font-weight:600}
.chip.active{background:var(--gold);color:#111;border-color:var(--gold)}
.grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(180px,1fr));gap:12px}
.card{background:var(--surface);border:1px solid var(--line);border-radius:var(--radius);overflow:hidden;display:flex;flex-direction:column;transition:transform .18s ease,border-color .18s}
.card:hover{transform:translateY(-2px);border-color:rgba(245,197,66,.45)}
.thumb{height:108px;display:grid;place-items:center;font-size:40px;position:relative;background:linear-gradient(135deg,var(--c1,#2a2a38),var(--c2,#15151f))}
.discount{position:absolute;top:8px;left:8px;background:var(--gold);color:#111;font-size:10px;font-weight:900;padding:3px 7px;border-radius:6px}
.fav{position:absolute;top:8px;right:8px;width:26px;height:26px;border-radius:50%;background:rgba(0,0,0,.45);color:#fff;font-size:13px}
.card-body{padding:11px;display:flex;flex-direction:column;gap:5px;flex:1}
.card-title{font-size:13px;font-weight:700;line-height:1.3}
.muted{color:var(--muted);font-size:11px}
.price{font-size:15px;font-weight:900;color:var(--gold)}
.price s{color:var(--muted);font-size:11px;font-weight:500;margin-left:5px}
.row-between{display:flex;align-items:center;justify-content:space-between;gap:8px}
.btn{padding:9px 14px;border-radius:10px;background:var(--gold);color:#111;font-weight:800;font-size:12px}
.btn.secondary{background:var(--surface2);color:var(--text);border:1px solid var(--line)}
.btn.danger{background:var(--red);color:#fff}
.btn.full{width:100%}
.bottomnav{position:fixed;bottom:0;left:0;right:0;z-index:30;background:color-mix(in srgb,var(--surface) 94%,transparent);backdrop-filter:blur(16px);border-top:1px solid var(--line);display:flex;justify-content:space-around;padding:7px 6px calc(7px + env(safe-area-inset-bottom))}
.bottomnav button{display:flex;flex-direction:column;align-items:center;gap:2px;font-size:10px;color:var(--muted);padding:4px 10px;border-radius:10px;min-width:56px}
.bottomnav button.active{color:var(--gold);background:rgba(245,197,66,.10)}
.bottomnav span{font-size:18px}
.toast{position:fixed;bottom:82px;left:50%;transform:translateX(-50%) translateY(20px);background:var(--text);color:var(--bg);padding:10px 16px;border-radius:999px;font-size:12px;font-weight:700;opacity:0;pointer-events:none;transition:.22s;z-index:60;white-space:nowrap;max-width:90vw;overflow:hidden;text-overflow:ellipsis}
.toast.show{opacity:1;transform:translateX(-50%) translateY(0)}
.modal-backdrop{position:fixed;inset:0;background:rgba(0,0,0,.75);display:none;align-items:flex-end;justify-content:center;z-index:50;backdrop-filter:blur(4px)}
.modal-backdrop.open{display:flex}
.modal-card{width:100%;max-width:560px;max-height:88vh;overflow-y:auto;background:var(--surface);border:1px solid var(--line);border-radius:22px 22px 0 0;padding:18px}
.modal-head{display:flex;align-items:center;justify-content:space-between;margin-bottom:12px;font-weight:900;font-size:16px}
.field{display:flex;flex-direction:column;gap:5px;margin-bottom:11px}
.field label{font-size:11px;color:var(--muted);font-weight:700}
.field input,.field select,.field textarea{background:var(--surface2);border:1px solid var(--line);border-radius:10px;padding:10px 12px;font-size:13px;outline:none;width:100%}
.field input:focus,.field textarea:focus,.field select:focus{border-color:var(--gold)}
.list-row{display:flex;align-items:center;gap:10px;padding:10px 0;border-bottom:1px solid var(--line)}
.qty{display:flex;align-items:center;gap:8px;background:var(--surface2);border-radius:999px;padding:3px 6px}
.qty button{width:24px;height:24px;border-radius:50%;background:var(--gold);color:#111;font-weight:900}
.stars{color:var(--gold);font-size:11px}
.empty{text-align:center;padding:48px 16px;color:var(--muted)}
.empty .em{font-size:46px;display:block;margin-bottom:10px}
.profile-head{display:flex;align-items:center;gap:14px;padding:18px;background:var(--surface);border:1px solid var(--line);border-radius:18px;margin:14px 0}
.avatar{width:52px;height:52px;border-radius:50%;background:linear-gradient(135deg,var(--gold),#e11d48);display:grid;place-items:center;font-weight:900;font-size:20px;color:#111}
.banner{padding:10px 13px;border-radius:12px;background:rgba(52,211,153,.12);border:1px solid rgba(52,211,153,.3);color:var(--green);font-size:12px;margin:10px 0}
.credit{text-align:center;color:var(--muted);font-size:10px;padding:18px 0 8px}
@media(min-width:720px){.bottomnav{border-radius:18px;bottom:14px;left:50%;transform:translateX(-50%);width:auto;min-width:360px}.grid{grid-template-columns:repeat(auto-fill,minmax(210px,1fr))}}
"""

    private fun foodDeliveryProject(title: String, owner: String): GeneratedProject {
        val safeTitle = title.replace("\"", "\\\"").take(48)
        val dataJs = """const RESTAURANTS = [
{id:'r1',name:'Biryani Blues',emoji:'🍛',cuisine:'Biryani • Mughlai • Kebab',rating:4.7,time:'28 min',fee:29,c1:'#4b2e1e',c2:'#1b1410',off:'50% OFF',items:[
{id:'d1',name:'Hyderabadi Dum Biryani',price:329,mrp:459,veg:false,emoji:'🍚',desc:'Slow-cooked basmati, saffron, tender chicken & mint raita'},
{id:'d2',name:'Galouti Kebab Plate',price:289,mrp:399,veg:false,emoji:'🍢',desc:'Melt-in-mouth Lucknowi kebabs with warqi paratha'},
{id:'d3',name:'Paneer Tikka Biryani',price:279,mrp:379,veg:true,emoji:'🥘',desc:'Smoky paneer, fried onions & fragrant basmati'},
{id:'d4',name:'Chicken 65',price:239,mrp:319,veg:false,emoji:'🍗',desc:'Crispy spiced bites with curry leaf & green chilli'}]},
{id:'r2',name:'Pizza Studio',emoji:'🍕',cuisine:'Italian • Pizza • Pasta',rating:4.6,time:'24 min',fee:0,c1:'#2e2438',c2:'#14101c',off:'FREE DELIVERY',items:[
{id:'d5',name:'Margherita Classica',price:299,mrp:449,veg:true,emoji:'🍕',desc:'San Marzano tomato, fresh mozzarella & basil'},
{id:'d6',name:'Peri Peri Chicken Pizza',price:399,mrp:549,veg:false,emoji:'🍕',desc:'Spicy peri peri chicken, jalapeno & extra cheese'},
{id:'d7',name:'Truffle Mushroom Pasta',price:349,mrp:469,veg:true,emoji:'🍝',desc:'Creamy truffle sauce, button mushroom & parmesan'},
{id:'d8',name:'Garlic Breadsticks',price:149,mrp:199,veg:true,emoji:'🥖',desc:'Oven-baked with herb butter & marinara dip'}]},
{id:'r3',name:'Wok & Roll',emoji:'🍜',cuisine:'Chinese • Asian • Momos',rating:4.5,time:'31 min',fee:35,c1:'#1b3a34',c2:'#0f1c1a',off:'₹100 OFF',items:[
{id:'d9',name:'Hakka Noodles',price:219,mrp:299,veg:true,emoji:'🍜',desc:'Wok-tossed noodles, crunchy veggies & soy'},
{id:'d10',name:'Chilli Chicken',price:279,mrp:369,veg:false,emoji:'🥡',desc:'Crispy chicken in spicy ginger-soy glaze'},
{id:'d11',name:'Steamed Chicken Momos',price:189,mrp:259,veg:false,emoji:'🥟',desc:'8 juicy momos with fiery red chutney'},
{id:'d12',name:'Thai Green Curry',price:319,mrp:419,veg:true,emoji:'🍲',desc:'Coconut milk, Thai basil & jasmine rice'}]},
{id:'r4',name:'The Burger Lab',emoji:'🍔',cuisine:'Burgers • Fries • Shakes',rating:4.8,time:'22 min',fee:19,c1:'#3d2a12',c2:'#1a1208',off:'BUY 1 GET 1',items:[
{id:'d13',name:'Smash Classic Burger',price:249,mrp:349,veg:false,emoji:'🍔',desc:'Double smashed patty, cheddar, pickles & house sauce'},
{id:'d14',name:'Crispy Veg Burger',price:189,mrp:269,veg:true,emoji:'🍔',desc:'Golden veggie patty, lettuce & chipotle mayo'},
{id:'d15',name:'Loaded Peri Fries',price:159,mrp:219,veg:true,emoji:'🍟',desc:'Crispy fries, cheese sauce & peri peri dust'},
{id:'d16',name:'Belgian Chocolate Shake',price:179,mrp:239,veg:true,emoji:'🥤',desc:'Thick cocoa shake topped with whipped cream'}]},
{id:'r5',name:'Chaat Bazaar',emoji:'🥨',cuisine:'Street Food • Chaat • Sweets',rating:4.4,time:'19 min',fee:0,c1:'#3c2e16',c2:'#1b150c',off:'20% OFF',items:[
{id:'d17',name:'Pani Puri (8 pcs)',price:99,mrp:139,veg:true,emoji:'🥨',desc:'Crisp puris, spiced potato & mint-chilli water'},
{id:'d18',name:'Dahi Bhalla',price:119,mrp:159,veg:true,emoji:'🥣',desc:'Soft lentil dumplings, curd, tamarind & sev'},
{id:'d19',name:'Aloo Tikki Chaat',price:139,mrp:189,veg:true,emoji:'🥔',desc:'Pan-fried potato patties with chutneys & yoghurt'},
{id:'d20',name:'Gulab Jamun (2 pcs)',price:89,mrp:119,veg:true,emoji:'🍯',desc:'Warm khoya dumplings in cardamom syrup'}]},
{id:'r6',name:'Green Bowl',emoji:'🥗',cuisine:'Healthy • Salads • Bowls',rating:4.6,time:'26 min',fee:25,c1:'#1c3d24',c2:'#0e1c12',off:'15% OFF',items:[
{id:'d21',name:'Grilled Paneer Bowl',price:279,mrp:359,veg:true,emoji:'🥗',desc:'Quinoa, grilled paneer, avocado & citrus dressing'},
{id:'d22',name:'Chicken Caesar Wrap',price:259,mrp:329,veg:false,emoji:'🌯',desc:'Chargrilled chicken, romaine & parmesan'},
{id:'d23',name:'Berry Yogurt Parfait',price:169,mrp:219,veg:true,emoji:'🫐',desc:'Greek curd, fresh berries & granola crunch'}]}
];
const CATEGORIES = ['All','Biryani','Pizza','Chinese','Burgers','Street Food','Healthy','Desserts','Veg Only'];
"""

        val appJs = """let state = JSON.parse(localStorage.getItem('goldy_eats_state')||'null')||{tab:'home',cart:{},orders:[],favs:[],address:'Home • Connaught Place, New Delhi',cat:'All',q:'',sort:'rating',theme:'dark',user:'$owner'};
const save=()=>localStorage.setItem('goldy_eats_state',JSON.stringify(state));
const toast=(m)=>{const t=document.getElementById('toast');t.textContent=m;t.classList.add('show');clearTimeout(t._x);t._x=setTimeout(()=>t.classList.remove('show'),1900)};
const esc=(s)=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const allItems=()=>RESTAURANTS.flatMap(r=>r.items.map(i=>({...i,rid:r.id,rname:r.name,rtime:r.time})));
const cartList=()=>Object.entries(state.cart).map(([id,q])=>({...allItems().find(i=>i.id===id),q})).filter(i=>i.id);
const cartCount=()=>cartList().reduce((s,i)=>s+i.q,0);
const subtotal=()=>cartList().reduce((s,i)=>s+i.price*i.q,0);
const go=(tab)=>{state.tab=tab;save();render();window.scrollTo({top:0,behavior:'smooth'})};
const openModal=(html)=>{document.getElementById('modalBody').innerHTML=html;document.getElementById('modal').classList.add('open')};
const closeModal=()=>document.getElementById('modal').classList.remove('open');
function addToCart(id){state.cart[id]=(state.cart[id]||0)+1;save();render();toast('Added to cart')}
function setQty(id,d){const n=(state.cart[id]||0)+d;if(n<=0)delete state.cart[id];else state.cart[id]=n;save();render()}
function toggleFav(id){const i=state.favs.indexOf(id);if(i<0){state.favs.push(id);toast('Saved to favourites')}else{state.favs.splice(i,1);toast('Removed from favourites')}save();render()}
function openItem(id){const it=allItems().find(x=>x.id===id);if(!it)return;
openModal('<div class="modal-head"><span>'+esc(it.name)+'</span><button onclick="closeModal()">✕</button></div>'+
'<div class="thumb" style="height:140px;border-radius:14px;background:linear-gradient(135deg,'+(RESTAURANTS.find(r=>r.id===it.rid).c1)+','+(RESTAURANTS.find(r=>r.id===it.rid).c2)+')">'+it.emoji+'</div>'+
'<div style="margin-top:12px" class="row-between"><div class="price">₹'+it.price+' <s>₹'+it.mrp+'</s></div><div class="muted">'+(it.veg?'🟢 Veg':'🔴 Non-veg')+' • ⭐ 4.'+(3+it.price%6)+'</div></div>'+
'<p class="muted" style="margin:10px 0;line-height:1.5">'+esc(it.desc)+'</p>'+
'<p class="muted">From <b>'+esc(it.rname)+'</b> • '+it.rtime+' delivery</p>'+
'<button class="btn full" style="margin-top:14px" onclick="addToCart(\''+it.id+'\');closeModal()">Add to Cart • ₹'+it.price+'</button>')}
function openRestaurant(rid){const r=RESTAURANTS.find(x=>x.id===rid);if(!r)return;
openModal('<div class="modal-head"><span>'+r.emoji+' '+esc(r.name)+'</span><button onclick="closeModal()">✕</button></div>'+
'<div class="banner">'+esc(r.off)+' • '+r.time+' • ₹'+r.fee+' delivery • ⭐ '+r.rating+'</div>'+
r.items.map(i=>'<div class="list-row"><div style="font-size:28px">'+i.emoji+'</div><div style="flex:1"><div class="card-title">'+esc(i.name)+'</div><div class="muted">₹'+i.price+' • '+(i.veg?'🟢':'🔴')+'</div></div><button class="btn" onclick="addToCart(\''+i.id+'\')">ADD</button></div>').join(''))}
function placeOrder(){const items=cartList();if(!items.length){toast('Your cart is empty');return}
const code=(document.getElementById('coupon')?.value||'').trim().toUpperCase();let disc=0;
if(code==='GOLDY50'||code==='ZOMATO50')disc=Math.round(subtotal()*0.5);
else if(code==='FREEDEL')disc=29;
const total=Math.max(0,subtotal()-disc+29);
const order={id:'GY'+Math.floor(100000+Math.random()*900000),items:items.map(i=>({name:i.name,q:i.q,price:i.price})),total,total0:subtotal(),disc,address:state.address,date:new Date().toLocaleString(),status:0};
state.orders.unshift(order);state.cart={};save();closeModal();go('orders');toast('Order placed! Live tracking started')}
function advanceOrder(id){const o=state.orders.find(x=>x.id===id);if(o&&o.status<3){o.status++;save();render();toast(['','Restaurant confirmed','Preparing your food','Out for delivery','Delivered!'][o.status])}}
function checkout(){if(!cartList().length){toast('Add something first');return}
openModal('<div class="modal-head"><span>Checkout</span><button onclick="closeModal()">✕</button></div>'+
'<div class="field"><label>Delivery address</label><input id="coAddr" value="'+esc(state.address)+'"></div>'+
'<div class="field"><label>Coupon (try GOLDY50 or FREEDEL)</label><input id="coupon" placeholder="Enter code"></div>'+
'<div class="banner">Subtotal ₹'+subtotal()+' • Delivery ₹29 • Taxes included</div>'+
'<div class="row-between" style="margin:12px 0"><b>Total</b><div class="price">₹'+(subtotal()+29)+'</div></div>'+
'<button class="btn full" onclick="state.address=document.getElementById(\'coAddr\').value||state.address;placeOrder()">Place Order</button>')}
function setAddress(){openModal('<div class="modal-head"><span>Delivery Location</span><button onclick="closeModal()">✕</button></div>'+
'<div class="field"><label>Address</label><input id="addrInput" value="'+esc(state.address)+'"></div>'+
'<button class="btn full" onclick="state.address=document.getElementById(\'addrInput\').value||state.address;save();closeModal();render();toast(\'Location updated\')">Save Location</button>')}
function render(){document.body.className=state.theme==='light'?'light':'';
const app=document.getElementById('app');let body='';
const header='<div class="topbar"><div class="topbar-in"><div class="brand">🛵 <b>$safeTitle</b></div>'+
'<div class="search"><span>🔍</span><input id="q" placeholder="Search restaurants or dishes..." value="'+esc(state.q)+'"></div>'+
'<button class="icon-btn" onclick="state.theme=state.theme===\'dark\'?\'light\':\'dark\';save();render()">'+(state.theme==='dark'?'☀️':'🌙')+'</button>'+
'<button class="icon-btn" onclick="go(\'cart\')">🛒<span class="badge-count">'+cartCount()+'</span></button></div></div>';
if(state.tab==='home'){
const q=state.q.toLowerCase();
let cards=RESTAURANTS.filter(r=>!q||r.name.toLowerCase().includes(q)||r.cuisine.toLowerCase().includes(q)||r.items.some(i=>i.name.toLowerCase().includes(q)));
body='<div class="app-shell"><div class="hero"><div class="muted" style="color:var(--gold);font-weight:800;letter-spacing:1px">DELIVERING TO '+esc(state.address.split('•')[0].trim().toUpperCase())+'</div>'+
'<h1>Cravings? Delivered in minutes.</h1><p>Real restaurants, live order tracking, exclusive coupons & your favourite dishes — all in one place.</p>'+
'<div class="cta"><button class="pill" onclick="document.getElementById(\'q\').focus()">Explore Food</button><button class="pill ghost" onclick="setAddress()">📍 Change Address</button></div></div>'+
'<div class="section-title">Filter by category</div><div class="chips">'+CATEGORIES.map(c=>'<button class="chip '+(state.cat===c?'active':'')+'" onclick="state.cat=\''+c+'\';save();render()">'+c+'</button>').join('')+'</div>'+
'<div class="section-title">Restaurants near you <small>'+cards.length+' outlets</small></div><div class="grid">'+
cards.map(r=>'<div class="card" onclick="openRestaurant(\''+r.id+'\')"><div class="thumb" style="--c1:'+r.c1+';--c2:'+r.c2+'"><span class="discount">'+esc(r.off)+'</span>'+r.emoji+'</div>'+
'<div class="card-body"><div class="row-between"><div class="card-title">'+esc(r.name)+'</div><span class="stars">★ '+r.rating+'</span></div>'+
'<div class="muted">'+esc(r.cuisine)+'</div><div class="row-between"><span class="muted">🕒 '+r.time+' • ₹'+r.fee+' fee</span><span class="muted">'+r.items.length+' dishes</span></div></div></div>').join('')+'</div>'+
(state.cat==='Veg Only'?'<div class="section-title">Pure Veg Picks</div><div class="grid">'+allItems().filter(i=>i.veg).slice(0,6).map(dishCard).join('')+'</div>':'')+
'<div class="credit">Created by Faiz • Goldy Full-Stack Studio</div></div>';
}else if(state.tab==='search'){
const q=state.q.toLowerCase();const list=allItems().filter(i=>!q||i.name.toLowerCase().includes(q)||i.desc.toLowerCase().includes(q)||i.rname.toLowerCase().includes(q));
body='<div class="app-shell"><div class="section-title">Search dishes <small>'+list.length+' results</small></div>'+
(state.cat==='Veg Only'?'<div class="chips"><button class="chip active">🟢 Pure Veg</button><button class="chip" onclick="state.cat=\'All\';save();render()">Show All</button></div>':'')+
'<div class="grid">'+list.map(dishCard).join('')+'</div><div class="credit">Created by Faiz • Goldy Full-Stack Studio</div></div>';
}else if(state.tab==='cart'){
const items=cartList();
body='<div class="app-shell"><div class="section-title">Your Cart <small>'+cartCount()+' items</small></div>'+
(items.length?items.map(i=>'<div class="card" style="padding:12px;margin-bottom:10px;flex-direction:row;align-items:center"><div style="font-size:30px">'+i.emoji+'</div><div style="flex:1;margin-left:10px"><div class="card-title">'+esc(i.name)+'</div><div class="muted">'+esc(i.rname)+' • ₹'+i.price+'</div></div><div class="qty"><button onclick="setQty(\''+i.id+'\',-1)">−</button><b>'+i.q+'</b><button onclick="setQty(\''+i.id+'\',1)">+</button></div></div>').join('')+
'<div class="card" style="padding:14px"><div class="row-between"><span>Subtotal</span><b>₹'+subtotal()+'</b></div><div class="row-between" style="margin-top:6px"><span>Delivery</span><b>₹29</b></div>'+
'<div class="row-between" style="margin-top:10px;padding-top:10px;border-top:1px solid var(--line)"><b>To Pay</b><div class="price">₹'+(subtotal()+29)+'</div></div>'+
'<button class="btn full" style="margin-top:14px" onclick="checkout()">Proceed to Checkout</button></div>'
:'<div class="empty"><span class="em">🛒</span>Your cart is empty.<br><button class="pill" style="margin-top:14px" onclick="go(\'home\')">Browse Restaurants</button></div>')+
'<div class="credit">Created by Faiz • Goldy Full-Stack Studio</div></div>';
}else if(state.tab==='orders'){
const steps=['Confirmed','Preparing','Out for delivery','Delivered'];
body='<div class="app-shell"><div class="section-title">Your Orders <small>'+state.orders.length+' total</small></div>'+
(state.orders.length?state.orders.map(o=>'<div class="card" style="padding:14px;margin-bottom:12px"><div class="row-between"><b>#'+o.id+'</b><span class="stars">'+o.date+'</span></div>'+
'<div class="muted" style="margin:6px 0">'+o.items.map(x=>x.q+' × '+esc(x.name)).join(', ')+'</div>'+
'<div class="banner" style="margin:8px 0">'+steps[o.status]+' • '+esc(o.address)+'</div>'+
'<div style="display:flex;gap:4px;margin:8px 0">'+steps.map((s,i)=>'<div style="flex:1;height:5px;border-radius:3px;background:'+(i<=o.status?'var(--gold)':'var(--line)')+'"></div>').join('')+'</div>'+
'<div class="row-between"><div class="price">₹'+o.total+'</div>'+(o.status<3?'<button class="btn" onclick="advanceOrder(\''+o.id+'\')">Simulate Next Step →</button>':'<span class="muted">✅ Delivered</span>')+'</div></div>').join('')
:'<div class="empty"><span class="em">📦</span>No orders yet.<br><button class="pill" style="margin-top:14px" onclick="go(\'home\')">Order Now</button></div>')+
'<div class="credit">Created by Faiz • Goldy Full-Stack Studio</div></div>';
}else{
body='<div class="app-shell"><div class="profile-head"><div class="avatar">'+esc(state.user[0].toUpperCase())+'</div><div><b>'+esc(state.user)+'</b><div class="muted">Goldy Member • '+state.orders.length+' orders placed</div></div></div>'+
'<div class="card" style="padding:14px;margin-bottom:10px"><div class="card-title">📍 Delivery Address</div><div class="muted" style="margin:6px 0">'+esc(state.address)+'</div><button class="btn secondary" onclick="setAddress()">Change</button></div>'+
'<div class="card" style="padding:14px"><div class="card-title">♥ Saved Favourites</div><div class="muted" style="margin:6px 0">'+state.favs.length+' dishes saved</div>'+
(state.favs.length?'<div class="grid" style="margin-top:10px">'+state.favs.map(id=>allItems().find(x=>x.id===id)).filter(Boolean).map(dishCard).join('')+'</div>':'<div class="muted">Tap ♥ on any dish to save it here.</div>')+'</div>'+
'<div class="credit">Created by Faiz • Goldy Full-Stack Studio</div></div>';
}
function dishCard(i){return '<div class="card"><div class="thumb" style="--c1:'+(RESTAURANTS.find(r=>r.id===i.rid).c1)+';--c2:'+(RESTAURANTS.find(r=>r.id===i.rid).c2)+'">'+
(i.veg?'<span class="discount" style="background:#34d399;color:#052e16">VEG</span>':'')+i.emoji+
'<button class="fav" onclick="event.stopPropagation();toggleFav(\''+i.id+'\')">'+(state.favs.includes(i.id)?'♥':'♡')+'</button></div>'+
'<div class="card-body" onclick="openItem(\''+i.id+'\')"><div class="row-between"><div class="card-title">'+esc(i.name)+'</div><span class="stars">★ 4.'+(3+i.price%6)+'</span></div>'+
'<div class="muted">'+esc(i.rname)+' • '+i.rtime+'</div><div class="row-between"><div class="price">₹'+i.price+' <s>₹'+i.mrp+'</s></div><button class="btn" onclick="event.stopPropagation();addToCart(\''+i.id+'\')">ADD +</button></div></div></div>'}
app.innerHTML=header+body+'<div class="bottomnav">'+
[['home','🏠','Home'],['search','🔎','Search'],['cart','🛒','Cart'],['orders','📦','Orders'],['profile','👤','Profile']]
.map(([id,ic,lb])=>'<button class="'+(state.tab===id?'active':'')+'" onclick="go(\''+id+'\')"><span>'+ic+'</span>'+lb+'</button>').join('')+'</div>';
}
document.getElementById('q').addEventListener('input',e=>{state.q=e.target.value;save();render();const el=document.getElementById('q');el.focus();el.setSelectionRange(el.value.length,el.value.length)});
render();
"""

        return GeneratedProject(
            name = safeTitle,
            summary = "Full restaurant discovery + ordering platform: 6 restaurants, 23 dishes, cart, coupons, live order tracking, favourites, address & profile, persisted in localStorage.",
            domain = "Food Delivery",
            files = listOf(
                ProjectFile("index.html", htmlShell(safeTitle, "", "")),
                ProjectFile("styles.css", sharedBaseCss),
                ProjectFile("data.js", dataJs),
                ProjectFile("app.js", appJs),
                ProjectFile("README.md", "# $safeTitle\n\nGenerated by Goldy Full-Stack Studio for $owner.\n\nOpen `index.html` in any browser or convert to Android APK with Goldy APK Converter.\n\n## Features\n- Restaurant browsing, category chips & live dish search\n- Veg filter, ratings, offers, delivery fee & ETA\n- Dish detail sheet, wishlist, cart quantity controls\n- Coupons: `GOLDY50` (50% off), `FREEDEL` (free delivery)\n- Checkout, address management, order tracking & history\n- Dark/light theme + localStorage persistence\n")
            )
        )
    }

    private fun marketplaceProject(title: String, owner: String): GeneratedProject {
        val safeTitle = title.replace("\"", "\\\"").take(48)
        val dataJs = """const PRODUCTS = [
{id:'p1',name:'Nova Pro 5G Smartphone',cat:'Electronics',price:34999,mrp:49999,rating:4.7,emoji:'📱',c1:'#1e293b',c2:'#0f172a',stock:14,brand:'Nova',seller:'Goldy Retail',specs:'6.7 AMOLED • 256GB • 50MP Camera • 5000mAh',desc:'Flagship performance with a 120Hz display, all-day battery and pro-grade night photography.'},
{id:'p2',name:'Aero Noise-Cancel Headphones',cat:'Electronics',price:7999,mrp:12999,rating:4.6,emoji:'🎧',c1:'#312e81',c2:'#17153a',stock:31,brand:'Aero',seller:'SoundHub',specs:'40h battery • ANC • Bluetooth 5.4 • Hi-Res Audio',desc:'Immersive active noise cancellation with plush memory-foam earcups.'},
{id:'p3',name:'Chrono Gold Smartwatch',cat:'Electronics',price:5999,mrp:9999,rating:4.5,emoji:'⌚',c1:'#4a3414',c2:'#1c1408',stock:22,brand:'Chrono',seller:'Goldy Retail',specs:'AMOLED • SpO2 • 100+ sports • 7-day battery',desc:'Health tracking and classic style in a lightweight titanium body.'},
{id:'p4',name:'UltraBook Air 14 Laptop',cat:'Electronics',price:54999,mrp:72999,rating:4.8,emoji:'💻',c1:'#1f2937',c2:'#0b1220',stock:6,brand:'UltraBook',seller:'TechBazaar',specs:'14 2.8K • 16GB RAM • 512GB SSD • 1.2kg',desc:'Featherlight aluminum chassis built for all-day coding and creation.'},
{id:'p5',name:'Studio Mechanical Keyboard',cat:'Electronics',price:4499,mrp:6999,rating:4.6,emoji:'⌨️',c1:'#3f3f46',c2:'#18181b',stock:19,brand:'KeyLab',seller:'TechBazaar',specs:'Hot-swap • RGB • Wireless 2.4G/BT • 75% layout',desc:'Tactile pre-lubed switches with a compact aluminium frame.'},
{id:'p6',name:'Linen Relaxed Shirt',cat:'Fashion',price:1299,mrp:2499,rating:4.4,emoji:'👔',c1:'#3b2f2f',c2:'#1c1616',stock:42,brand:'Aura',seller:'Aura Apparel',specs:'100% Linen • S–XXL • Breathable fit',desc:'Airy, breathable linen tailored for warm Indian summers.'},
{id:'p7',name:'Street Runner Sneakers',cat:'Fashion',price:2499,mrp:4499,rating:4.5,emoji:'👟',c1:'#1e3a5f',c2:'#0f1d30',stock:27,brand:'Stride',seller:'Stride Store',specs:'Cushioned sole • UK 6–11 • Lightweight mesh',desc:'All-day comfort with responsive foam and a grippy outsole.'},
{id:'p8',name:'Aviator Polarized Sunglasses',cat:'Fashion',price:1499,mrp:2999,rating:4.3,emoji:'🕶️',c1:'#443018',c2:'#1d140a',stock:35,brand:'Aura',seller:'Aura Apparel',specs:'UV400 • Polarized • Metal frame',desc:'Timeless aviators with glare-cutting polarized lenses.'},
{id:'p9',name:'Canvas Everyday Backpack',cat:'Fashion',price:1899,mrp:3299,rating:4.6,emoji:'🎒',c1:'#2f3e2f',c2:'#141c14',stock:18,brand:'CarryCo',seller:'CarryCo',specs:'22L • 16" laptop sleeve • Water resistant',desc:'Durable canvas with padded straps and smart organization.'},
{id:'p10',name:'Ceramic Pour-Over Set',cat:'Home',price:1699,mrp:2799,rating:4.7,emoji:'☕',c1:'#4a2c20',c2:'#1d120d',stock:24,brand:'Hearth',seller:'HomeCraft',specs:'Dripper + carafe + 2 mugs • Hand-glazed',desc:'Brew café-quality coffee at home with a handcrafted ceramic dripper.'},
{id:'p11',name:'Aroma Diffuser + Oils',cat:'Home',price:1199,mrp:1999,rating:4.4,emoji:'🕯️',c1:'#3b2d4a',c2:'#181322',stock:40,brand:'Hearth',seller:'HomeCraft',specs:'Ultrasonic • 250ml • 3 essential oils',desc:'Ultra-quiet mist diffuser with calming lavender, citrus & sandalwood.'},
{id:'p12',name:'Smart LED Desk Lamp',cat:'Home',price:1499,mrp:2499,rating:4.5,emoji:'💡',c1:'#3d3a1e',c2:'#1a180d',stock:29,brand:'Lumo',seller:'HomeCraft',specs:'Dimmable • 3 colour modes • USB powered',desc:'Eye-friendly task lighting with adjustable warmth and brightness.'},
{id:'p13',name:'Yoga Mat + Resistance Kit',cat:'Sports',price:1399,mrp:2299,rating:4.5,emoji:'🧘',c1:'#1d4038',c2:'#0d1f1b',stock:33,brand:'FlexFit',seller:'ActiveLife',specs:'6mm TPE mat • 3 bands • Carry strap',desc:'Non-slip eco-friendly mat with a full home-workout starter kit.'},
{id:'p14',name:'Insulated Steel Bottle 1L',cat:'Sports',price:899,mrp:1499,rating:4.6,emoji:'🥤',c1:'#1f3a4d',c2:'#0e1c26',stock:60,brand:'FlexFit',seller:'ActiveLife',specs:'24h cold / 12h hot • Leakproof • BPA free',desc:'Double-wall vacuum insulated bottle for gym, office and travel.'},
{id:'p15',name:'Vitamin C Glow Serum',cat:'Beauty',price:799,mrp:1399,rating:4.4,emoji:'🧴',c1:'#4d2f3a',c2:'#201318',stock:48,brand:'Lumi',seller:'GlowStore',specs:'30ml • 15% Vit C • Hyaluronic acid',desc:'Brightening antioxidant serum for a fresh, even glow.'},
{id:'p16',name:'Botanical Body Wash',cat:'Beauty',price:549,mrp:999,rating:4.3,emoji:'🧼',c1:'#2b4231',c2:'#122018',stock:72,brand:'Lumi',seller:'GlowStore',specs:'300ml • Sulphate free • Vetiver & rose',desc:'Gentle plant-derived cleanser that leaves skin soft and refreshed.'}
];
const CATEGORIES=['All','Electronics','Fashion','Home','Sports','Beauty'];
"""

        val appJs = """let state=JSON.parse(localStorage.getItem('goldy_mart_state')||'null')||{tab:'home',cart:{},wish:[],orders:[],q:'',cat:'All',sort:'popular',minPrice:0,maxPrice:99999,addr:'Home • Sector 18, Noida',user:'$owner',theme:'dark',admin:false};
const save=()=>localStorage.setItem('goldy_mart_state',JSON.stringify(state));
const toast=m=>{const t=document.getElementById('toast');t.textContent=m;t.classList.add('show');clearTimeout(t._x);t._x=setTimeout(()=>t.classList.remove('show'),1900)};
const esc=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const cartList=()=>Object.entries(state.cart).map(([id,q])=>({...PRODUCTS.find(p=>p.id===id),q})).filter(p=>p.id);
const cartCount=()=>cartList().reduce((s,p)=>s+p.q,0);
const subtotal=()=>cartList().reduce((s,p)=>s+p.price*p.q,0);
const go=t=>{state.tab=t;save();render();window.scrollTo({top:0,behavior:'smooth'})};
const openModal=h=>{document.getElementById('modalBody').innerHTML=h;document.getElementById('modal').classList.add('open')};
const closeModal=()=>document.getElementById('modal').classList.remove('open');
function addCart(id){const p=PRODUCTS.find(x=>x.id===id);if(!p)return;if(state.cart[id]>=(p.stock||99)){toast('Only '+p.stock+' in stock');return}state.cart[id]=(state.cart[id]||0)+1;save();render();toast('Added to cart')}
function setQty(id,d){const n=(state.cart[id]||0)+d;if(n<=0)delete state.cart[id];else state.cart[id]=Math.min(n,PRODUCTS.find(p=>p.id===id).stock||99);save();render()}
function toggleWish(id){const i=state.wish.indexOf(id);if(i<0){state.wish.push(id);toast('Saved to wishlist')}else{state.wish.splice(i,1);toast('Removed')}save();render()}
function openProduct(id){const p=PRODUCTS.find(x=>x.id===id);if(!p)return;const off=Math.round((1-p.price/p.mrp)*100);
openModal('<div class="modal-head"><span>'+esc(p.name)+'</span><button onclick="closeModal()">✕</button></div>'+
'<div class="thumb" style="height:170px;border-radius:16px;background:linear-gradient(135deg,'+p.c1+','+p.c2+')"><span class="discount">'+off+'% OFF</span>'+p.emoji+'</div>'+
'<div style="margin-top:12px" class="price">₹'+p.price.toLocaleString('en-IN')+' <s>₹'+p.mrp.toLocaleString('en-IN')+'</s></div>'+
'<div class="muted" style="margin-top:4px">★ '+p.rating+' • '+esc(p.brand)+' • Sold by '+esc(p.seller)+' • '+p.stock+' in stock</div>'+
'<div class="banner" style="margin:10px 0">'+esc(p.specs)+'</div><p class="muted" style="line-height:1.5">'+esc(p.desc)+'</p>'+
'<div style="display:flex;gap:8px;margin-top:16px"><button class="btn" style="flex:1" onclick="addCart(\''+p.id+'\');closeModal()">Add to Cart</button>'+
'<button class="btn secondary" onclick="toggleWish(\''+p.id+'\')">'+(state.wish.includes(p.id)?'♥ Saved':'♡ Wishlist')+'</button></div>')}
function checkout(){if(!cartList().length){toast('Cart is empty');return}
openModal('<div class="modal-head"><span>Secure Checkout</span><button onclick="closeModal()">✕</button></div>'+
'<div class="field"><label>Delivery address</label><input id="addr" value="'+esc(state.addr)+'"></div>'+
'<div class="field"><label>Payment method</label><select id="pay"><option>UPI (GPay / PhonePe / Paytm)</option><option>Credit / Debit Card</option><option>Net Banking</option><option>Cash on Delivery</option></select></div>'+
'<div class="field"><label>Promo code (try GOLDY200 or FIRST100)</label><input id="promo" placeholder="Enter code"></div>'+
'<div class="banner">'+cartCount()+' items • Subtotal ₹'+subtotal().toLocaleString('en-IN')+' • Free delivery</div>'+
'<button class="btn full" onclick="placeOrder()">Place Order • ₹'+subtotal().toLocaleString('en-IN')+'</button>')}
function placeOrder(){const code=(document.getElementById('promo')?.value||'').trim().toUpperCase();let disc=0;
if(code==='GOLDY200'&&subtotal()>=1999)disc=200;else if(code==='FIRST100')disc=100;
const total=Math.max(0,subtotal()-disc);
const o={id:'AMZ'+Math.floor(100000+Math.random()*900000),items:cartList().map(p=>({name:p.name,q:p.q,price:p.price})),total,disc,addr:document.getElementById('addr').value||state.addr,pay:document.getElementById('pay').value,date:new Date().toLocaleString(),status:0};
state.orders.unshift(o);state.cart={};save();closeModal();go('orders');toast('Order confirmed!')}
function adminAdd(){const n=prompt('New product name:');if(!n)return;const pr=parseInt(prompt('Price (₹):')||'999',10)||999;
PRODUCTS.unshift({id:'p'+Date.now(),name:n,cat:state.cat==='All'?'Home':state.cat,price:pr,mrp:Math.round(pr*1.4),rating:4.5,emoji:'📦',c1:'#2c2c3a',c2:'#14141d',stock:25,brand:'Goldy',seller:state.user,specs:'New arrival',desc:'Added via Goldy Seller Console.'});save();render();toast('Product published to storefront')}
function productCard(p){const off=Math.round((1-p.price/p.mrp)*100);return '<div class="card"><div class="thumb" style="--c1:'+p.c1+';--c2:'+p.c2+'"><span class="discount">'+off+'% OFF</span>'+p.emoji+
'<button class="fav" onclick="event.stopPropagation();toggleWish(\''+p.id+'\')">'+(state.wish.includes(p.id)?'♥':'♡')+'</button></div>'+
'<div class="card-body" onclick="openProduct(\''+p.id+'\')"><div class="card-title">'+esc(p.name)+'</div>'+
'<div class="stars">★ '+p.rating+' <span class="muted">('+(120+p.price%900)+')</span></div>'+
'<div class="price">₹'+p.price.toLocaleString('en-IN')+' <s>₹'+p.mrp.toLocaleString('en-IN')+'</s></div>'+
'<button class="btn full" style="margin-top:auto" onclick="event.stopPropagation();addCart(\''+p.id+'\')">Add to Cart</button></div></div>'}
function filtered(){let list=PRODUCTS.filter(p=>(state.cat==='All'||p.cat===state.cat)&&(!state.q||(p.name+p.specs+p.brand+p.cat).toLowerCase().includes(state.q.toLowerCase()))&&p.price>=state.minPrice&&p.price<=state.maxPrice);
if(state.sort==='low')list.sort((a,b)=>a.price-b.price);else if(state.sort==='high')list.sort((a,b)=>b.price-a.price);else if(state.sort==='rating')list.sort((a,b)=>b.rating-a.rating);
return list}
function render(){document.body.className=state.theme==='light'?'light':'';
const app=document.getElementById('app');
const header='<div class="topbar"><div class="topbar-in"><div class="brand">📦 <b>$safeTitle</b></div>'+
'<div class="search"><span>🔍</span><input id="q" placeholder="Search products, brands..." value="'+esc(state.q)+'"></div>'+
'<button class="icon-btn" onclick="state.theme=state.theme===\'dark\'?\'light\':\'dark\';save();render()">'+(state.theme==='dark'?'☀️':'🌙')+'</button>'+
'<button class="icon-btn" onclick="go(\'cart\')">🛒<span class="badge-count">'+cartCount()+'</span></button></div></div>';
let body='';
if(state.tab==='home'){
const list=filtered();
body='<div class="app-shell"><div class="hero"><div class="muted" style="color:var(--gold);font-weight:800">DELIVERING TO '+esc(state.addr.split('•')[0].trim().toUpperCase())+'</div>'+
'<h1>Everything you want. Delivered fast.</h1><p>Millions of products, verified sellers, easy returns & secure checkout — built as a real full-stack storefront.</p>'+
'<div class="cta"><button class="pill" onclick="go(\'catalog\')">Shop Now</button><button class="pill ghost" onclick="toggleAdmin()">'+(state.admin?'👤 Exit Seller Mode':'🏪 Seller Console')+'</button></div></div>'+
'<div class="section-title">Shop by category</div><div class="chips">'+CATEGORIES.map(c=>'<button class="chip '+(state.cat===c?'active':'')+'" onclick="state.cat=\''+c+'\';state.tab=\'catalog\';save();render()">'+c+'</button>').join('')+'</div>'+
'<div class="section-title">Deals of the day <small>Up to 45% off</small></div><div class="grid">'+PRODUCTS.filter(p=>p.mrp-p.price>1500).slice(0,6).map(productCard).join('')+'</div>'+
'<div class="section-title">Trending picks</div><div class="grid">'+list.slice(0,8).map(productCard).join('')+'</div>'+
'<div class="credit">Created by Faiz • Goldy Full-Stack Studio</div></div>';
}else if(state.tab==='catalog'){
const list=filtered();
body='<div class="app-shell"><div class="section-title">'+esc(state.cat)+' <small>'+list.length+' products</small></div>'+
'<div class="chips">'+CATEGORIES.map(c=>'<button class="chip '+(state.cat===c?'active':'')+'" onclick="state.cat=\''+c+'\';save();render()">'+c+'</button>').join('')+'</div>'+
'<div class="row-between" style="margin:12px 0"><span class="muted">Sort by</span><select style="background:var(--surface);border:1px solid var(--line);border-radius:8px;padding:6px" onchange="state.sort=this.value;save();render()">'+
[['popular','Popularity'],['low','Price: Low to High'],['high','Price: High to Low'],['rating','Top Rated']].map(([v,l])=>'<option value="'+v+'" '+(state.sort===v?'selected':'')+'>'+l+'</option>').join('')+'</select></div>'+
(state.admin?'<div class="banner">🏪 Seller Console active — <button class="btn" onclick="adminAdd()">+ Publish Product</button></div>':'')+
'<div class="grid">'+list.map(productCard).join('')+'</div><div class="credit">Created by Faiz • Goldy Full-Stack Studio</div></div>';
}else if(state.tab==='cart'){
const items=cartList();
body='<div class="app-shell"><div class="section-title">Shopping Cart <small>'+cartCount()+' items</small></div>'+
(items.length?items.map(p=>'<div class="card" style="padding:12px;margin-bottom:10px;flex-direction:row;align-items:center"><div style="font-size:30px">'+p.emoji+'</div><div style="flex:1;margin-left:10px"><div class="card-title">'+esc(p.name)+'</div><div class="muted">₹'+p.price.toLocaleString('en-IN')+' each</div></div><div class="qty"><button onclick="setQty(\''+p.id+'\',-1)">−</button><b>'+p.q+'</b><button onclick="setQty(\''+p.id+'\',1)">+</button></div></div>').join('')+
'<div class="card" style="padding:14px"><div class="row-between"><span>Subtotal</span><b>₹'+subtotal().toLocaleString('en-IN')+'</b></div><div class="row-between" style="margin-top:6px"><span>Delivery</span><b style="color:var(--green)">FREE</b></div>'+
'<button class="btn full" style="margin-top:14px" onclick="checkout()">Buy Now</button></div>'
:'<div class="empty"><span class="em">🛒</span>Your cart is empty.<br><button class="pill" style="margin-top:14px" onclick="go(\'catalog\')">Start Shopping</button></div>')+
'<div class="credit">Created by Faiz • Goldy Full-Stack Studio</div></div>';
}else if(state.tab==='orders'){
body='<div class="app-shell"><div class="section-title">Your Orders <small>'+state.orders.length+'</small></div>'+
(state.orders.length?state.orders.map(o=>'<div class="card" style="padding:14px;margin-bottom:12px"><div class="row-between"><b>#'+o.id+'</b><span class="muted">'+o.date+'</span></div>'+
'<div class="muted" style="margin:6px 0">'+o.items.map(x=>x.q+' × '+esc(x.name)).join(', ')+'</div>'+
'<div class="banner">'+['Order Placed','Packed','Shipped','Delivered'][o.status]+' • '+esc(o.addr)+'</div>'+
'<div class="row-between"><div class="price">₹'+o.total.toLocaleString('en-IN')+'</div>'+(o.disc?'<span class="muted">Saved ₹'+o.disc+'</span>':'')+'</div></div>').join('')
:'<div class="empty"><span class="em">📦</span>No orders yet.</div>')+
'<div class="credit">Created by Faiz • Goldy Full-Stack Studio</div></div>';
}else{
body='<div class="app-shell"><div class="profile-head"><div class="avatar">'+esc(state.user[0].toUpperCase())+'</div><div><b>'+esc(state.user)+'</b><div class="muted">Prime Member • '+state.orders.length+' orders</div></div></div>'+
'<div class="card" style="padding:14px;margin-bottom:10px"><div class="card-title">♥ Wishlist <span class="muted">('+state.wish.length+')</span></div>'+
(state.wish.length?'<div class="grid" style="margin-top:10px">'+state.wish.map(id=>PRODUCTS.find(p=>p.id===id)).filter(Boolean).map(productCard).join('')+'</div>':'<div class="muted" style="margin-top:6px">Tap ♡ on any product to save it.</div>')+'</div>'+
'<div class="card" style="padding:14px"><div class="card-title">📍 Delivery Address</div><div class="muted" style="margin:6px 0">'+esc(state.addr)+'</div>'+
'<button class="btn secondary" onclick="const a=prompt(\'New address:\',state.addr);if(a){state.addr=a;save();render()}">Edit Address</button></div>'+
'<div class="credit">Created by Faiz • Goldy Full-Stack Studio</div></div>';
}
function toggleAdmin(){state.admin=!state.admin;save();go(state.admin?'catalog':'home');toast(state.admin?'Seller Console ON':'Seller Console OFF')}
app.innerHTML=header+body+'<div class="bottomnav">'+
[['home','🏠','Home'],['catalog','🛍️','Shop'],['cart','🛒','Cart'],['orders','📦','Orders'],['profile','👤','Profile']]
.map(([id,ic,lb])=>'<button class="'+(state.tab===id?'active':'')+'" onclick="go(\''+id+'\')"><span>'+ic+'</span>'+lb+'</button>').join('')+'</div>';
}
document.getElementById('q').addEventListener('input',e=>{state.q=e.target.value;save();render();const el=document.getElementById('q');el.focus();el.setSelectionRange(el.value.length,el.value.length)});
render();
"""

        return GeneratedProject(
            name = safeTitle,
            summary = "Full e-commerce marketplace: 16 products across 5 categories, search/filter/sort, product detail, wishlist, cart, coupons, checkout, order history, seller console & persisted state.",
            domain = "E-Commerce Marketplace",
            files = listOf(
                ProjectFile("index.html", htmlShell(safeTitle, "", "")),
                ProjectFile("styles.css", sharedBaseCss),
                ProjectFile("data.js", dataJs),
                ProjectFile("app.js", appJs),
                ProjectFile("README.md", "# $safeTitle\n\nGenerated by Goldy Full-Stack Studio for $owner.\n\n## Features\n- 16-product catalogue across Electronics, Fashion, Home, Sports, Beauty\n- Live search, category chips, price & rating sorting\n- Product detail modal with specs, offers, stock & seller\n- Wishlist, cart quantity controls, secure checkout\n- Promo codes: `GOLDY200` (₹200 off over ₹1999), `FIRST100` (₹100 off)\n- Order history, seller console to publish products, dark/light theme\n- All state persisted in localStorage; zero external dependencies\n")
            )
        )
    }

    private fun genericProject(idea: String, owner: String): GeneratedProject {
        val safeIdea = idea.replace("\"", "\\\"").take(60)
        val dataJs = """const ITEMS = [
{id:'i1',name:'Aurora Starter Kit',cat:'Featured',price:1499,tag:'Bestseller',emoji:'✨',c1:'#2a2440',c2:'#14111f',desc:'Curated essentials designed to get you started quickly.'},
{id:'i2',name:'Quantum Pro Bundle',cat:'Premium',price:3499,tag:'New',emoji:'🚀',c1:'#3d2a16',c2:'#191108',desc:'Advanced toolkit with everything you need to level up.'},
{id:'i3',name:'Nova Everyday Pack',cat:'Essentials',price:899,tag:'20% OFF',emoji:'🎒',c1:'#1d3a36',c2:'#0d1c1a',desc:'Lightweight, practical and built for daily use.'},
{id:'i4',name:'Lumen Studio Set',cat:'Creative',price:2199,tag:'Top Rated',emoji:'🎨',c1:'#3b2130',c2:'#1a0e16',desc:'Everything for a polished creative workflow.'},
{id:'i5',name:'Vertex Mini Edition',cat:'Featured',price:1199,tag:'Limited',emoji:'💎',c1:'#1c2d44',c2:'#0c1522',desc:'Compact, refined and ready to go anywhere.'},
{id:'i6',name:'Horizon Complete Suite',cat:'Premium',price:4999,tag:'Best Value',emoji:'🌟',c1:'#383018',c2:'#17130a',desc:'The full experience with priority support and extras.'}
];
const CATEGORIES=['All','Featured','Premium','Essentials','Creative'];
"""

        val appJs = """let state=JSON.parse(localStorage.getItem('goldy_app_state')||'null')||{tab:'home',items:ITEMS.slice(),cart:{},q:'',cat:'All',theme:'dark',user:'$owner'};
const save=()=>localStorage.setItem('goldy_app_state',JSON.stringify(state));
const toast=m=>{const t=document.getElementById('toast');t.textContent=m;t.classList.add('show');clearTimeout(t._x);t._x=setTimeout(()=>t.classList.remove('show'),1800)};
const esc=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const go=t=>{state.tab=t;save();render()};
const openModal=h=>{document.getElementById('modalBody').innerHTML=h;document.getElementById('modal').classList.add('open')};
const closeModal=()=>document.getElementById('modal').classList.remove('open');
function addItem(){openModal('<div class="modal-head"><span>Add New Entry</span><button onclick="closeModal()">✕</button></div>'+
'<div class="field"><label>Name</label><input id="nName"></div><div class="field"><label>Category</label><select id="nCat">'+CATEGORIES.slice(1).map(c=>'<option>'+c+'</option>').join('')+'</select></div>'+
'<div class="field"><label>Price (₹)</label><input id="nPrice" type="number" value="999"></div>'+
'<button class="btn full" onclick="const n=document.getElementById(\'nName\').value.trim();if(!n){toast(\'Enter a name\');return}state.items.unshift({id:\'i\'+Date.now(),name:n,cat:document.getElementById(\'nCat\').value,price:parseInt(document.getElementById(\'nPrice\').value)||999,tag:\'Custom\',emoji:\'✦\',c1:\'#2b2b3d\',c2:\'#141420\',desc:\'Created by \'+state.user});save();closeModal();render();toast(\'Added\')">Save Entry</button>')}
function addCart(id){state.cart[id]=(state.cart[id]||0)+1;save();render();toast('Added to cart')}
function render(){document.body.className=state.theme==='light'?'light':'';
const q=state.q.toLowerCase();const list=state.items.filter(i=>(state.cat==='All'||i.cat===state.cat)&&(!q||(i.name+i.desc+i.cat).toLowerCase().includes(q)));
const total=Object.entries(state.cart).reduce((s,[id,q])=>s+(state.items.find(i=>i.id===id)?.price||0)*q,0);
const count=Object.values(state.cart).reduce((a,b)=>a+b,0);
document.getElementById('app').innerHTML='<div class="topbar"><div class="topbar-in"><div class="brand">✨ <b>'+esc('$safeIdea')+'</b></div>'+
'<div class="search"><span>🔍</span><input id="q" placeholder="Search..." value="'+esc(state.q)+'"></div>'+
'<button class="icon-btn" onclick="state.theme=state.theme===\'dark\'?\'light\':\'dark\';save();render()">'+(state.theme==='dark'?'☀️':'🌙')+'</button>'+
'<button class="icon-btn" onclick="go(\'cart\')">🛒<span class="badge-count">'+count+'</span></button></div></div>'+
'<div class="app-shell">'+(state.tab==='home'?'<div class="hero"><div class="muted" style="color:var(--gold);font-weight:800">BUILT FOR '+esc(state.user.toUpperCase())+'</div><h1>'+esc('$safeIdea')+'</h1><p>A complete offline-ready app with real state, search, CRUD and checkout — generated by Goldy Full-Stack Studio.</p><div class="cta"><button class="pill" onclick="go(\'catalog\')">Explore</button><button class="pill ghost" onclick="addItem()">+ Add Entry</button></div></div>':'')+
'<div class="section-title">'+(state.tab==='cart'?'Your Cart':state.tab==='home'?'Featured':esc(state.cat))+' <small>'+list.length+' items</small></div>'+
(state.tab==='home'?'<div class="chips">'+CATEGORIES.map(c=>'<button class="chip '+(state.cat===c?'active':'')+'" onclick="state.cat=\''+c+'\';save();render()">'+c+'</button>').join('')+'</div>':'')+
(state.tab==='cart'?(count?'<div class="card" style="padding:14px">'+Object.entries(state.cart).map(([id,q])=>{const i=state.items.find(x=>x.id===id);return i?'<div class="list-row"><span style="font-size:24px">'+i.emoji+'</span><div style="flex:1"><b>'+esc(i.name)+'</b><div class="muted">₹'+i.price+' × '+q+'</div></div><div class="qty"><button onclick="if((state.cart[\''+id+'\']||0)>1)state.cart[\''+id+'\']--;else delete state.cart[\''+id+'\'];save();render()">−</button><b>'+q+'</b><button onclick="state.cart[\''+id+'\']++;save();render()">+</button></div></div>':''}).join('')+'<div class="row-between" style="margin-top:12px"><b>Total</b><div class="price">₹'+total+'</div></div><button class="btn full" style="margin-top:12px" onclick="state.cart={};save();render();toast(\'Order placed!\')">Checkout</button></div>':'<div class="empty"><span class="em">🛒</span>Cart is empty.</div>')
:'<div class="grid">'+list.map(i=>'<div class="card"><div class="thumb" style="--c1:'+i.c1+';--c2:'+i.c2+'"><span class="discount">'+esc(i.tag)+'</span>'+i.emoji+'</div><div class="card-body"><div class="card-title">'+esc(i.name)+'</div><div class="muted">'+esc(i.desc)+'</div><div class="row-between"><div class="price">₹'+i.price+'</div><button class="btn" onclick="addCart(\''+i.id+'\')">ADD +</button></div></div></div>').join('')+'</div>')+
'<div class="credit">Created by Faiz • Goldy Full-Stack Studio</div></div>'+
'<div class="bottomnav">'+[['home','🏠','Home'],['catalog','📋','Browse'],['cart','🛒','Cart']].map(([id,ic,lb])=>'<button class="'+(state.tab===id?'active':'')+'" onclick="go(\''+id+'\')"><span>'+ic+'</span>'+lb+'</button>').join('')+'</div>';
}
document.getElementById('q').addEventListener('input',e=>{state.q=e.target.value;save();render();const el=document.getElementById('q');el.focus();el.setSelectionRange(el.value.length,el.value.length)});
render();
"""

        return GeneratedProject(
            name = safeIdea,
            summary = "Multi-file starter app with 6 domain entries, CRUD add flow, live search, category filters, cart/checkout, dark-light theme & localStorage persistence.",
            domain = "General App",
            files = listOf(
                ProjectFile("index.html", htmlShell(safeIdea, "", "")),
                ProjectFile("styles.css", sharedBaseCss),
                ProjectFile("data.js", dataJs),
                ProjectFile("app.js", appJs),
                ProjectFile("README.md", "# $safeIdea\n\nGenerated by Goldy Full-Stack Studio for $owner.\n\nOpen `index.html` or convert to APK inside Goldy. Zero external dependencies.\n")
            )
        )
    }

    /**
     * Asks Gemini to generate a real multi-file project for ANY idea using
     * robust file markers (avoids fragile JSON escaping of HTML/JS).
     */
    suspend fun generateWithGemini(
        prompt: String,
        userName: String,
        rest: GeminiApiKeyService,
        onProgress: ((String) -> Unit)? = null
    ): GeneratedProject? {
        val system = """
            You are Goldy Full-Stack Studio, a senior product engineer + UI designer.
            Build a COMPLETE, PRODUCTION-QUALITY, multi-file web application that runs offline in an Android WebView.
            Output ONLY file blocks in this exact format (no markdown fences, no commentary):

            <<<FILE: index.html>>>
            ...complete HTML with <!--GOLDY_CSS--> and <!--GOLDY_JS--> placeholders where styles.css and app.js get bundled...
            <<<END_FILE>>>
            <<<FILE: styles.css>>>
            ...complete polished CSS using CSS variables, dark theme with gold #f5c542 accent, responsive mobile-first layout...
            <<<END_FILE>>>
            <<<FILE: data.js>>>
            ...realistic domain dataset: 8-20 concrete records with names, prices, ratings, categories, descriptions, emoji/icon, colors...
            <<<END_FILE>>>
            <<<FILE: app.js>>>
            ...complete vanilla JS app: real navigation, search, filters, CRUD, cart/orders or domain workflow, toast feedback, localStorage persistence, document.getElementById('q') live search listener, render() at end...
            <<<END_FILE>>>
            <<<FILE: README.md>>>
            ...features list and usage...
            <<<END_FILE>>>

            HARD RULES:
            - NEVER use external URLs, CDNs, fonts, images or libraries. Everything offline & self-contained.
            - NEVER use alert(), prompt() or TODO placeholders. Use custom in-app modals/forms.
            - NEVER use JS template literals with ${'$'}{...}; use string concatenation instead.
            - Make EVERY button work. Persist state in localStorage.
            - 5 files minimum: index.html, styles.css, data.js, app.js, README.md.
            - Tailor all copy, data and UI specifically to the user's idea.
            - Include a subtle "Created by Faiz • Goldy" footer credit.
        """.trimIndent()

        onProgress?.invoke("Architecting full-stack project with Gemini...")
        val result = rest.generateText(
            systemInstruction = system,
            prompt = "Build a complete, high-quality app for ${userName}: $prompt",
            primaryModel = "gemini-4-hydrogen",
            fallbackModel = "gemini-3.5-flash-lite",
            primaryLevel = "LOW",
            fallbackLevel = "MINIMAL",
            maxOutputTokens = 16384,
            timeoutMs = 95_000L,
            onPartial = { partial ->
                val count = Regex("<<<FILE:").findAll(partial).count()
                onProgress?.invoke("Writing files ($count/5)...")
            }
        )
        if (result.isFailure) {
            Log.w(TAG, "Gemini project generation failed", result.exceptionOrNull())
            return null
        }
        val regex = Regex("<<<FILE:\\s*([^>]+)>>>\\s*([\\s\\S]*?)\\s*<<<END_FILE>>>")
        val files = regex.findAll(result.getOrThrow()).map { m ->
            val rawPath = m.groupValues[1].trim().trim('/')
            val path = if (rawPath.contains('/')) rawPath.substringAfterLast('/') else rawPath
            val body = m.groupValues[2]
                .removePrefix("```html").removePrefix("```css").removePrefix("```javascript")
                .removePrefix("```js").removePrefix("```").removeSuffix("```").trim()
            ProjectFile(path, body)
        }.toList()
        if (files.size < 3 || files.none { it.path == "index.html" }) return null
        val complete = files.toMutableList()
        listOf("index.html", "styles.css", "data.js", "app.js").forEach { required ->
            if (complete.none { it.path == required }) {
                val fallback = generate(prompt, userName).files.firstOrNull { it.path == required }
                if (fallback != null) complete.add(fallback)
            }
        }
        return GeneratedProject(
            name = prompt.trim().take(48),
            summary = "AI-architected multi-file project (${complete.size} files) generated by Gemini for: $prompt",
            files = complete,
            domain = "Gemini Full-Stack",
            source = "GEMINI"
        )
    }

    fun writeProjectZip(context: Context, project: GeneratedProject): File {
        val safe = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "goldy_project" }
        // cacheDir/exports is exposed via FileProvider (file_paths.xml) for sharing.
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val out = File(dir, "Goldy_${safe}_${System.currentTimeMillis()}.zip")
        ZipOutputStream(FileOutputStream(out)).use { zip ->
            project.files.forEach { f ->
                zip.putNextEntry(ZipEntry("${safe}/${f.path}"))
                zip.write(f.content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            zip.putNextEntry(ZipEntry("${safe}/README.md"))
            zip.write((project.summary + "\n\nBuilt by Goldy · Created by Faiz\n").toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return out
    }
}
