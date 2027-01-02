package com.example.engine

/**
 * J.A.R.V.I.S. Pro Coding Engine — provides instant, production-ready offline/hybrid
 * code architectures and static Bug Doctor diagnostics when Gemini Cloud is offline or
 * rate-limited, always addressing the user respectfully as Sir.
 */
object ProCodingEngine {

    private val CODING_INTENT_REGEX = Regex(
        """(?iu)\b(code|coding|program|script|debug|fix bug|fix code|refactor|api|backend|fastapi|express|node|react|tailwind|kotlin|compose|mvvm|python|sql|database|schema|crud|jwt|auth|login|calculator|todo|html|css|javascript|typescript|flutter|algorithm|sort|binary search)\b"""
    )

    fun isCodingQuery(query: String): Boolean = CODING_INTENT_REGEX.containsMatchIn(query)

    fun tryGenerateOfflineProSolution(query: String, userName: String): String? {
        if (!isCodingQuery(query)) return null
        val lower = query.lowercase()

        // 1. Static Bug Doctor if user pasted code with braces/errors
        if (lower.contains("debug") || lower.contains("fix") || lower.contains("error") ||
            query.contains("{") || query.contains("def ") || query.contains("fun ")
        ) {
            val report = runStaticBugDoctor(query)
            if (report != null) {
                return "Ji $userName Sir, J.A.R.V.I.S. Bug Doctor ne aapka code scan kar liya hai:\n\n$report"
            }
        }

        // 2. Ready-to-run production templates tailored by stack
        return when {
            lower.contains("fastapi") || (lower.contains("python") && (lower.contains("api") || lower.contains("backend") || lower.contains("crud"))) ->
                "Ji $userName Sir, yeh raha complete runnable **Python FastAPI REST API** (CRUD + validation + CORS):\n\n$FASTAPI_TEMPLATE"

            lower.contains("express") || (lower.contains("node") && (lower.contains("api") || lower.contains("jwt") || lower.contains("auth") || lower.contains("backend"))) ->
                "Ji $userName Sir, yeh raha complete runnable **Node.js + Express JWT Auth API**:\n\n$EXPRESS_JWT_TEMPLATE"

            lower.contains("react") || lower.contains("tailwind") ->
                "Ji $userName Sir, yeh raha complete runnable **React + Tailwind Dashboard Component**:\n\n$REACT_COMPONENT_TEMPLATE"

            lower.contains("kotlin") || lower.contains("compose") || lower.contains("mvvm") ->
                "Ji $userName Sir, yeh raha complete **Kotlin + Jetpack Compose MVVM Screen**:\n\n$KOTLIN_COMPOSE_MVVM_TEMPLATE"

            lower.contains("sql") || lower.contains("database") || lower.contains("schema") ->
                "Ji $userName Sir, yeh raha production **SQL Schema + Indexes + CRUD Queries**:\n\n$SQL_SCHEMA_TEMPLATE"

            lower.contains("binary search") || lower.contains("algorithm") || lower.contains("sort") ->
                "Ji $userName Sir, yeh raha optimized **Binary Search + Merge Sort (Kotlin & Python)**:\n\n$ALGORITHMS_TEMPLATE"

            lower.contains("html") || lower.contains("css") || lower.contains("javascript") || lower.contains("calculator") || lower.contains("todo") ->
                "Ji $userName Sir, yeh raha complete single-file **Interactive HTML5/CSS/JS App** (localStorage ready):\n\n$HTML_INTERACTIVE_TEMPLATE"

            else ->
                "Ji $userName Sir, J.A.R.V.I.S. Pro Coding Studio ready hai! Aap mujhe direct stack batayein — jaise:\n" +
                    "• \"Python FastAPI CRUD API code\"\n" +
                    "• \"Node Express JWT auth code\"\n" +
                    "• \"React Tailwind component\"\n" +
                    "• \"Kotlin Compose MVVM screen\"\n" +
                    "• \"SQL database schema\"\n" +
                    "• Ya koi bhi code paste karke bolein \"debug this code\" — aur full custom AI code ke liye Settings → Gemini API Key save kar dein Sir."
        }
    }

    private fun runStaticBugDoctor(raw: String): String? {
        val issues = mutableListOf<String>()
        val openCurly = raw.count { it == '{' }
        val closeCurly = raw.count { it == '}' }
        if (openCurly != closeCurly) {
            issues.add("• Unbalanced braces `{ }`: $openCurly opening vs $closeCurly closing.")
        }
        val openParen = raw.count { it == '(' }
        val closeParen = raw.count { it == ')' }
        if (openParen != closeParen) {
            issues.add("• Unbalanced parentheses `( )`: $openParen opening vs $closeParen closing.")
        }
        val openBracket = raw.count { it == '[' }
        val closeBracket = raw.count { it == ']' }
        if (openBracket != closeBracket) {
            issues.add("• Unbalanced brackets `[ ]`: $openBracket opening vs $closeBracket closing.")
        }
        if (Regex("""if\s*\([^=<>!]+=\s*[^=]""").containsMatchIn(raw)) {
            issues.add("• Possible assignment `=` inside `if (...)` — did you mean `==` or `===`?")
        }
        if (raw.contains("!!") && !raw.contains("!=")) {
            issues.add("• Unsafe Kotlin non-null assertion `!!` detected — prefer safe call `?.` or `?:`.")
        }
        if (Regex("""GlobalScope\.launch""").containsMatchIn(raw)) {
            issues.add("• Avoid `GlobalScope.launch` — use `viewModelScope` or `lifecycleScope` to prevent leaks.")
        }
        if (Regex("""catch\s*\([^)]*\)\s*\{\s*\}""").containsMatchIn(raw)) {
            issues.add("• Empty `catch {}` block swallows errors silently — log or surface the exception.")
        }
        if (issues.isEmpty()) return null
        return buildString {
            append("Static Bug Checks Found:\n")
            issues.forEach { append(it).append("\n") }
            append("\nTip: Live deep refactor & auto-patch ke liye Coding Studio ya Gemini API Key use karein Sir.")
        }.trim()
    }

    private const val FASTAPI_TEMPLATE = """```python
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from typing import Dict, List

app = FastAPI(title="Goldy Pro API", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

class TaskIn(BaseModel):
    title: str = Field(..., min_length=1, max_length=120)
    done: bool = False

class TaskOut(TaskIn):
    id: int

_store: Dict[int, TaskOut] = {}
_next_id = 1

@app.get("/health")
def health():
    return {"status": "ok", "items": len(_store)}

@app.get("/tasks", response_model=List[TaskOut])
def list_tasks():
    return list(_store.values())

@app.post("/tasks", response_model=TaskOut, status_code=201)
def create_task(payload: TaskIn):
    global _next_id
    item = TaskOut(id=_next_id, **payload.model_dump())
    _store[_next_id] = item
    _next_id += 1
    return item

@app.put("/tasks/{task_id}", response_model=TaskOut)
def update_task(task_id: int, payload: TaskIn):
    if task_id not in _store:
        raise HTTPException(status_code=404, detail="Task not found")
    updated = TaskOut(id=task_id, **payload.model_dump())
    _store[task_id] = updated
    return updated

@app.delete("/tasks/{task_id}")
def delete_task(task_id: int):
    if _store.pop(task_id, None) is None:
        raise HTTPException(status_code=404, detail="Task not found")
    return {"deleted": task_id}
```
Run: `uvicorn main:app --reload`"""

    private const val EXPRESS_JWT_TEMPLATE = """```javascript
import express from "express";
import bcrypt from "bcryptjs";
import jwt from "jsonwebtoken";

const app = express();
app.use(express.json());

const JWT_SECRET = process.env.JWT_SECRET || "change-me-in-env";
const users = new Map();

function requireAuth(req, res, next) {
  const token = (req.headers.authorization || "").replace(/^Bearer\s+/i, "");
  if (!token) return res.status(401).json({ error: "Missing bearer token" });
  try {
    req.user = jwt.verify(token, JWT_SECRET);
    next();
  } catch {
    return res.status(401).json({ error: "Invalid or expired token" });
  }
}

app.post("/auth/register", async (req, res) => {
  const { email, password } = req.body || {};
  if (!email || !password || password.length < 6) {
    return res.status(400).json({ error: "Valid email & 6+ char password required" });
  }
  if (users.has(email)) return res.status(409).json({ error: "Email already exists" });
  const hash = await bcrypt.hash(password, 10);
  users.set(email, { email, hash });
  res.status(201).json({ registered: true, email });
});

app.post("/auth/login", async (req, res) => {
  const { email, password } = req.body || {};
  const user = users.get(email);
  if (!user || !(await bcrypt.compare(password || "", user.hash))) {
    return res.status(401).json({ error: "Invalid credentials" });
  }
  const token = jwt.sign({ sub: email }, JWT_SECRET, { expiresIn: "2h" });
  res.json({ token });
});

app.get("/me", requireAuth, (req, res) => res.json({ email: req.user.sub }));

app.listen(process.env.PORT || 3000, () => console.log("API live on :3000"));
```"""

    private val REACT_COMPONENT_TEMPLATE = """```tsx
import React, { useMemo, useState } from "react";

interface TaskItem {
  id: number;
  title: string;
  done: boolean;
}

export default function ProTaskBoard() {
  const [tasks, setTasks] = useState<TaskItem[]>([
    { id: 1, title: "Launch J.A.R.V.I.S. Pro Module", done: true },
    { id: 2, title: "Verify API endpoints", done: false },
  ]);
  const [input, setInput] = useState("");
  const [filter, setFilter] = useState<"all" | "active" | "done">("all");

  const visible = useMemo(() => {
    if (filter === "active") return tasks.filter((t) => !t.done);
    if (filter === "done") return tasks.filter((t) => t.done);
    return tasks;
  }, [tasks, filter]);

  const addTask = (e: React.FormEvent) => {
    e.preventDefault();
    const title = input.trim();
    if (!title) return;
    setTasks((prev) => [{ id: Date.now(), title, done: false }, ...prev]);
    setInput("");
  };

  return (
    <div className="min-h-screen bg-zinc-950 text-white p-6">
      <div className="max-w-xl mx-auto space-y-4">
        <h1 className="text-2xl font-bold tracking-tight">Pro Task Board</h1>
        <form onSubmit={addTask} className="flex gap-2">
          <input
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder="Add a task..."
            className="flex-1 rounded-xl bg-zinc-900 border border-zinc-800 px-4 py-2.5 text-sm outline-none focus:border-amber-400"
          />
          <button className="rounded-xl bg-amber-400 px-4 py-2.5 text-sm font-semibold text-black">
            Add
          </button>
        </form>
        <div className="flex gap-2">
          {(["all", "active", "done"] as const).map((tab) => (
            <button
              key={tab}
              onClick={() => setFilter(tab)}
              className={`rounded-full px-3 py-1 text-xs font-medium capitalize ${'$'}{
                filter === tab ? "bg-white text-black" : "bg-zinc-900 text-zinc-400"
              }`}
            >
              {tab}
            </button>
          ))}
        </div>
        <ul className="space-y-2">
          {visible.map((task) => (
            <li
              key={task.id}
              className="flex items-center justify-between rounded-xl border border-zinc-800 bg-zinc-900/70 px-4 py-3"
            >
              <button
                onClick={() =>
                  setTasks((prev) =>
                    prev.map((t) => (t.id === task.id ? { ...t, done: !t.done } : t))
                  )
                }
                className={`text-left text-sm ${'$'}{task.done ? "line-through text-zinc-500" : ""}`}
              >
                {task.title}
              </button>
              <button
                onClick={() => setTasks((prev) => prev.filter((t) => t.id !== task.id))}
                className="text-xs text-rose-400 hover:underline"
              >
                Delete
              </button>
            </li>
          ))}
        </ul>
      </div>
    </div>
  );
}
```"""

    private const val KOTLIN_COMPOSE_MVVM_TEMPLATE = """```kotlin
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

data class ProItem(val id: Long, val title: String, val done: Boolean = false)

data class ProUiState(
    val items: List<ProItem> = emptyList(),
    val input: String = ""
)

class ProViewModel : ViewModel() {
    private val _state = MutableStateFlow(ProUiState())
    val state: StateFlow<ProUiState> = _state

    fun onInputChange(value: String) = _state.update { it.copy(input = value) }

    fun addItem() {
        val text = _state.value.input.trim()
        if (text.isEmpty()) return
        _state.update {
            it.copy(
                items = listOf(ProItem(System.nanoTime(), text)) + it.items,
                input = ""
            )
        }
    }

    fun toggle(id: Long) = _state.update { s ->
        s.copy(items = s.items.map { if (it.id == id) it.copy(done = !it.done) else it })
    }
}

@Composable
fun ProScreen(vm: ProViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = state.input,
                onValueChange = vm::onInputChange,
                modifier = Modifier.weight(1f),
                label = { Text("New task") },
                singleLine = true
            )
            Button(onClick = vm::addItem) { Text("Add") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.items, key = { it.id }) { item ->
                Card(onClick = { vm.toggle(item.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = (if (item.done) "✓ " else "○ ") + item.title,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }
}
```"""

    private const val SQL_SCHEMA_TEMPLATE = """```sql
CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) UNIQUE NOT NULL,
    password_hash TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE orders (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    total_amount NUMERIC(12, 2) NOT NULL CHECK (total_amount >= 0),
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_orders_user_created ON orders(user_id, created_at DESC);

-- Top spending customers
SELECT u.full_name, COUNT(o.id) AS order_count, SUM(o.total_amount) AS lifetime_spend
FROM users u
JOIN orders o ON o.user_id = u.id
WHERE o.status <> 'CANCELLED'
GROUP BY u.id, u.full_name
ORDER BY lifetime_spend DESC
LIMIT 10;
```"""

    private const val ALGORITHMS_TEMPLATE = """```kotlin
fun binarySearch(sorted: IntArray, target: Int): Int {
    var lo = 0
    var hi = sorted.lastIndex
    while (lo <= hi) {
        val mid = lo + (hi - lo) / 2
        when {
            sorted[mid] == target -> return mid
            sorted[mid] < target -> lo = mid + 1
            else -> hi = mid - 1
        }
    }
    return -1
}

fun mergeSort(list: List<Int>): List<Int> {
    if (list.size <= 1) return list
    val mid = list.size / 2
    val left = mergeSort(list.subList(0, mid))
    val right = mergeSort(list.subList(mid, list.size))
    val out = ArrayList<Int>(list.size)
    var i = 0; var j = 0
    while (i < left.size && j < right.size) {
        if (left[i] <= right[j]) out.add(left[i++]) else out.add(right[j++])
    }
    while (i < left.size) out.add(left[i++])
    while (j < right.size) out.add(right[j++])
    return out
}
```
Complexity: Binary Search `O(log n)` time, `O(1)` space • Merge Sort `O(n log n)` time, `O(n)` space."""

    private const val HTML_INTERACTIVE_TEMPLATE = """```html
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width,initial-scale=1" />
<title>Pro App</title>
<style>
  body { margin:0; font-family:system-ui,sans-serif; background:#070709; color:#fff; padding:20px; }
  .card { max-width:460px; margin:auto; background:#121318; border:1px solid #262934; border-radius:16px; padding:18px; }
  form { display:flex; gap:8px; }
  input { flex:1; background:#0a0b0e; border:1px solid #2e3240; color:#fff; border-radius:10px; padding:10px; }
  button { background:#e6c36b; color:#000; border:none; border-radius:10px; padding:10px 14px; font-weight:700; cursor:pointer; }
  li { display:flex; justify-content:space-between; padding:10px 0; border-bottom:1px solid #20232d; }
  .done { text-decoration:line-through; color:#888; }
</style>
</head>
<body>
<div class="card">
  <h2>J.A.R.V.I.S. Pro Tasks</h2>
  <form id="f"><input id="t" placeholder="Add task..." required /><button>Add</button></form>
  <ul id="list" style="list-style:none;padding:0;margin:14px 0 0"></ul>
</div>
<script>
  const key = "jarvis_pro_tasks";
  let items = JSON.parse(localStorage.getItem(key) || "[]");
  const list = document.getElementById("list");
  const save = () => localStorage.setItem(key, JSON.stringify(items));
  const render = () => {
    list.innerHTML = "";
    items.forEach((it, idx) => {
      const li = document.createElement("li");
      const span = document.createElement("span");
      span.textContent = it.text;
      if (it.done) span.className = "done";
      span.onclick = () => { items[idx].done = !items[idx].done; save(); render(); };
      const del = document.createElement("button");
      del.textContent = "×";
      del.onclick = () => { items.splice(idx, 1); save(); render(); };
      li.append(span, del); list.append(li);
    });
  };
  document.getElementById("f").onsubmit = (e) => {
    e.preventDefault();
    items.unshift({ text: t.value.trim(), done: false });
    t.value = ""; save(); render();
  };
  render();
</script>
</body>
</html>
```"""
}
