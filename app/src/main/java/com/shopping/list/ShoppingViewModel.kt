package com.shopping.list

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.AndroidViewModel
import org.json.JSONArray
import org.json.JSONObject

data class Item(
    val id: Long,
    val name: String,
    val quantity: Int = 1,
    val checked: Boolean = false,
)

class ShoppingList(
    val id: Long,
    name: String,
    val items: SnapshotStateList<Item> = mutableStateListOf(),
) {
    var name by mutableStateOf(name)
}

class ShoppingViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("shopping", Context.MODE_PRIVATE)

    val lists = mutableStateListOf<ShoppingList>()
    var currentId by mutableLongStateOf(0L)
        private set

    val current: ShoppingList
        get() = lists.firstOrNull { it.id == currentId } ?: lists.first()

    /** Items of the current list, in insertion order. The UI sorts unchecked first. */
    val items: SnapshotStateList<Item>
        get() = current.items

    /** Selected paper / look, see [PaperStyles]. */
    var styleId by mutableStateOf(prefs.getString(KEY_STYLE, null) ?: PaperStyles.first().id)
        private set

    fun setStyle(id: String) {
        styleId = id
        prefs.edit().putString(KEY_STYLE, id).apply()
    }

    /** Font for list items; [AUTO_FONT] means "the font that suits the chosen paper". */
    var fontId by mutableStateOf(prefs.getString(KEY_FONT, null) ?: AUTO_FONT)
        private set

    fun setFont(id: String) {
        fontId = id
        prefs.edit().putString(KEY_FONT, id).apply()
    }

    var voiceEngine by mutableStateOf(VoiceEngine.of(prefs.getString(KEY_VOICE, null) ?: ""))
        private set

    fun chooseVoiceEngine(engine: VoiceEngine) {
        voiceEngine = engine
        prefs.edit().putString(KEY_VOICE, engine.id).apply()
    }

    /** Google Cloud Speech-to-Text API key, only for [VoiceEngine.Cloud]. Stays on the phone. */
    var cloudKey by mutableStateOf(prefs.getString(KEY_CLOUD_KEY, null) ?: "")
        private set

    fun saveCloudKey(key: String) {
        cloudKey = key.trim()
        prefs.edit().putString(KEY_CLOUD_KEY, cloudKey).apply()
    }

    private var lastDeleted: Pair<Int, Item>? = null
    private var lastCleared: List<Item> = emptyList()
    private var lastDeletedList: Pair<Int, ShoppingList>? = null

    init {
        load()
        if (lists.isEmpty()) {
            lists.add(ShoppingList(newId(), DEFAULT_NAME))
        }
        if (lists.none { it.id == currentId }) currentId = lists.first().id
    }

    // ---------- Lists ----------

    fun selectList(list: ShoppingList) {
        currentId = list.id
        lastDeleted = null
        lastCleared = emptyList()
        save()
    }

    fun addList(rawName: String) {
        val name = rawName.trim()
        if (name.isEmpty()) return
        val list = ShoppingList(newId(), name)
        lists.add(list)
        selectList(list)
    }

    fun renameList(list: ShoppingList, rawName: String) {
        val name = rawName.trim()
        if (name.isEmpty()) return
        list.name = name
        save()
    }

    /** Deletes the list; if it was the last one, an empty default list takes its place. */
    fun deleteList(list: ShoppingList) {
        val index = lists.indexOfFirst { it.id == list.id }
        if (index < 0) return
        lists.removeAt(index)
        lastDeletedList = index to list
        if (lists.isEmpty()) lists.add(ShoppingList(newId(), DEFAULT_NAME))
        if (currentId == list.id) currentId = lists[(index - 1).coerceIn(0, lists.size - 1)].id
        save()
    }

    fun undoDeleteList() {
        val (index, list) = lastDeletedList ?: return
        // Drop the auto-created placeholder if it is still empty.
        if (lists.size == 1 && lists[0].items.isEmpty() && lists[0].name == DEFAULT_NAME) lists.clear()
        lists.add(index.coerceAtMost(lists.size), list)
        currentId = list.id
        lastDeletedList = null
        save()
    }

    // ---------- Items in the current list ----------

    fun add(rawName: String, quantity: Int) {
        val name = rawName.trim()
        if (name.isEmpty()) return
        // If the same item is already on the list (and not bought yet), raise its quantity.
        val existing = items.indexOfFirst { !it.checked && it.name.equals(name, ignoreCase = true) }
        if (existing >= 0) {
            val old = items[existing]
            items[existing] = old.copy(quantity = old.quantity + quantity)
        } else {
            items.add(Item(id = newId(), name = name, quantity = quantity.coerceAtLeast(1)))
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

    // ---------- Persistence ----------

    private var lastId = 0L
    private fun newId(): Long {
        lastId = maxOf(System.currentTimeMillis(), lastId + 1)
        return lastId
    }

    private inline fun update(id: Long, change: (Item) -> Item) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        items[index] = change(items[index])
        save()
    }

    private fun parseItems(arr: JSONArray): List<Item> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        Item(
            id = o.getLong("id"),
            name = o.getString("name"),
            quantity = o.optInt("qty", 1),
            checked = o.optBoolean("checked", false),
        )
    }

    private fun load() {
        runCatching {
            val json = prefs.getString(KEY_LISTS, null)
            if (json != null) {
                val arr = JSONArray(json)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val list = ShoppingList(o.getLong("id"), o.getString("name"))
                    list.items.addAll(parseItems(o.getJSONArray("items")))
                    lists.add(list)
                }
                currentId = prefs.getLong(KEY_CURRENT, 0L)
            } else {
                // Version 1 stored a single list under "items" – migrate it.
                val old = prefs.getString(KEY_OLD_ITEMS, null) ?: return@runCatching
                val list = ShoppingList(newId(), DEFAULT_NAME)
                list.items.addAll(parseItems(JSONArray(old)))
                lists.add(list)
                currentId = list.id
                save()
                prefs.edit().remove(KEY_OLD_ITEMS).apply()
            }
        }
        // Item ids from version 1 were nanoTime values; keep new ids above every existing one.
        lastId = maxOf(
            lastId,
            lists.maxOfOrNull { l -> maxOf(l.id, l.items.maxOfOrNull { it.id } ?: 0L) } ?: 0L,
        )
    }

    private fun save() {
        val arr = JSONArray()
        lists.forEach { list ->
            val items = JSONArray()
            list.items.forEach {
                items.put(
                    JSONObject()
                        .put("id", it.id)
                        .put("name", it.name)
                        .put("qty", it.quantity)
                        .put("checked", it.checked)
                )
            }
            arr.put(JSONObject().put("id", list.id).put("name", list.name).put("items", items))
        }
        prefs.edit()
            .putString(KEY_LISTS, arr.toString())
            .putLong(KEY_CURRENT, currentId)
            .apply()
    }

    private companion object {
        const val DEFAULT_NAME = "רשימה ראשית"
        const val KEY_LISTS = "lists"
        const val KEY_CURRENT = "current"
        const val KEY_OLD_ITEMS = "items"
        const val KEY_STYLE = "style"
        const val KEY_FONT = "font"
        const val KEY_VOICE = "voice_engine"
        const val KEY_CLOUD_KEY = "cloud_speech_key"
    }
}
