package com.example.engine

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Multi-file Full-Stack Project Generator (inspired by OpenAI Skydive & Antigravity IDE).
 * Generates modular web applications (index.html, styles.css, data.js, app.js, README.md),
 * bundled standalone single-file HTML for WebView execution, and .zip exports.
 */
object FullStackProjectGenerator {

    data class ProjectFile(
        val path: String,
        val content: String,
        val language: String = "plaintext"
    )

    data class GeneratedProject(
        val title: String,
        val description: String,
        val files: List<ProjectFile>,
        val standaloneHtml: String
    )

    fun generate(prompt: String, stylePreset: String = "Obsidian Gold"): GeneratedProject {
        val p = prompt.lowercase()
        return when {
            p.contains("zomato") || p.contains("swiggy") || p.contains("food") || p.contains("restaurant") || p.contains("cafe") || p.contains("café") -> {
                generateFoodDeliveryProject(prompt, stylePreset)
            }
            p.contains("amazon") || p.contains("flipkart") || p.contains("ecommerce") || p.contains("shop") || p.contains("store") -> {
                generateEcommerceProject(prompt, stylePreset)
            }
            p.contains("gym") || p.contains("fitness") || p.contains("workout") -> {
                generateFitnessProject(prompt, stylePreset)
            }
            else -> {
                generateDynamicPortfolioProject(prompt, stylePreset)
            }
        }
    }

    private fun generateFoodDeliveryProject(prompt: String, stylePreset: String): GeneratedProject {
        val title = if (prompt.contains("café", ignoreCase = true) || prompt.contains("cafe", ignoreCase = true)) {
            "Raman's Artisan Café"
        } else {
            "Zomato-Express Food Delivery"
        }

        val html = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>$title</title>
  <link rel="stylesheet" href="styles.css">
</head>
<body>
  <header class="app-header">
    <div class="header-content">
      <div class="brand">
        <span class="logo-icon">🍔</span>
        <h1>$title</h1>
      </div>
      <div class="search-bar">
        <input type="text" id="searchInput" placeholder="Search delicious dishes or cafes...">
      </div>
      <button class="cart-btn" id="openCartBtn">
        🛒 Cart (<span id="cartCount">0</span>)
      </button>
    </div>
  </header>

  <main class="container">
    <section class="banner">
      <h2>Flat 50% OFF on First 3 Orders!</h2>
      <p>Use coupon code <strong>GOLDY50</strong> at checkout.</p>
    </section>

    <div class="category-tabs" id="categoryTabs"></div>

    <section class="dishes-grid" id="dishesGrid"></section>
  </main>

  <!-- Cart Modal -->
  <div class="modal-backdrop" id="cartModal">
    <div class="modal">
      <div class="modal-header">
        <h3>Your Order</h3>
        <button class="close-btn" id="closeCartBtn">&times;</button>
      </div>
      <div class="cart-items" id="cartItemsList"></div>
      <div class="cart-summary">
        <div class="coupon-section">
          <input type="text" id="couponInput" placeholder="Enter coupon (GOLDY50)">
          <button id="applyCouponBtn">Apply</button>
        </div>
        <div class="total-row">
          <span>Subtotal:</span> <span id="subtotalText">₹0</span>
        </div>
        <div class="total-row discount-row" id="discountRow" style="display:none;">
          <span>Discount:</span> <span id="discountText">-₹0</span>
        </div>
        <div class="total-row final-total">
          <span>Total:</span> <span id="totalText">₹0</span>
        </div>
        <button class="checkout-btn" id="checkoutBtn">Proceed to Payment (Cash/UPI)</button>
      </div>
    </div>
  </div>

  <script src="data.js"></script>
  <script src="app.js"></script>
</body>
</html>
""".trimIndent()

        val css = """
:root {
  --primary: #D4AF37;
  --bg-dark: #0A0B0F;
  --card-bg: #141721;
  --card-border: #242938;
  --text-main: #FFFFFF;
  --text-muted: #9CA3AF;
  --accent-green: #10B981;
}

* { box-sizing: border-box; margin: 0; padding: 0; font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; }
body { background: var(--bg-dark); color: var(--text-main); min-height: 100vh; }

.app-header { background: #11141E; border-bottom: 1px solid var(--card-border); padding: 14px 20px; position: sticky; top: 0; z-index: 10; }
.header-content { max-width: 1100px; margin: 0 auto; display: flex; align-items: center; justify-content: space-between; gap: 16px; flex-wrap: wrap; }
.brand { display: flex; align-items: center; gap: 10px; }
.logo-icon { font-size: 26px; }
.brand h1 { font-size: 20px; font-weight: 700; color: var(--primary); }

.search-bar { flex: 1; min-width: 200px; }
.search-bar input { width: 100%; padding: 10px 16px; border-radius: 20px; background: #1C2030; border: 1px solid var(--card-border); color: #FFF; outline: none; }

.cart-btn { background: var(--primary); color: #000; border: none; padding: 10px 18px; border-radius: 20px; font-weight: 700; cursor: pointer; transition: 0.2s; }
.cart-btn:hover { transform: scale(1.04); }

.container { max-width: 1100px; margin: 24px auto; padding: 0 16px; }
.banner { background: linear-gradient(135deg, #2D2305, #141721); border: 1px solid var(--primary); padding: 20px; border-radius: 16px; margin-bottom: 24px; text-align: center; }
.banner h2 { color: var(--primary); margin-bottom: 6px; }

.category-tabs { display: flex; gap: 10px; overflow-x: auto; padding-bottom: 12px; margin-bottom: 20px; }
.tab-btn { background: #1C2030; color: var(--text-muted); border: 1px solid var(--card-border); padding: 8px 18px; border-radius: 20px; cursor: pointer; white-space: nowrap; }
.tab-btn.active { background: var(--primary); color: #000; font-weight: 700; }

.dishes-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 20px; }
.dish-card { background: var(--card-bg); border: 1px solid var(--card-border); border-radius: 16px; overflow: hidden; display: flex; flex-direction: column; transition: 0.2s; }
.dish-card:hover { transform: translateY(-4px); border-color: var(--primary); }
.dish-img { height: 140px; background: #202435; display: flex; align-items: center; justify-content: center; font-size: 54px; }
.dish-info { padding: 16px; flex: 1; display: flex; flex-direction: column; }
.dish-name { font-size: 16px; font-weight: 600; margin-bottom: 6px; }
.dish-desc { font-size: 12px; color: var(--text-muted); flex: 1; margin-bottom: 12px; }
.dish-bottom { display: flex; align-items: center; justify-content: space-between; }
.dish-price { font-size: 17px; font-weight: 700; color: var(--primary); }
.add-btn { background: #2A3045; color: #FFF; border: none; padding: 6px 14px; border-radius: 12px; cursor: pointer; font-weight: 600; }
.add-btn:hover { background: var(--primary); color: #000; }

/* Modal */
.modal-backdrop { display: none; position: fixed; inset: 0; background: rgba(0,0,0,0.7); backdrop-filter: blur(4px); z-index: 100; align-items: center; justify-content: center; }
.modal-backdrop.open { display: flex; }
.modal { background: #141721; border: 1px solid var(--card-border); border-radius: 20px; width: 92%; max-width: 480px; max-height: 85vh; display: flex; flex-direction: column; overflow: hidden; }
.modal-header { padding: 16px 20px; border-bottom: 1px solid var(--card-border); display: flex; justify-content: space-between; align-items: center; }
.close-btn { background: none; border: none; font-size: 24px; color: var(--text-muted); cursor: pointer; }
.cart-items { padding: 16px; overflow-y: auto; flex: 1; display: flex; flex-direction: column; gap: 12px; }
.cart-item { display: flex; justify-content: space-between; align-items: center; background: #1A1E2C; padding: 10px 14px; border-radius: 12px; }
.coupon-section { display: flex; gap: 8px; margin-bottom: 14px; }
.coupon-section input { flex: 1; padding: 8px 12px; border-radius: 10px; background: #1A1E2C; border: 1px solid var(--card-border); color: #FFF; }
.coupon-section button { padding: 8px 14px; background: #2A3045; color: #FFF; border: none; border-radius: 10px; cursor: pointer; }
.cart-summary { padding: 16px 20px; border-top: 1px solid var(--card-border); background: #11141E; }
.total-row { display: flex; justify-content: space-between; margin-bottom: 6px; font-size: 14px; color: var(--text-muted); }
.discount-row { color: var(--accent-green); }
.final-total { font-size: 18px; font-weight: 700; color: #FFF; margin-top: 8px; }
.checkout-btn { width: 100%; background: var(--primary); color: #000; border: none; padding: 14px; border-radius: 14px; font-size: 16px; font-weight: 700; cursor: pointer; margin-top: 14px; }
""".trimIndent()

        val dataJs = """
const MENU_DATA = [
  { id: 1, name: "Signature Truffle Burger", category: "Burgers", price: 299, desc: "Smoked artisan patty with black truffle aioli & aged cheddar", icon: "🍔" },
  { id: 2, name: "Crunchy Double Patty", category: "Burgers", price: 249, desc: "Golden spiced crunch patty with jalapeno relish", icon: "🍔" },
  { id: 3, name: "Artisan Woodfired Margherita", category: "Pizza", price: 349, desc: "San Marzano tomatoes, buffalo mozzarella, fresh basil", icon: "🍕" },
  { id: 4, name: "Fiery Paneer & Capsicum", category: "Pizza", price: 399, desc: "Tandoori smoked paneer, crisp bell peppers & peri peri drizzle", icon: "🍕" },
  { id: 5, name: "Vietnamese Cold Brew", category: "Beverages", price: 180, desc: "18-hr slow extracted robusta with condensed milk", icon: "☕" },
  { id: 6, name: "Hazelnut Mocha Frappe", category: "Beverages", price: 220, desc: "Dark espresso blended with Belgian chocolate & roasted hazelnuts", icon: "🥤" },
  { id: 7, name: "Golden Crisp Belgian Waffles", category: "Desserts", price: 210, desc: "Served with maple syrup, whipped cream & Belgian chocolate", icon: "🧇" },
  { id: 8, name: "Molten Dark Lava Cake", category: "Desserts", price: 170, desc: "Rich 70% dark cocoa lava with vanilla ice cream", icon: "🍰" }
];
""".trimIndent()

        val appJs = """
let cart = [];
let activeCategory = "All";
let appliedCoupon = null;

document.addEventListener("DOMContentLoaded", () => {
  renderCategories();
  renderDishes();
  setupEventListeners();
});

function renderCategories() {
  const categories = ["All", ...new Set(MENU_DATA.map(d => d.category))];
  const container = document.getElementById("categoryTabs");
  container.innerHTML = categories.map(cat => `
    <button class="tab-btn ${"$"}{cat === activeCategory ? 'active' : ''}" onclick="selectCategory('${"$"}{cat}')">
      ${"$"}{cat}
    </button>
  `).join("");
}

function selectCategory(cat) {
  activeCategory = cat;
  renderCategories();
  renderDishes();
}

function renderDishes() {
  const query = document.getElementById("searchInput").value.toLowerCase();
  const grid = document.getElementById("dishesGrid");
  const filtered = MENU_DATA.filter(dish => {
    const matchesCat = activeCategory === "All" || dish.category === activeCategory;
    const matchesSearch = dish.name.toLowerCase().includes(query) || dish.desc.toLowerCase().includes(query);
    return matchesCat && matchesSearch;
  });

  if (filtered.length === 0) {
    grid.innerHTML = "<p style='color:#888; grid-column:1/-1; text-align:center;'>No dishes found.</p>";
    return;
  }

  grid.innerHTML = filtered.map(dish => `
    <div class="dish-card">
      <div class="dish-img">${"$"}{dish.icon}</div>
      <div class="dish-info">
        <h4 class="dish-name">${"$"}{dish.name}</h4>
        <p class="dish-desc">${"$"}{dish.desc}</p>
        <div class="dish-bottom">
          <span class="dish-price">₹${"$"}{dish.price}</span>
          <button class="add-btn" onclick="addToCart(${ " $"}{dish.id})">+ Add</button>
        </div>
      </div>
    </div>
  `).join("");
}

function addToCart(id) {
  const item = MENU_DATA.find(d => d.id === id);
  const existing = cart.find(c => c.id === id);
  if (existing) {
    existing.qty += 1;
  } else {
    cart.push({ ...item, qty: 1 });
  }
  updateCartUi();
}

function removeFromCart(id) {
  const index = cart.findIndex(c => c.id === id);
  if (index !== -1) {
    if (cart[index].qty > 1) {
      cart[index].qty -= 1;
    } else {
      cart.splice(index, 1);
    }
  }
  updateCartUi();
}

function updateCartUi() {
  const count = cart.reduce((acc, c) => acc + c.qty, 0);
  document.getElementById("cartCount").textContent = count;

  const list = document.getElementById("cartItemsList");
  if (cart.length === 0) {
    list.innerHTML = "<p style='color:#888; text-align:center; padding:20px;'>Your cart is empty.</p>";
  } else {
    list.innerHTML = cart.map(item => `
      <div class="cart-item">
        <div>
          <strong>${"$"}{item.name}</strong><br>
          <small style="color:#aaa;">₹${"$"}{item.price} x ${"$"}{item.qty}</small>
        </div>
        <div style="display:flex; gap:6px; align-items:center;">
          <button class="add-btn" onclick="removeFromCart(${ " $"}{item.id})">-</button>
          <span>${"$"}{item.qty}</span>
          <button class="add-btn" onclick="addToCart(${ " $"}{item.id})">+</button>
        </div>
      </div>
    `).join("");
  }

  const subtotal = cart.reduce((acc, c) => acc + (c.price * c.qty), 0);
  document.getElementById("subtotalText").textContent = "₹" + subtotal;

  let discount = 0;
  if (appliedCoupon === "GOLDY50") {
    discount = Math.min(Math.round(subtotal * 0.5), 150);
  }

  if (discount > 0) {
    document.getElementById("discountRow").style.display = "flex";
    document.getElementById("discountText").textContent = "-₹" + discount;
  } else {
    document.getElementById("discountRow").style.display = "none";
  }

  const total = Math.max(0, subtotal - discount);
  document.getElementById("totalText").textContent = "₹" + total;
}

function setupEventListeners() {
  document.getElementById("searchInput").addEventListener("input", renderDishes);
  
  const modal = document.getElementById("cartModal");
  document.getElementById("openCartBtn").addEventListener("click", () => modal.classList.add("open"));
  document.getElementById("closeCartBtn").addEventListener("click", () => modal.classList.remove("open"));

  document.getElementById("applyCouponBtn").addEventListener("click", () => {
    const code = document.getElementById("couponInput").value.trim().toUpperCase();
    if (code === "GOLDY50") {
      appliedCoupon = "GOLDY50";
      alert("🎉 Coupon GOLDY50 applied successfully! Flat 50% discount.");
    } else {
      alert("Invalid coupon code. Try GOLDY50.");
    }
    updateCartUi();
  });

  document.getElementById("checkoutBtn").addEventListener("click", () => {
    if (cart.length === 0) {
      alert("Please add dishes to your cart first.");
      return
    }
    alert("🎉 Order placed successfully! Live delivery tracking has begun. Estimated time: 24 mins.");
    cart = [];
    appliedCoupon = null;
    modal.classList.remove("open");
    updateCartUi();
  });
}
""".trimIndent()

        val readme = """
# $title

Generated with **Goldy Skydive Live IDE** in ultra-speed autonomous mode.

### Features
- 🚀 Multi-file modular architecture (`index.html`, `styles.css`, `data.js`, `app.js`).
- 🛒 Full Cart & Order Engine with real-time subtotal, coupon calculation (`GOLDY50`), and checkout.
- 📱 Responsive design optimized for Android mobile screens and desktop browsers.
- 🎨 Material 3 + Obsidian Gold aesthetic with glassmorphism.
""".trimIndent()

        val files = listOf(
            ProjectFile("index.html", html, "html"),
            ProjectFile("styles.css", css, "css"),
            ProjectFile("data.js", dataJs, "javascript"),
            ProjectFile("app.js", appJs, "javascript"),
            ProjectFile("README.md", readme, "markdown")
        )

        // Bundle into self-contained HTML for instant offline WebView rendering
        val standaloneHtml = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>$title</title>
  <style>
  $css
  </style>
</head>
<body>
  ${html.substringAfter("<body>").substringBefore("</body>").replace("""<script src="data.js"></script>""", "").replace("""<script src="app.js"></script>""", "")}
  <script>
  $dataJs
  $appJs
  </script>
</body>
</html>
""".trimIndent()

        return GeneratedProject(title, "Full-Stack Restaurant Delivery App", files, standaloneHtml)
    }

    private fun generateEcommerceProject(prompt: String, stylePreset: String): GeneratedProject {
        val isFlipkart = prompt.contains("flipkart", ignoreCase = true)
        val title = if (isFlipkart) "Flipkart Big Billion Store" else "Amazon Prime Marketplace"
        val brandMain = if (isFlipkart) "Flipkart" else "Amazon"
        val brandSub = if (isFlipkart) "Plus • Explore" else "Prime • Express"
        val primaryHex = if (isFlipkart) "#2874F0" else "#131921"
        val accentHex = if (isFlipkart) "#FFE500" else "#FF9900"
        val ctaTextHex = "#111827"
        val heroHeading = if (isFlipkart) "Big Billion Days Live!" else "Great Prime Festival Live!"
        val heroSub = if (isFlipkart) "Up to 80% OFF • SuperCoins • Open Box Delivery" else "Up to 75% OFF • Free 1-Day Delivery • No-Cost EMI"

        val html = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>$title</title>
  <link rel="stylesheet" href="styles.css">
</head>
<body>
  <nav class="nav">
    <div class="nav-brand">$brandMain <span>$brandSub</span></div>
    <div class="nav-search">
      <input type="text" id="searchInput" placeholder="Search phones, laptops, fashion, deals...">
    </div>
    <div class="nav-actions">
      <button class="pill-btn" id="openOrdersBtn">Orders</button>
      <button class="pill-btn" id="openWishBtn">❤ <span id="wishCount">0</span></button>
      <button class="cart-btn" id="openCartBtn">Cart (<span id="cartCount">0</span>)</button>
    </div>
  </nav>

  <section class="hero">
    <div class="hero-copy">
      <div class="sale-badge">⚡ FLASH SALE ENDS IN <span id="countdownTimer">02:14:55</span></div>
      <h2>$heroHeading</h2>
      <p>$heroSub</p>
    </div>
    <div class="promo-box">Use code <strong>SUPER10</strong> for extra 10% OFF</div>
  </section>

  <main class="container">
    <div class="toolbar">
      <div class="filter-bar" id="categoryTabs"></div>
      <select id="sortSelect" class="sort-select">
        <option value="featured">Sort: Featured</option>
        <option value="low">Price: Low to High</option>
        <option value="high">Price: High to Low</option>
        <option value="rating">Top Rated</option>
      </select>
    </div>
    <div class="products-grid" id="productsGrid"></div>
  </main>

  <div class="modal-backdrop" id="cartModal">
    <div class="modal">
      <div class="modal-header">
        <h3>Your Cart & Checkout</h3>
        <button class="close-btn" id="closeCartBtn">&times;</button>
      </div>
      <div class="cart-items" id="cartItemsList"></div>
      <div class="cart-footer">
        <div class="promo-row">
          <input type="text" id="promoInput" placeholder="Promo code (SUPER10)">
          <button class="pill-btn" id="applyPromoBtn">Apply</button>
        </div>
        <div class="summary-line"><span>Subtotal</span><span id="subtotalText">₹0</span></div>
        <div class="summary-line discount" id="discountRow" style="display:none;"><span>Promo Discount (10%)</span><span id="discountText">-₹0</span></div>
        <div class="total-row"><span>Total Payable</span><span id="totalText">₹0</span></div>
        <button class="checkout-btn" id="checkoutBtn">Place Order Now</button>
      </div>
    </div>
  </div>

  <div class="modal-backdrop" id="ordersModal">
    <div class="modal">
      <div class="modal-header">
        <h3>Live Order Tracking</h3>
        <button class="close-btn" id="closeOrdersBtn">&times;</button>
      </div>
      <div class="cart-items" id="ordersList"></div>
    </div>
  </div>

  <div class="modal-backdrop" id="detailModal">
    <div class="modal">
      <div class="modal-header">
        <h3 id="detailTitle">Product Details</h3>
        <button class="close-btn" id="closeDetailBtn">&times;</button>
      </div>
      <div class="cart-items" id="detailBody"></div>
    </div>
  </div>

  <div id="toast" class="toast"></div>

  <script src="data.js"></script>
  <script src="app.js"></script>
</body>
</html>
""".trimIndent()

        val css = """
* { box-sizing: border-box; margin:0; padding:0; font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; }
body { background: #0D1117; color: #F9FAFB; min-height: 100vh; }
.nav { background: $primaryHex; padding: 12px 16px; display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px; position: sticky; top: 0; z-index: 20; box-shadow: 0 4px 16px rgba(0,0,0,0.35); }
.nav-brand { font-size: 20px; font-weight: 900; color: $accentHex; letter-spacing: -0.3px; }
.nav-brand span { color: #FFF; font-size: 12px; font-weight: 500; opacity: 0.9; display: block; margin-top: -2px; }
.nav-search { flex: 1; min-width: 180px; }
.nav-search input { width: 100%; padding: 10px 14px; border-radius: 10px; border: none; background: #FFFFFF; color: #111827; font-size: 13px; outline: none; }
.nav-actions { display: flex; gap: 8px; align-items: center; }
.pill-btn { background: rgba(255,255,255,0.16); color: #FFF; border: 1px solid rgba(255,255,255,0.28); padding: 8px 12px; border-radius: 10px; cursor: pointer; font-weight: 600; font-size: 12px; }
.cart-btn { background: $accentHex; color: $ctaTextHex; font-weight: 800; border: none; padding: 9px 14px; border-radius: 10px; cursor: pointer; font-size: 12px; }
.hero { background: linear-gradient(135deg, $primaryHex 0%, #111827 72%); padding: 20px 16px; display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 12px; border-bottom: 2px solid $accentHex; }
.sale-badge { display: inline-block; background: rgba(0,0,0,0.35); color: $accentHex; font-size: 11px; font-weight: 800; padding: 5px 10px; border-radius: 99px; margin-bottom: 8px; }
.hero h2 { font-size: 22px; margin-bottom: 4px; }
.hero p { font-size: 13px; color: rgba(255,255,255,0.88); }
.promo-box { background: rgba(255,255,255,0.12); border: 1px dashed $accentHex; padding: 10px 14px; border-radius: 12px; font-size: 12px; }
.container { max-width: 1120px; margin: 16px auto; padding: 0 14px 40px; }
.toolbar { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 16px; }
.filter-bar { display: flex; gap: 8px; overflow-x: auto; padding-bottom: 4px; }
.filter-chip { background: #161B22; color: #CBD5E1; border: 1px solid #30363D; padding: 7px 14px; border-radius: 99px; cursor: pointer; white-space: nowrap; font-size: 12px; font-weight: 600; }
.filter-chip.active { background: $accentHex; color: $ctaTextHex; border-color: $accentHex; }
.sort-select { background: #161B22; color: #FFF; border: 1px solid #30363D; padding: 8px 12px; border-radius: 10px; font-size: 12px; }
.products-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(220px, 1fr)); gap: 14px; }
.product-card { background: #161B22; border: 1px solid #30363D; border-radius: 16px; overflow: hidden; display: flex; flex-direction: column; transition: transform 0.18s, border-color 0.18s; }
.product-card:hover { border-color: $accentHex; transform: translateY(-2px); }
.product-top { position: relative; height: 132px; background: linear-gradient(145deg, #1E293B, #0F172A); display: flex; align-items: center; justify-content: center; font-size: 52px; cursor: pointer; }
.discount-tag { position: absolute; top: 10px; left: 10px; background: #10B981; color: #052E16; font-size: 10px; font-weight: 800; padding: 3px 8px; border-radius: 6px; }
.wish-btn { position: absolute; top: 8px; right: 8px; background: rgba(0,0,0,0.55); border: none; color: #FFF; width: 32px; height: 32px; border-radius: 50%; cursor: pointer; font-size: 15px; }
.wish-btn.saved { color: #FB7185; }
.product-body { padding: 12px; flex: 1; display: flex; flex-direction: column; gap: 6px; }
.product-title { font-size: 14px; font-weight: 700; line-height: 1.3; }
.product-rating { display: inline-flex; align-items: center; gap: 6px; font-size: 11px; color: #94A3B8; }
.rate-pill { background: #15803D; color: #FFF; padding: 2px 6px; border-radius: 5px; font-weight: 700; }
.price-row { display: flex; align-items: baseline; gap: 8px; margin-top: auto; }
.product-price { font-size: 18px; font-weight: 800; color: $accentHex; }
.mrp { font-size: 12px; color: #64748B; text-decoration: line-through; }
.delivery { font-size: 11px; color: #34D399; }
.btn-row { display: flex; gap: 6px; margin-top: 4px; }
.buy-btn { flex: 1; background: $accentHex; color: $ctaTextHex; font-weight: 800; border: none; padding: 9px; border-radius: 10px; cursor: pointer; font-size: 12px; }
.info-btn { background: #21262D; color: #E2E8F0; border: 1px solid #30363D; padding: 9px 10px; border-radius: 10px; cursor: pointer; font-size: 12px; }
.modal-backdrop { display: none; position: fixed; inset: 0; background: rgba(0,0,0,0.75); z-index: 100; align-items: center; justify-content: center; padding: 14px; }
.modal-backdrop.open { display: flex; }
.modal { background: #161B22; border: 1px solid #30363D; border-radius: 18px; width: 100%; max-width: 460px; overflow: hidden; }
.modal-header { padding: 14px 16px; border-bottom: 1px solid #30363D; display: flex; justify-content: space-between; align-items: center; }
.close-btn { background: none; border: none; color: #94A3B8; font-size: 24px; cursor: pointer; }
.cart-items { padding: 14px; max-height: 48vh; overflow-y: auto; display: flex; flex-direction: column; gap: 10px; }
.cart-row { display: flex; justify-content: space-between; align-items: center; gap: 10px; background: #0D1117; padding: 10px; border-radius: 12px; border: 1px solid #21262D; }
.qty-box { display: flex; align-items: center; gap: 6px; }
.qty-btn { width: 26px; height: 26px; border-radius: 6px; border: 1px solid #30363D; background: #21262D; color: #FFF; font-weight: 700; cursor: pointer; }
.cart-footer { padding: 14px; border-top: 1px solid #30363D; background: #0D1117; display: flex; flex-direction: column; gap: 8px; }
.promo-row { display: flex; gap: 8px; }
.promo-row input { flex: 1; background: #161B22; border: 1px solid #30363D; color: #FFF; border-radius: 10px; padding: 8px 10px; font-size: 12px; }
.summary-line, .total-row { display: flex; justify-content: space-between; font-size: 13px; color: #CBD5E1; }
.summary-line.discount { color: #34D399; }
.total-row { font-size: 16px; font-weight: 800; color: $accentHex; padding-top: 4px; border-top: 1px solid #21262D; }
.checkout-btn { width: 100%; background: $accentHex; color: $ctaTextHex; font-weight: 900; border: none; padding: 12px; border-radius: 12px; cursor: pointer; font-size: 14px; }
.order-card { background: #0D1117; border: 1px solid #30363D; border-radius: 12px; padding: 12px; font-size: 12px; }
.order-steps { margin-top: 8px; color: #34D399; font-weight: 600; }
.toast { position: fixed; bottom: 20px; left: 50%; transform: translateX(-50%); background: #111827; border: 1px solid $accentHex; color: #FFF; padding: 10px 16px; border-radius: 99px; font-size: 12px; font-weight: 600; opacity: 0; pointer-events: none; transition: opacity 0.25s; z-index: 200; }
.toast.show { opacity: 1; }
""".trimIndent()

        val dataJs = """
const PRODUCTS = [
  { id: 1, name: "Samsung Galaxy S25 Ultra 5G (256GB)", category: "Mobiles", price: 119999, mrp: 134999, rating: 4.8, reviews: 4210, icon: "📱", desc: "Snapdragon 8 Elite, 200MP Quad Tele Camera, Titanium Frame, 5000mAh Battery." },
  { id: 2, name: "Apple MacBook Air M3 (16GB / 512GB)", category: "Laptops", price: 114900, mrp: 134900, rating: 4.9, reviews: 2890, icon: "💻", desc: "Liquid Retina display, 18-hour battery life, MagSafe charging, whisper-quiet design." },
  { id: 3, name: "Sony WH-1000XM5 Wireless ANC", category: "Audio", price: 24990, mrp: 34990, rating: 4.8, reviews: 6140, icon: "🎧", desc: "Industry-leading active noise cancellation, 30h battery, multipoint Bluetooth." },
  { id: 4, name: "PlayStation 5 Slim Digital Edition", category: "Gaming", price: 44990, mrp: 49990, rating: 4.9, reviews: 3120, icon: "🎮", desc: "1TB ultra-high speed SSD, 4K 120Hz ray tracing, DualSense haptic controller." },
  { id: 5, name: "Titan Edge Titanium Smartwatch", category: "Wearables", price: 8999, mrp: 15999, rating: 4.5, reviews: 1850, icon: "⌚", desc: "AMOLED always-on display, GPS tracking, SpO2 monitor, 10-day battery." },
  { id: 6, name: "Nike Air Zoom Pegasus Running Shoes", category: "Fashion", price: 5499, mrp: 9995, rating: 4.6, reviews: 2410, icon: "👟", desc: "Breathable mesh upper, responsive dual Air Zoom cushioning for daily runs." },
  { id: 7, name: "Keychron K2 Mechanical RGB Keyboard", category: "Laptops", price: 6299, mrp: 8999, rating: 4.7, reviews: 980, icon: "⌨️", desc: "Hot-swappable tactile switches, aluminum frame, Mac/Windows/Android support." },
  { id: 8, name: "Dyson-Class Smart Cordless Vacuum", category: "Home", price: 18499, mrp: 29999, rating: 4.6, reviews: 1120, icon: "🏠", desc: "HEPA filtration, laser dust detection, 60-min fade-free suction power." }
];
""".trimIndent()

        val appJs = """
let cart = [];
let wishlist = [];
let orders = [];
let activeCategory = "All";
let promoApplied = false;
let countdownSec = 2 * 3600 + 14 * 60 + 55;

document.addEventListener("DOMContentLoaded", () => {
  renderCategories();
  renderProducts();
  setupEvents();
  startCountdown();
});

function showToast(msg) {
  const t = document.getElementById("toast");
  t.textContent = msg;
  t.classList.add("show");
  clearTimeout(window.__toastTimer);
  window.__toastTimer = setTimeout(() => t.classList.remove("show"), 2000);
}

function startCountdown() {
  setInterval(() => {
    if (countdownSec <= 0) countdownSec = 7200;
    countdownSec--;
    const h = String(Math.floor(countdownSec / 3600)).padStart(2, "0");
    const m = String(Math.floor((countdownSec % 3600) / 60)).padStart(2, "0");
    const s = String(countdownSec % 60).padStart(2, "0");
    const el = document.getElementById("countdownTimer");
    if (el) el.textContent = h + ":" + m + ":" + s;
  }, 1000);
}

function renderCategories() {
  const cats = ["All", ...new Set(PRODUCTS.map(p => p.category))];
  document.getElementById("categoryTabs").innerHTML = cats.map(c =>
    '<button class="filter-chip ' + (c === activeCategory ? 'active' : '') + '" onclick="selectCat(\'' + c + '\')">' + c + '</button>'
  ).join("");
}

function selectCat(c) {
  activeCategory = c;
  renderCategories();
  renderProducts();
}

function renderProducts() {
  const q = document.getElementById("searchInput").value.toLowerCase();
  const sort = document.getElementById("sortSelect").value;
  let filtered = PRODUCTS.filter(p =>
    (activeCategory === "All" || p.category === activeCategory) &&
    (p.name.toLowerCase().includes(q) || p.category.toLowerCase().includes(q))
  );
  if (sort === "low") filtered.sort((a, b) => a.price - b.price);
  else if (sort === "high") filtered.sort((a, b) => b.price - a.price);
  else if (sort === "rating") filtered.sort((a, b) => b.rating - a.rating);

  document.getElementById("productsGrid").innerHTML = filtered.map(p => {
    const off = Math.round(((p.mrp - p.price) / p.mrp) * 100);
    const saved = wishlist.includes(p.id);
    return '<div class="product-card">' +
      '<div class="product-top" onclick="openDetail(' + p.id + ')">' +
        '<span class="discount-tag">' + off + '% OFF</span>' +
        '<button class="wish-btn ' + (saved ? 'saved' : '') + '" onclick="event.stopPropagation(); toggleWish(' + p.id + ')">' + (saved ? '♥' : '♡') + '</button>' +
        '<span>' + p.icon + '</span>' +
      '</div>' +
      '<div class="product-body">' +
        '<div class="product-title">' + p.name + '</div>' +
        '<div class="product-rating"><span class="rate-pill">' + p.rating + ' ★</span> (' + p.reviews.toLocaleString('en-IN') + ')</div>' +
        '<div class="price-row"><span class="product-price">₹' + p.price.toLocaleString('en-IN') + '</span><span class="mrp">₹' + p.mrp.toLocaleString('en-IN') + '</span></div>' +
        '<div class="delivery">FREE Tomorrow Delivery</div>' +
        '<div class="btn-row">' +
          '<button class="buy-btn" onclick="addToCart(' + p.id + ')">Add to Cart</button>' +
          '<button class="info-btn" onclick="openDetail(' + p.id + ')">View</button>' +
        '</div>' +
      '</div>' +
    '</div>';
  }).join("");
}

function toggleWish(id) {
  if (wishlist.includes(id)) {
    wishlist = wishlist.filter(x => x !== id);
    showToast("Removed from wishlist");
  } else {
    wishlist.push(id);
    showToast("Saved to wishlist ♥");
  }
  document.getElementById("wishCount").textContent = wishlist.length;
  renderProducts();
}

function openDetail(id) {
  const p = PRODUCTS.find(x => x.id === id);
  if (!p) return;
  document.getElementById("detailTitle").textContent = p.name;
  document.getElementById("detailBody").innerHTML =
    '<div style="text-align:center; font-size:64px; padding:12px 0;">' + p.icon + '</div>' +
    '<p style="color:#CBD5E1; font-size:13px; line-height:1.5;">' + p.desc + '</p>' +
    '<div style="font-size:20px; font-weight:800; color:$accentHex;">₹' + p.price.toLocaleString('en-IN') + '</div>' +
    '<button class="checkout-btn" onclick="addToCart(' + p.id + '); document.getElementById(\'detailModal\').classList.remove(\'open\');">Add to Cart</button>';
  document.getElementById("detailModal").classList.add("open");
}

function addToCart(id) {
  const item = PRODUCTS.find(p => p.id === id);
  const exist = cart.find(c => c.id === id);
  if (exist) exist.qty += 1;
  else cart.push({ ...item, qty: 1 });
  updateCart();
  showToast(item.name.split(" ")[0] + " added to cart");
}

function changeQty(id, delta) {
  const idx = cart.findIndex(c => c.id === id);
  if (idx === -1) return;
  cart[idx].qty += delta;
  if (cart[idx].qty <= 0) cart.splice(idx, 1);
  updateCart();
}

function updateCart() {
  const count = cart.reduce((a, b) => a + b.qty, 0);
  document.getElementById("cartCount").textContent = count;
  const list = document.getElementById("cartItemsList");
  if (cart.length === 0) {
    list.innerHTML = "<p style='color:#94A3B8; text-align:center; padding:16px;'>Your cart is empty. Start shopping!</p>";
  } else {
    list.innerHTML = cart.map(c =>
      '<div class="cart-row">' +
        '<div><div style="font-size:13px; font-weight:700;">' + c.icon + ' ' + c.name + '</div><div style="font-size:12px; color:$accentHex;">₹' + (c.price * c.qty).toLocaleString('en-IN') + '</div></div>' +
        '<div class="qty-box">' +
          '<button class="qty-btn" onclick="changeQty(' + c.id + ', -1)">-</button>' +
          '<span>' + c.qty + '</span>' +
          '<button class="qty-btn" onclick="changeQty(' + c.id + ', 1)">+</button>' +
        '</div>' +
      '</div>'
    ).join("");
  }
  const subtotal = cart.reduce((a, b) => a + (b.price * b.qty), 0);
  const discount = promoApplied ? Math.round(subtotal * 0.10) : 0;
  const total = subtotal - discount;
  document.getElementById("subtotalText").textContent = "₹" + subtotal.toLocaleString('en-IN');
  document.getElementById("discountRow").style.display = promoApplied && discount > 0 ? "flex" : "none";
  document.getElementById("discountText").textContent = "-₹" + discount.toLocaleString('en-IN');
  document.getElementById("totalText").textContent = "₹" + total.toLocaleString('en-IN');
}

function renderOrders() {
  const el = document.getElementById("ordersList");
  if (orders.length === 0) {
    el.innerHTML = "<p style='color:#94A3B8; text-align:center; padding:16px;'>No active orders yet.</p>";
    return;
  }
  el.innerHTML = orders.map(o =>
    '<div class="order-card">' +
      '<strong>Order #' + o.id + '</strong> • ₹' + o.total.toLocaleString('en-IN') +
      '<div style="color:#94A3B8; margin-top:4px;">' + o.items + ' item(s) • Arriving Tomorrow</div>' +
      '<div class="order-steps">✓ Confirmed → ✓ Packed → ● Out for Dispatch → ○ Delivered</div>' +
    '</div>'
  ).join("");
}

function setupEvents() {
  document.getElementById("searchInput").addEventListener("input", renderProducts);
  document.getElementById("sortSelect").addEventListener("change", renderProducts);
  const cartM = document.getElementById("cartModal");
  const ordersM = document.getElementById("ordersModal");
  const detailM = document.getElementById("detailModal");
  document.getElementById("openCartBtn").addEventListener("click", () => { updateCart(); cartM.classList.add("open"); });
  document.getElementById("closeCartBtn").addEventListener("click", () => cartM.classList.remove("open"));
  document.getElementById("openOrdersBtn").addEventListener("click", () => { renderOrders(); ordersM.classList.add("open"); });
  document.getElementById("closeOrdersBtn").addEventListener("click", () => ordersM.classList.remove("open"));
  document.getElementById("closeDetailBtn").addEventListener("click", () => detailM.classList.remove("open"));
  document.getElementById("openWishBtn").addEventListener("click", () => showToast(wishlist.length + " item(s) saved in wishlist"));
  document.getElementById("applyPromoBtn").addEventListener("click", () => {
    const code = document.getElementById("promoInput").value.trim().toUpperCase();
    if (code === "SUPER10") {
      promoApplied = true;
      updateCart();
      showToast("SUPER10 applied — 10% OFF!");
    } else {
      showToast("Try code SUPER10 for 10% off");
    }
  });
  document.getElementById("checkoutBtn").addEventListener("click", () => {
    if (cart.length === 0) { showToast("Cart is empty!"); return; }
    const subtotal = cart.reduce((a, b) => a + (b.price * b.qty), 0);
    const total = promoApplied ? Math.round(subtotal * 0.90) : subtotal;
    const itemCount = cart.reduce((a, b) => a + b.qty, 0);
    orders.unshift({ id: Math.floor(100000 + Math.random() * 900000), total, items: itemCount });
    cart = [];
    promoApplied = false;
    cartM.classList.remove("open");
    updateCart();
    renderOrders();
    ordersM.classList.add("open");
    showToast("Order confirmed!");
  });
}
""".trimIndent()

        val composeAppCode = """
// Generated by J.A.R.V.I.S. (Goldy AI Manager's App Architect)
// Android Jetpack Compose Starter for $title
package com.example.marketplace

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class MarketplaceProduct(
    val id: Int,
    val name: String,
    val category: String,
    val priceInr: Int,
    val rating: Float
)

@Composable
fun MarketplaceHomeScreen(products: List<MarketplaceProduct>) {
    var query by remember { mutableStateOf("") }
    var cartCount by remember { mutableIntStateOf(0) }
    val filtered = remember(products, query) {
        products.filter { it.name.contains(query, ignoreCase = true) }
    }

    Scaffold(
        topBar = {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("$brandMain App", style = MaterialTheme.typography.titleLarge)
                Text("Cart: ${'$'}cartCount", style = MaterialTheme.typography.labelLarge)
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search $brandMain products...") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { item ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.titleSmall)
                                Text("₹${'$'}{item.priceInr} • ★ ${'$'}{item.rating}")
                            }
                            Button(onClick = { cartCount++ }) { Text("Add") }
                        }
                    }
                }
            }
        }
    }
}
""".trimIndent()

        val files = listOf(
            ProjectFile("index.html", html, "html"),
            ProjectFile("styles.css", css, "css"),
            ProjectFile("data.js", dataJs, "javascript"),
            ProjectFile("app.js", appJs, "javascript"),
            ProjectFile("MarketplaceHomeScreen.kt", composeAppCode, "kotlin"),
            ProjectFile("README.md", "# $title\nBuilt by J.A.R.V.I.S. (managed by Goldy).\nIncludes responsive storefront, Flash Sale timer, wishlist, promo code SUPER10, live order tracking, and Android Jetpack Compose starter code.", "markdown")
        )

        val standalone = """
<!DOCTYPE html>
<html lang="en">
<head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"><title>$title</title><style>$css</style></head>
<body>
${html.substringAfter("<body>").substringBefore("</body>").replace("""<script src="data.js"></script>""", "").replace("""<script src="app.js"></script>""", "")}
<script>$dataJs $appJs</script>
</body>
</html>
""".trimIndent()

        return GeneratedProject(
            title,
            if (isFlipkart) "Flipkart-Class Full-Stack E-Commerce Website" else "Amazon-Class Full-Stack App & Storefront",
            files,
            standalone
        )
    }

    private fun generateFitnessProject(prompt: String, stylePreset: String): GeneratedProject {
        val title = "Titan Iron Fitness & Gym"
        val html = """
<!DOCTYPE html>
<html>
<head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"><title>$title</title><link rel="stylesheet" href="styles.css"></head>
<body>
  <div class="hero">
    <h1>TITAN <span>IRON</span></h1>
    <p>Elite Strength, Crossfit & High-Performance Coaching</p>
    <button class="join-btn" onclick="alert('Welcome to Titan Iron! Our trainer will contact you shortly.')">Start 7-Day Free Trial</button>
  </div>
  <div class="features">
    <div class="feat"><h3>🏋️ Heavy Iron Area</h3><p>Olympic barbells, calibrated plates & monolifts</p></div>
    <div class="feat"><h3>⚡ HIIT & Cardio</h3><p>Curved treadmills, ski ergs & assault bikes</p></div>
    <div class="feat"><h3>🧘 Recovery Sauna</h3><p>Infrared sauna, cold plunge tubs & physical therapy</p></div>
  </div>
  <script src="app.js"></script>
</body>
</html>
""".trimIndent()

        val css = """
* { box-sizing: border-box; margin:0; padding:0; font-family: -apple-system, sans-serif; }
body { background: #0A0A0A; color: #FFF; }
.hero { padding: 60px 20px; text-align: center; background: radial-gradient(circle at center, #261E05, #0A0A0A); border-bottom: 2px solid #D4AF37; }
.hero h1 { font-size: 38px; color: #D4AF37; letter-spacing: 2px; }
.hero h1 span { color: #FFF; }
.hero p { color: #AAA; margin: 12px 0 24px; font-size: 16px; }
.join-btn { background: #D4AF37; color: #000; font-weight: 800; border: none; padding: 14px 28px; border-radius: 30px; font-size: 16px; cursor: pointer; }
.features { display: grid; grid-template-columns: repeat(auto-fit, minmax(240px, 1fr)); gap: 20px; max-width: 1000px; margin: 40px auto; padding: 0 16px; }
.feat { background: #141414; border: 1px solid #282828; border-radius: 14px; padding: 24px; }
.feat h3 { color: #D4AF37; margin-bottom: 8px; }
.feat p { color: #888; font-size: 14px; }
""".trimIndent()

        val appJs = "// Titan Iron Gym App\nconsole.log('Titan Iron Gym loaded');"

        val files = listOf(
            ProjectFile("index.html", html, "html"),
            ProjectFile("styles.css", css, "css"),
            ProjectFile("app.js", appJs, "javascript"),
            ProjectFile("README.md", "# Titan Iron Gym\nHigh performance landing page.", "markdown")
        )
        val standalone = "<!DOCTYPE html><html><head><style>$css</style></head><body>${html.substringAfter("<body>").substringBefore("</body>").replace("""<script src="app.js"></script>""", "")}<script>$appJs</script></body></html>"
        return GeneratedProject(title, "Gym & Fitness Showcase", files, standalone)
    }

    private fun generateDynamicPortfolioProject(prompt: String, stylePreset: String): GeneratedProject {
        val title = prompt.ifBlank { "Modern Developer Portfolio" }
        val html = """
<!DOCTYPE html>
<html>
<head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"><title>$title</title><link rel="stylesheet" href="styles.css"></head>
<body>
  <div class="card">
    <div class="avatar">⚡</div>
    <h2>$title</h2>
    <p>Crafting high-speed web apps, AI systems & sleek digital experiences.</p>
    <div class="tags">
      <span>AI Engineering</span><span>Kotlin</span><span>Full-Stack</span><span>Fast Delivery</span>
    </div>
    <button class="cta" onclick="alert('Contact form request sent!')">Get In Touch</button>
  </div>
  <script src="app.js"></script>
</body>
</html>
""".trimIndent()

        val css = """
* { box-sizing: border-box; margin:0; padding:0; font-family: -apple-system, sans-serif; }
body { background: #0D0F14; color: #FFF; min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 20px; }
.card { background: #141824; border: 1px solid #232A3E; border-radius: 20px; padding: 36px 28px; max-width: 440px; text-align: center; }
.avatar { font-size: 40px; width: 72px; height: 72px; background: #1F2538; border-radius: 50%; display: flex; align-items: center; justify-content: center; margin: 0 auto 16px; border: 2px solid #D4AF37; }
h2 { color: #D4AF37; margin-bottom: 10px; }
p { color: #9CA3AF; font-size: 14px; margin-bottom: 20px; line-height: 1.5; }
.tags { display: flex; flex-wrap: wrap; gap: 8px; justify-content: center; margin-bottom: 24px; }
.tags span { background: #1E253A; color: #D4AF37; font-size: 12px; padding: 4px 12px; border-radius: 12px; }
.cta { background: #D4AF37; color: #000; font-weight: 700; border: none; padding: 12px 28px; border-radius: 12px; cursor: pointer; width: 100%; }
""".trimIndent()

        val appJs = "console.log('Portfolio initialized');"
        val files = listOf(
            ProjectFile("index.html", html, "html"),
            ProjectFile("styles.css", css, "css"),
            ProjectFile("app.js", appJs, "javascript"),
            ProjectFile("README.md", "# $title\nGenerated with Goldy Skydive IDE.", "markdown")
        )
        val standalone = "<!DOCTYPE html><html><head><style>$css</style></head><body>${html.substringAfter("<body>").substringBefore("</body>").replace("""<script src="app.js"></script>""", "")}<script>$appJs</script></body></html>"
        return GeneratedProject(title, "Modern Portfolio Project", files, standalone)
    }

    /**
     * Packages the project files into a standard .zip archive in the app's cache directory.
     */
    fun writeProjectZip(context: Context, project: GeneratedProject): File {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = project.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
        val zipFile = File(exportsDir, "${safeName}_project.zip")

        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            project.files.forEach { file ->
                val entry = ZipEntry(file.path)
                zos.putNextEntry(entry)
                zos.write(file.content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return zipFile
    }
}
