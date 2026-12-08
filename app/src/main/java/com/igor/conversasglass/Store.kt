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

    fun visiveis(ctx: Context): List<Conversa> { init(ctx); return conversas.value.filter { it.pkg !in excluidos.value } }

    fun widgetAlvo(ctx: Context, id: Int): String = prefs(ctx).getString("w_$id", RECENTE)!!
    fun setWidgetAlvo(ctx: Context, id: Int, key: String) = prefs(ctx).edit().putString("w_$id", key).apply()
    fun conversaDoWidget(ctx: Context, id: Int): Conversa? {
        val alvo = widgetAlvo(ctx, id)
        val v = visiveis(ctx)
        return if (alvo == RECENTE) v.firstOrNull() else get(alvo)
    }

    /** Abre a conversa: usa o contentIntent da notificação; senão, abre o app. */
    fun abrir(ctx: Context, key: String) {
        val c = get(key)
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
        val pkg = c?.pkg ?: return
        ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
            ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun ligar(ctx: Context, key: String) {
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

    fun avatarRedondo(ctx: Context, c: Conversa?, tam: Int = 120): Bitmap {
        val src = c?.avatar?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
        val out = Bitmap.createBitmap(tam, tam, Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (src != null) {
            cv.drawCircle(tam / 2f, tam / 2f, tam / 2f, p)
            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            cv.drawBitmap(Bitmap.createScaledBitmap(src, tam, tam, true), 0f, 0f, p)
        } else {
            val nome = c?.nome ?: "?"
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
