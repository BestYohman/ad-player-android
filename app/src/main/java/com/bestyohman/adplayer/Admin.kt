@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.bestyohman.adplayer

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** The PC app's admin as the app's own screens. The PC describes each section (/api/admin/screen: headings, lines,
 *  cards with buttons, switches and choices, links to other sections) and this draws it with the app's own controls;
 *  the buttons do what the admin page's do. Only for an admin (Settings on the PC, AD Player: Admins - "pc_admin" in
 *  /api/play/me); the PC checks it again on every call. */
object Admin {
    var open by mutableStateOf(false)
    val allowed: Boolean get() = Engine.me?.optBoolean("pc_admin", false) == true
    /** The sections opened, newest last ("history?status=failed"). */
    val stack = mutableStateListOf("admin")
    fun show() { stack.clear(); stack.add("admin"); open = true }
}

/** "history?status=failed" with param=value set (or taken out when value is empty). */
private fun withParam(target: String, param: String, value: String): String {
    val id = target.substringBefore('?')
    val args = target.substringAfter('?', "").split('&').filter { it.isNotEmpty() && it.substringBefore('=') != param }.toMutableList()
    if (value.isNotEmpty()) args.add(param + "=" + java.net.URLEncoder.encode(value, "UTF-8"))
    return if (args.isEmpty()) id else id + "?" + args.joinToString("&")
}
private fun screenPath(target: String): String {
    val id = target.substringBefore('?'); val rest = target.substringAfter('?', "")
    return "/api/admin/screen?id=" + java.net.URLEncoder.encode(id, "UTF-8") + if (rest.isNotEmpty()) "&$rest" else ""
}
private fun JSONArray?.adminStrs(): List<String> = if (this == null) emptyList() else (0 until length()).map { optString(it) }
private fun JSONArray?.pairs(): List<Pair<String, String>> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONArray(it)?.let { a -> a.optString(0) to a.optString(1) } }

@Composable
fun AdminScreen() {
    val target = Admin.stack.lastOrNull() ?: "admin"
    var s by remember(target) { mutableStateOf<JSONObject?>(null) }
    var err by remember(target) { mutableStateOf("") }
    var poke by remember { mutableStateOf(0) }
    var ask by remember { mutableStateOf<JSONObject?>(null) }                                 // an action waiting for Yes
    var choose by remember { mutableStateOf<JSONObject?>(null) }                              // a choice field being picked
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var picking by remember { mutableStateOf<JSONObject?>(null) }                             // the "upload" files are picked for
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { l ->
        picking?.let { b ->
            if (l.size > 1 && b.optBoolean("one")) Engine.say("Choose one file for this.")
            else { val f = b.optJSONObject("form"); AdminUpload.start(ctx.applicationContext, l, b.s("post"), f?.keys()?.asSequence()?.associateWith { f.optString(it) } ?: emptyMap()) }
        }
        picking = null
    }
    LaunchedEffect(AdminUpload.sent) { if (AdminUpload.sent > 0) poke++ }
    BackHandler { if (Admin.stack.size > 1) Admin.stack.removeAt(Admin.stack.size - 1) else Admin.open = false }

    LaunchedEffect(target, poke) {
        while (Admin.open) {
            try {
                val d = Api.get(screenPath(target))
                if (d.err().isNotEmpty()) err = d.err() else { err = ""; s = d }
            } catch (e: ApiError) {
                err = e.message ?: "Couldn't reach the PC."
            }
            val r = s?.optInt("refresh", 0) ?: 0
            if (r <= 0) break
            delay(r * 1000L)
        }
    }
    /** value: a field's new value (true/false, text, or a list for "checks"); null for a button. */
    fun send(a: JSONObject, value: Any? = null) {
        val body = a.optJSONObject("body")
        Engine.scope.launch {
            try {
                val d = if (body != null) {
                    // JSON: "$value" in it is the field's value
                    fun fill(x: Any?): Any? = when {
                        x is String && x == "\$value" -> when (value) { is List<*> -> JSONArray(value); null -> JSONObject.NULL; else -> value }
                        x is JSONObject -> JSONObject().also { o -> x.keys().forEach { k -> o.put(k, fill(x.opt(k))) } }
                        x is JSONArray -> JSONArray().also { o -> for (i in 0 until x.length()) o.put(fill(x.opt(i))) }
                        else -> x
                    }
                    Api.postJson(a.s("post"), fill(body) as JSONObject)
                } else {
                    val f = a.optJSONObject("form")
                    val form = (f?.keys()?.asSequence()?.associateWith { f.optString(it) } ?: emptyMap()).toMutableMap()
                    if (value != null && a.s("name").isNotEmpty()) form[a.s("name")] = when (value) {
                        is Boolean -> if (value) "1" else "0"
                        is List<*> -> value.joinToString(",")
                        else -> value.toString()
                    }
                    Api.post(a.s("post"), form)
                }
                Engine.say(d.err().ifEmpty { d.s("message").ifEmpty { "Done." } })
                if (d.err().isEmpty() && a.s("after") == "back" && Admin.stack.size > 1) Admin.stack.removeAt(Admin.stack.size - 1)
            } catch (e: ApiError) {
                Engine.say(e.message ?: "Couldn't reach the PC.")
            }
            poke++                       // this screen again straight away
        }
    }
    fun press(a: JSONObject) {
        val scr = a.s("screen")
        when {
            scr.isNotEmpty() -> Admin.stack.add(scr)
            a.s("confirm").isNotEmpty() -> ask = a
            else -> send(a)
        }
    }
    @Composable
    fun Btn(a: JSONObject) {
        WebBtn(a.s("label"), main = a.s("style") == "main", label = a.s("a11y").ifEmpty { null }) { press(a) }
    }
    @Composable
    fun Buttons(arr: JSONArray?) {
        val list = arr.objs()
        if (list.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
            list.forEach { Btn(it) }
        }
    }
    @Composable
    fun Field(f: JSONObject) {
        when (f.s("kind")) {
            "bool" -> {
                val on = f.optBoolean("value", false)
                Row(Modifier.fillMaxWidth().toggleable(value = on, role = Role.Switch) { v -> send(f, v) }
                    .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(f.s("label"), color = EFg, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Switch(checked = on, onCheckedChange = null)
                }
            }
            "choice" -> {
                val cur = f.optJSONArray("options").pairs().firstOrNull { it.first == f.s("value") }?.second ?: f.s("value")
                Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { choose = f }.padding(vertical = 8.dp)
                    .semantics(mergeDescendants = true) { contentDescription = "${f.s("label")}: $cur. Change" }) {
                    Column(Modifier.weight(1f)) {
                        Text(f.s("label"), color = ESub, fontSize = 14.sp)
                        Text(cur, color = EFg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("Change", color = EGreen, fontSize = 15.sp)
                }
            }
            "text" -> {
                var t by remember(f.toString()) { mutableStateOf(f.s("value")) }
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    OutlinedTextField(t, { t = it }, label = { Text(f.s("label")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (f.optBoolean("secret")) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                        keyboardOptions = KeyboardOptions(keyboardType = if (f.optBoolean("number")) androidx.compose.ui.text.input.KeyboardType.Decimal else androidx.compose.ui.text.input.KeyboardType.Text))
                    Box(Modifier.padding(top = 4.dp)) { WebBtn("Save", label = "Save ${f.s("label")}") { send(f, t.trim()) } }
                }
            }
            "checks" -> {
                val cur = f.optJSONArray("value").adminStrs()
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(f.s("label"), color = ESub, fontSize = 14.sp)
                    f.optJSONArray("options").pairs().forEach { (v, l) ->
                        val on = cur.any { it.equals(v, ignoreCase = true) }
                        Row(Modifier.fillMaxWidth().toggleable(value = on, role = Role.Checkbox) { now ->
                            send(f, if (now) cur + v else cur.filter { !it.equals(v, ignoreCase = true) })
                        }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Checkbox(checked = on, onCheckedChange = null)
                            Text(l, color = EFg, fontSize = 16.sp, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
            }
        }
        if (f.s("help").isNotEmpty()) Text(f.s("help"), color = ESub, fontSize = 13.sp)
    }

    Column(Modifier.fillMaxSize().background(EBg).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassButton(Ic.Back, if (Admin.stack.size > 1) "Back" else "Back to the AD Player") {
                if (Admin.stack.size > 1) Admin.stack.removeAt(Admin.stack.size - 1) else Admin.open = false
            }
            Spacer(Modifier.width(12.dp))
            Text(s?.s("title")?.ifEmpty { null } ?: "Admin", color = EFg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { heading() })
        }
        val d = s
        if (d == null) {
            Text(err.ifEmpty { "Loading…" }, color = EFg, fontSize = 17.sp, modifier = Modifier.padding(20.dp))
            return@Column
        }
        if (err.isNotEmpty()) Text(err, color = EWarn, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 16.dp))
        val blocks = d.optJSONArray("blocks").objs()
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            d.optJSONObject("search")?.let { sr ->
                item(key = "search") {
                    var text by remember(target) { mutableStateOf(sr.s("value")) }
                    val go = { Admin.stack[Admin.stack.size - 1] = withParam(withParam(target, sr.s("param"), text.trim()), "limit", "") }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(text, { text = it }, label = { Text(sr.s("label")) }, singleLine = true, modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { go() }))
                        Spacer(Modifier.width(8.dp))
                        WebBtn("Search") { go() }
                    }
                }
            }
            itemsIndexed(blocks) { _, b ->
                when (b.s("t")) {
                    "h" -> Text(b.s("text"), color = EFg, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 10.dp).semantics { heading() })
                    "p" -> {
                        val st = b.s("style")
                        Text(b.s("text"), fontSize = if (st == "mono") 13.sp else 16.sp,
                            fontFamily = if (st == "mono") FontFamily.Monospace else null,
                            color = when (st) { "sub", "mono" -> ESub; "warn" -> EWarn; "bad" -> ERed; "ok" -> EGreen; else -> EFg },
                            fontWeight = if (st == "warn" || st == "bad") FontWeight.SemiBold else null)
                    }
                    "progress" -> LinearProgressIndicator(progress = { b.optDouble("value", 0.0).toFloat() }, color = EGreen, trackColor = ECard,
                        modifier = Modifier.fillMaxWidth().height(6.dp).semantics { contentDescription = b.s("label") })
                    "nav" -> Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ECard).border(1.dp, ELine, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button) { Admin.stack.add(b.s("screen")) }.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(b.s("title"), color = EFg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                if (b.s("sub").isNotEmpty()) Text(b.s("sub"), color = ESub, fontSize = 15.sp)
                            }
                            Text("›", color = ESub, fontSize = 24.sp)
                        }
                    }
                    "item" -> Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ECard).border(1.dp, ELine, RoundedCornerShape(14.dp)).padding(14.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(b.s("title"), color = EFg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            b.optJSONArray("lines").adminStrs().forEach { Text(it, color = ESub, fontSize = 14.sp) }
                            if (b.s("status").isNotEmpty()) Text(b.s("status"), fontSize = 15.sp,
                                color = when (b.s("style")) { "warn" -> EWarn; "bad" -> ERed; "sub" -> ESub; else -> EGreen })
                            b.optJSONArray("fields").objs().forEach { Field(it) }
                            Buttons(b.optJSONArray("actions"))
                        }
                    }
                    "actions" -> Buttons(b.optJSONArray("actions"))
                    "field" -> Field(b)
                    "upload" -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (AdminUpload.busy) {
                            Text(AdminUpload.text + " Keep the app open until it is sent.", color = EFg, fontSize = 16.sp)
                            LinearProgressIndicator(progress = { AdminUpload.part }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Sent" })
                            WebBtn("Stop sending") { AdminUpload.stop() }
                        } else {
                            WebBtn(b.s("label"), main = true) {
                                picking = b
                                try { picker.launch(arrayOf("*/*")) } catch (e: android.content.ActivityNotFoundException) { Engine.say("This device has no way to choose a file. Use the admin page on a computer or a phone.") }
                            }
                            if (AdminUpload.text.isNotEmpty()) Text(AdminUpload.text, color = ESub, fontSize = 15.sp)
                        }
                    }
                    "chips" -> Column {
                        Text(b.s("label"), color = ESub, fontSize = 14.sp)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            b.optJSONArray("options").pairs().forEach { (v, l) ->
                                val on = v == b.s("value")
                                Box(Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) EGreen else ECard).border(1.dp, if (on) EGreen else ELine, RoundedCornerShape(20.dp))
                                    .clickable(role = Role.Tab) { if (!on) Admin.stack[Admin.stack.size - 1] = withParam(withParam(target, b.s("param"), v), "limit", "") }
                                    .semantics { selected = on }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                    Text(l, color = if (on) EInk else EFg, fontSize = 15.sp, fontWeight = if (on) FontWeight.Bold else null)
                                }
                            }
                        }
                    }
                    "more" -> WebBtn(b.s("label")) { Admin.stack[Admin.stack.size - 1] = withParam(target, b.s("param"), b.s("value")) }
                }
            }
        }
    }
    ask?.let { a ->
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(a.s("label")) },
            text = { Text(a.s("confirm")) },
            confirmButton = { TextButton(onClick = { ask = null; send(a) }) { Text("Yes") } },
            dismissButton = { TextButton(onClick = { ask = null }) { Text("No") } },
        )
    }
    choose?.let { f ->
        ChoiceDialog(f.s("label"), f.optJSONArray("options").pairs(), f.s("value"), { v -> send(f, v) }, { choose = null })
    }
}
