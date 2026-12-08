package com.shopping.list

import android.app.Application
import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.AndroidViewModel
import org.json.JSONArray
import org.json.JSONObject

data class Item(
    val id: Long,
    val name: String,
    val quantity: Int = 1,
    val checked: Boolean = false,
)

class ShoppingViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("shopping", Context.MODE_PRIVATE)

    /** All items, in insertion order. The UI sorts unchecked first. */
    val items = mutableStateListOf<Item>()

    private var lastDeleted: Pair<Int, Item>? = null
    private var lastCleared: List<Item> = emptyList()

    init {
        load()
    }

    fun add(rawName: String, quantity: Int) {
        val name = rawName.trim()
        if (name.isEmpty()) return
        // If the same item is already on the list (and not bought yet), raise its quantity.
        val existing = items.indexOfFirst { !it.checked && it.name.equals(name, ignoreCase = true) }
        if (existing >= 0) {
            val old = items[existing]
            items[existing] = old.copy(quantity = old.quantity + quantity)
        } else {
            items.add(Item(id = System.nanoTime(), name = name, quantity = quantity.coerceAtLeast(1)))
        }
        save()
    }

    fun toggle(item: Item) = update(item.id) { it.copy(checked = !it.checked) }

    fun edit(item: Item, name: String, quantity: Int) {
        if (name.isBlank()) return
        update(item.id) { it.copy(name = name.trim(), quantity = quantity.coerceAtLeast(1)) }
    }

    fun changeQuantity(item: Item, delta: Int) =
        update(item.id) { it.copy(quantity = (it.quantity + delta).coerceAtLeast(1)) }

    /** Returns false if the item was already gone (e.g. a repeated swipe callback). */
    fun delete(item: Item): Boolean {
        val index = items.indexOfFirst { it.id == item.id }
        if (index < 0) return false
        lastDeleted = index to items.removeAt(index)
        save()
        return true
    }

    fun undoDelete() {
        val (index, item) = lastDeleted ?: return
        items.add(index.coerceAtMost(items.size), item)
        lastDeleted = null
        save()
    }

    fun clearChecked(): Int {
        lastCleared = items.filter { it.checked }
        items.removeAll { it.checked }
        save()
        return lastCleared.size
    }

    fun clearAll(): Int {
        lastCleared = items.toList()
        items.clear()
        save()
        return lastCleared.size
    }

    fun undoClear() {
        items.addAll(lastCleared)
        lastCleared = emptyList()
        save()
    }

    fun shareText(): String {
        val pending = items.filter { !it.checked }
        if (pending.isEmpty()) return "רשימת הקניות ריקה"
        return buildString {
            appendLine("🛒 רשימת קניות:")
            pending.forEach { item ->
                append("• ").append(item.name)
                if (item.quantity > 1) append(" ×").append(item.quantity)
                appendLine()
            }
        }.trimEnd()
    }

    private inline fun update(id: Long, change: (Item) -> Item) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        items[index] = change(items[index])
        save()
    }

    private fun load() {
        val json = prefs.getString(KEY, null) ?: return
        runCatching {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                items.add(
                    Item(
                        id = o.getLong("id"),
                        name = o.getString("name"),
                        quantity = o.optInt("qty", 1),
                        checked = o.optBoolean("checked", false),
                    )
                )
            }
        }
    }

    private fun save() {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("name", it.name)
                    .put("qty", it.quantity)
                    .put("checked", it.checked)
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    private companion object {
        const val KEY = "items"
    }
}
