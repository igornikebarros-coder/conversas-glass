package com.igor.conversasglass

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import java.text.Normalizer

/** Contato da agenda do celular. */
data class Contato(val id: Long, val nome: String, val foto: String?, val tels: List<String>) {
    val chave get() = "c$id"
}

object Contatos {
    fun temPermissao(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    @Volatile private var cache: List<Contato>? = null
    @Volatile private var cacheOk = false

    fun invalidar() { cache = null }

    fun listar(ctx: Context): List<Contato> {
        cache?.let { return it }
        if (!temPermissao(ctx)) return emptyList()
        val tels = HashMap<Long, MutableList<String>>()
        runCatching {
            ctx.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.CONTACT_ID, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0); val n = c.getString(1) ?: continue
                    val l = tels.getOrPut(id) { mutableListOf() }
                    if (n !in l) l += n
                }
            }
        }
        val out = ArrayList<Contato>()
        runCatching {
            ctx.contentResolver.query(ContactsContract.Contacts.CONTENT_URI,
                arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY, ContactsContract.Contacts.PHOTO_THUMBNAIL_URI),
                "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} IS NOT NULL", null,
                "${ContactsContract.Contacts.DISPLAY_NAME_PRIMARY} COLLATE NOCASE ASC")?.use { c ->
                while (c.moveToNext()) {
                    out += Contato(c.getLong(0), c.getString(1), c.getString(2), tels[c.getLong(0)].orEmpty())
                }
            }
        }
        cache = out.distinctBy { it.id }
        cacheOk = true
        return cache!!
    }

    fun porChave(ctx: Context, chave: String): Contato? = listar(ctx).firstOrNull { it.chave == chave }

    fun foto(ctx: Context, c: Contato, tam: Int = 128): Bitmap? {
        val uri = c.foto ?: return null
        return runCatching {
            ctx.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }
        }.getOrNull()
    }

    /** Minúsculas, sem acento, só letras/números e espaços simples. */
    fun normalizar(s: String): String {
        val n = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
        return n.replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
    }

    fun digitos(s: String?) = s?.filter { it.isDigit() } ?: ""

    fun mesmoNumero(a: String?, b: String?): Boolean {
        val x = digitos(a); val y = digitos(b)
        if (x.length < 8 || y.length < 8) return false
        return x.takeLast(8) == y.takeLast(8)
    }

    fun casa(conv: Conversa, k: Contato): Boolean {
        if (conv.tel != null && k.tels.any { mesmoNumero(it, conv.tel) }) return true
        val n = normalizar(conv.nome)
        val kn = normalizar(k.nome)
        if (n.isEmpty() || kn.isEmpty()) return false
        if (n == kn) return true
        // "Ana" x "Ana Souza" (só em conversas individuais)
        if (!conv.grupo && !n.any { it.isDigit() }) {
            val a = n.split(" "); val b = kn.split(" ")
            if ((a.size >= 2 || b.size >= 2) && (kn.startsWith("$n ") || n.startsWith("$kn "))) return true
        }
        return false
    }

    fun casaFiltro(conv: Conversa, filtros: List<FiltroContato>): Boolean = filtros.any { f ->
        if (f.convKey != null && f.convKey == conv.key) return@any true
        if (conv.tel != null && f.tels.any { mesmoNumero(it, conv.tel) }) return@any true
        if (f.nome.isNotBlank()) {
            val n = normalizar(conv.nome); val kn = normalizar(f.nome)
            if (n == kn) return@any true
            if (!conv.grupo && !n.any { it.isDigit() } && kn.isNotEmpty() &&
                (kn.startsWith("$n ") || n.startsWith("$kn "))) return@any true
        }
        false
    }
}

/** Contato/conversa escolhida no filtro (funciona mesmo sem permissão de contatos depois). */
data class FiltroContato(val chave: String, val nome: String, val tels: List<String>, val convKey: String?)
