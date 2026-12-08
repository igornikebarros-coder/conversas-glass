package com.igor.conversasglass

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class Conversa(
    val key: String, val pkg: String, val nome: String, val remetente: String?,
    val texto: String, val pendentes: Int, val hora: Long, val avatar: String?,
    val grupo: Boolean, val ativa: Boolean, val tel: String?,
)

object Store {
    const val RECENTE = "__recente__"
    val conversas = MutableStateFlow<List<Conversa>>(emptyList())
    val tema = MutableStateFlow("preto")
    val excluidos = MutableStateFlow<Set<String>>(emptySet())
    /** v1.0.1: true = todos os apps; false = só [appsSel]. */
    val appsTodos = MutableStateFlow(true)
    val appsSel = MutableStateFlow<Set<String>>(emptySet())
    /** v1.0.1: true = só os contatos/conversas de [contatosSel]. */
    val contatosSoSel = MutableStateFlow(false)
    val contatosSel = MutableStateFlow<List<FiltroContato>>(emptyList())
    /** Incrementa quando um filtro muda (para a UI recompor). */
    val revisao = MutableStateFlow(0)

    val mensagensConhecidos = listOf(
        "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "org.telegram.messenger.web",
        "com.instagram.android", "com.facebook.orca", "com.facebook.mlite", "com.samsung.android.messaging",
        "com.google.android.apps.messaging", "org.thoughtcrime.securesms", "com.discord",
    )
    private val intents = ConcurrentHashMap<String, PendingIntent>()
    private var carregado = false

    private fun arq(ctx: Context) = File(ctx.filesDir, "conversas.json")
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    @Synchronized fun init(ctx: Context) {
        if (carregado) return
        carregado = true
        val p = prefs(ctx)
        tema.value = p.getString("tema", "preto")!!
        excluidos.value = p.getStringSet("excluidos", emptySet())!!.toSet()
        // Apps: sem configuração salva = todos (comportamento da v1.0.0). A tela de Apps marca os de mensagens.
        appsTodos.value = p.getBoolean("apps_todos", true)
        appsSel.value = p.getStringSet("apps_sel", emptySet())!!.toSet()
        contatosSoSel.value = p.getBoolean("contatos_so_sel", false)
        contatosSel.value = runCatching {
            val a = JSONArray(p.getString("contatos_sel", "[]"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i); val t = o.optJSONArray("tels")
                FiltroContato(o.getString("chave"), o.optString("nome"),
                    if (t == null) emptyList() else (0 until t.length()).map { t.getString(it) },
                    o.optString("conv").ifEmpty { null })
            }
        }.getOrDefault(emptyList())
        runCatching {
            val a = JSONArray(arq(ctx).readText())
            conversas.value = (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Conversa(o.getString("key"), o.getString("pkg"), o.getString("nome"), o.optString("rem").ifEmpty { null },
                    o.getString("texto"), o.getInt("pend"), o.getLong("hora"), o.optString("av").ifEmpty { null },
                    o.optBoolean("grupo"), o.optBoolean("ativa"), o.optString("tel").ifEmpty { null })
            }
        }
    }

    @Synchronized private fun salvar(ctx: Context, lista: List<Conversa>) {
        conversas.value = lista.sortedByDescending { it.hora }
        val a = JSONArray()
        conversas.value.forEach { c ->
            a.put(JSONObject().put("key", c.key).put("pkg", c.pkg).put("nome", c.nome).put("rem", c.remetente ?: "")
                .put("texto", c.texto).put("pend", c.pendentes).put("hora", c.hora).put("av", c.avatar ?: "")
                .put("grupo", c.grupo).put("ativa", c.ativa).put("tel", c.tel ?: ""))
        }
        val f = arq(ctx); val tmp = File(f.path + ".tmp"); tmp.writeText(a.toString()); tmp.renameTo(f)
        Widgets.atualizarTodos(ctx)
    }

    fun get(key: String) = conversas.value.firstOrNull { it.key == key }

    @Synchronized fun upsert(ctx: Context, c: Conversa, pi: PendingIntent?) {
        init(ctx)
        if (pi != null) intents[c.key] = pi
        salvar(ctx, conversas.value.filter { it.key != c.key } + c)
    }

    @Synchronized fun zerar(ctx: Context, key: String) {
        init(ctx)
        val c = get(key) ?: return
        if (c.pendentes == 0 && !c.ativa) return
        intents.remove(key)
        salvar(ctx, conversas.value.map { if (it.key == key) it.copy(pendentes = 0, ativa = false) else it })
    }

    /** Ao reconectar: zera as conversas cuja notificação não existe mais. */
    @Synchronized fun reconciliar(ctx: Context, ativas: Set<String>) {
        init(ctx)
        if (conversas.value.none { it.ativa && it.key !in ativas }) return
        salvar(ctx, conversas.value.map { if (it.ativa && it.key !in ativas) it.copy(pendentes = 0, ativa = false) else it })
    }

    @Synchronized fun remover(ctx: Context, key: String) {
        get(key)?.avatar?.let { File(it).delete() }
        intents.remove(key)
        salvar(ctx, conversas.value.filter { it.key != key })
    }

    @Synchronized fun limparTudo(ctx: Context) {
        File(ctx.filesDir, "avatars").deleteRecursively(); intents.clear(); salvar(ctx, emptyList())
    }

    fun setTema(ctx: Context, id: String) { tema.value = id; prefs(ctx).edit().putString("tema", id).apply(); Widgets.atualizarTodos(ctx) }
    fun setIncluido(ctx: Context, pkg: String, incluir: Boolean) {
        val s = excluidos.value.toMutableSet().apply { if (incluir) remove(pkg) else add(pkg) }
        excluidos.value = s; prefs(ctx).edit().putStringSet("excluidos", s).apply(); Widgets.atualizarTodos(ctx)
    }

    fun appPermitido(pkg: String) = pkg !in excluidos.value && (appsTodos.value || pkg in appsSel.value)

    fun visiveis(ctx: Context): List<Conversa> {
        init(ctx)
        val f = contatosSel.value
        return conversas.value.filter { appPermitido(it.pkg) && (!contatosSoSel.value || Contatos.casaFiltro(it, f)) }
    }

    private fun mudou() { revisao.value++ }

    fun setAppsTodos(ctx: Context, todos: Boolean) {
        appsTodos.value = todos; prefs(ctx).edit().putBoolean("apps_todos", todos).apply(); mudou(); Widgets.atualizarTodos(ctx)
    }
    fun setAppSel(ctx: Context, pkg: String, sel: Boolean) {
        // Ao sair de "todos", começa com os apps de mensagens instalados + os que já mandaram mensagem.
        val s = if (appsTodos.value) appsIniciais(ctx) else appsSel.value.toMutableSet()
        if (sel) s += pkg else s -= pkg
        appsTodos.value = false; appsSel.value = s
        prefs(ctx).edit().putBoolean("apps_todos", false).putStringSet("apps_sel", s).apply(); mudou(); Widgets.atualizarTodos(ctx)
    }
    fun appsIniciais(ctx: Context): MutableSet<String> {
        val inst = appsInstalados(ctx).map { it.first }.toSet()
        return (mensagensConhecidos.filter { it in inst } + conversas.value.map { it.pkg }).toMutableSet()
    }
    fun appSelecionado(ctx: Context, pkg: String) = if (appsTodos.value) pkg in appsIniciais(ctx) else pkg in appsSel.value

    /** Apps com ícone na tela inicial (o <queries> do manifest libera a lista no Android 11+). */
    fun appsInstalados(ctx: Context): List<Pair<String, String>> {
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(i, 0).map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != ctx.packageName }.distinctBy { it.first }
    }

    fun setContatosSoSel(ctx: Context, so: Boolean) {
        contatosSoSel.value = so; prefs(ctx).edit().putBoolean("contatos_so_sel", so).apply(); mudou(); Widgets.atualizarTodos(ctx)
    }
    private fun salvarContatos(ctx: Context) {
        val a = JSONArray()
        contatosSel.value.forEach { f ->
            a.put(JSONObject().put("chave", f.chave).put("nome", f.nome).put("tels", JSONArray(f.tels)).put("conv", f.convKey ?: ""))
        }
        prefs(ctx).edit().putString("contatos_sel", a.toString()).apply(); mudou(); Widgets.atualizarTodos(ctx)
    }
    fun setContatoSel(ctx: Context, f: FiltroContato, sel: Boolean) {
        contatosSel.value = contatosSel.value.filter { it.chave != f.chave } + (if (sel) listOf(f) else emptyList())
        if (sel) contatosSoSel.value = true
        prefs(ctx).edit().putBoolean("contatos_so_sel", contatosSoSel.value).apply()
        salvarContatos(ctx)
    }

    const val PREFIXO_CONTATO = "contato:"
    private fun arqContatosWidget(ctx: Context) = File(ctx.filesDir, "widget_contatos.json")
    @Synchronized fun setWidgetContato(ctx: Context, id: Int, c: Contato) {
        val o = runCatching { JSONObject(arqContatosWidget(ctx).readText()) }.getOrDefault(JSONObject())
        var foto = ""
        Contatos.foto(ctx, c)?.let { b ->
            val dir = File(ctx.filesDir, "contatos").apply { mkdirs() }
            val f = File(dir, "${c.id}.png")
            runCatching { f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
            foto = f.path
        }
        o.put("w_$id", JSONObject().put("nome", c.nome).put("tels", JSONArray(c.tels)).put("foto", foto))
        arqContatosWidget(ctx).writeText(o.toString())
    }
    data class ContatoWidget(val nome: String, val tels: List<String>, val foto: String?)
    fun widgetContato(ctx: Context, id: Int): ContatoWidget? = runCatching {
        val o = JSONObject(arqContatosWidget(ctx).readText()).getJSONObject("w_$id"); val t = o.optJSONArray("tels")
        ContatoWidget(o.getString("nome"), if (t == null) emptyList() else (0 until t.length()).map { t.getString(it) },
            o.optString("foto").ifEmpty { null })
    }.getOrNull()

    fun widgetAlvo(ctx: Context, id: Int): String = prefs(ctx).getString("w_$id", RECENTE)!!
    fun setWidgetAlvo(ctx: Context, id: Int, key: String) = prefs(ctx).edit().putString("w_$id", key).apply()
    fun conversaDoWidget(ctx: Context, id: Int): Conversa? {
        val alvo = widgetAlvo(ctx, id)
        val v = visiveis(ctx)
        if (alvo.startsWith(PREFIXO_CONTATO)) {
            val k = widgetContato(ctx, id) ?: return null
            val f = listOf(FiltroContato(alvo, k.nome, k.tels, null))
            val real = v.firstOrNull { !it.grupo && Contatos.casaFiltro(it, f) }
            if (real != null) return if (real.avatar == null && k.foto != null) real.copy(avatar = k.foto) else real
            return Conversa(alvo, "", k.nome, null, "Nenhuma mensagem ainda", 0, 0L, k.foto, false, false, k.tels.firstOrNull()?.let { "tel:$it" })
        }
        return if (alvo == RECENTE) v.firstOrNull() else get(alvo)
    }

    fun vazioTexto(ctx: Context): String = when {
        contatosSoSel.value -> "Nenhuma mensagem dos contatos escolhidos ainda"
        !appsTodos.value -> "Aguardando mensagens dos apps escolhidos"
        else -> "Nenhuma conversa ainda"
    }

    /** Abre a conversa: usa o contentIntent da notificação; senão, abre o app. */
    fun abrir(ctx: Context, key: String) { abrirDireto(ctx, get(key), key) }

    private fun abrirDireto(ctx: Context, c: Conversa?, key: String = c?.key ?: "") {
        val pi = intents[key]
        if (pi != null) {
            try {
                val opts = ActivityOptions.makeBasic()
                if (Build.VERSION.SDK_INT >= 34) {
                    @Suppress("DEPRECATION")
                    opts.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                }
                pi.send(ctx, 0, null, null, null, null, opts.toBundle())
                return
            } catch (_: Exception) { intents.remove(key) }
        }
        val pkg = c?.pkg?.ifEmpty { null }
        if (pkg == null) { // contato da agenda ainda sem conversa: abre o WhatsApp com o número, ou o SMS
            val tel = c?.tel ?: return
            val wa = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${Contatos.digitos(tel)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { ctx.startActivity(wa) }.onFailure {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$tel")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            return
        }
        ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
            ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Conversa real de um contato da agenda escolhido num widget (ou conversa sintética, para abrir/ligar). */
    private fun resolverContato(ctx: Context, key: String, wid: Int): Conversa? {
        val k = widgetContato(ctx, wid) ?: return null
        val f = listOf(FiltroContato(key, k.nome, k.tels, null))
        return conversas.value.filter { !it.grupo && Contatos.casaFiltro(it, f) }.maxByOrNull { it.hora }
            ?: Conversa(key, "", k.nome, null, "", 0, 0L, k.foto, false, false, k.tels.firstOrNull()?.let { "tel:" + it })
    }

    fun abrirWidget(ctx: Context, key: String, wid: Int) {
        if (key.startsWith(PREFIXO_CONTATO) && get(key) == null) {
            val c = resolverContato(ctx, key, wid) ?: return
            if (get(c.key) != null) abrir(ctx, c.key) else abrirDireto(ctx, c)
        } else abrir(ctx, key)
    }

    fun ligar(ctx: Context, key: String, wid: Int = -1) {
        if (key.startsWith(PREFIXO_CONTATO) && get(key) == null) {
            val c = resolverContato(ctx, key, wid)
            val tel = c?.tel?.let { if (it.startsWith("tel:")) it else "tel:$it" }
            if (tel != null) ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse(tel)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            else c?.let { abrirDireto(ctx, it) }
            return
        }
        val tel = get(key)?.tel
        if (tel != null) {
            ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse(tel)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else abrir(ctx, key)
    }

    // ---------- utilidades ----------
    fun appNome(ctx: Context, pkg: String): String = runCatching {
        ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private val iconCache = ConcurrentHashMap<String, Bitmap>()
    fun appIcone(ctx: Context, pkg: String): Bitmap? = iconCache[pkg] ?: runCatching {
        val d: Drawable = ctx.packageManager.getApplicationIcon(pkg)
        d.toBitmap(64, 64).also { iconCache[pkg] = it }
    }.getOrNull()

    fun avatarRedondo(ctx: Context, c: Conversa?, tam: Int = 120): Bitmap =
        redondo(c?.avatar?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }, c?.nome ?: "?", tam)

    fun redondo(src: Bitmap?, nome: String, tam: Int = 120): Bitmap {
        val out = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (src != null) {
            cv.drawCircle(tam / 2f, tam / 2f, tam / 2f, p)
            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            cv.drawBitmap(Bitmap.createScaledBitmap(src, tam, tam, true), 0f, 0f, p)
        } else {
            val hue = ((nome.hashCode() and 0x7fffffff) % 360).toFloat()
            p.color = Color.HSVToColor(floatArrayOf(hue, 0.45f, 0.80f))
            cv.drawCircle(tam / 2f, tam / 2f, tam / 2f, p)
            p.color = Color.WHITE; p.textSize = tam * 0.45f; p.textAlign = Paint.Align.CENTER; p.isFakeBoldText = true
            cv.drawText(nome.trim().take(1).uppercase(), tam / 2f, tam / 2f - (p.descent() + p.ascent()) / 2, p)
        }
        return out
    }

    fun hora(t: Long): String {
        val agora = Calendar.getInstance(); val c = Calendar.getInstance().apply { timeInMillis = t }
        val mesmoDia = agora.get(Calendar.YEAR) == c.get(Calendar.YEAR) && agora.get(Calendar.DAY_OF_YEAR) == c.get(Calendar.DAY_OF_YEAR)
        if (mesmoDia) return SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(t)
        agora.add(Calendar.DAY_OF_YEAR, -1)
        if (agora.get(Calendar.YEAR) == c.get(Calendar.YEAR) && agora.get(Calendar.DAY_OF_YEAR) == c.get(Calendar.DAY_OF_YEAR)) return "ontem"
        return SimpleDateFormat("dd/MM", Locale("pt", "BR")).format(t)
    }

    fun linha(c: Conversa) = if (c.grupo && !c.remetente.isNullOrBlank()) "${c.remetente}: ${c.texto}" else c.texto
}
