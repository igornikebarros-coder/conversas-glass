package com.igor.conversasglass

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.toBitmap
import java.io.File

/** Captura notificações de conversa de qualquer app de mensagens. */
class Ouvinte : NotificationListenerService() {

    override fun onListenerConnected() {
        Store.init(this)
        val ativas = mutableSetOf<String>()
        runCatching { activeNotifications }.getOrNull()?.forEach { sbn -> tratar(sbn)?.let { ativas += it } }
        Store.reconciliar(this, ativas)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) { runCatching { tratar(sbn) } }

    override fun onNotificationRemoved(sbn: StatusBarNotification, rankingMap: RankingMap?, reason: Int) {
        runCatching { if (valida(sbn)) chave(sbn)?.let { Store.zerar(this, it) } }
    }

    private fun valida(sbn: StatusBarNotification): Boolean {
        val n = sbn.notification
        if (sbn.packageName == packageName) return false
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return false
        if (sbn.isOngoing) return false
        val estilo = n.extras.getString(Notification.EXTRA_TEMPLATE)
        return estilo == Notification.MessagingStyle::class.java.name || n.category == Notification.CATEGORY_MESSAGE || n.shortcutId != null
    }

    private fun titulo(n: Notification): String? {
        val ex = n.extras
        val t = ex.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE) ?: ex.getCharSequence(Notification.EXTRA_TITLE)
        return t?.toString()?.replace(Regex("""\s*\(\d+ (mensage(m|ns)|messages?)\)$"""), "")?.trim()?.ifEmpty { null }
    }

    private fun chave(sbn: StatusBarNotification): String? {
        val n = sbn.notification
        val id = n.shortcutId ?: titulo(n) ?: return null
        return "${sbn.packageName}|$id"
    }

    /** Retorna a chave da conversa, se for uma notificação de mensagem. */
    private fun tratar(sbn: StatusBarNotification): String? {
        if (!valida(sbn)) return null
        Store.init(this)
        if (!Store.appPermitido(sbn.packageName)) return null
        val n = sbn.notification
        val key = chave(sbn) ?: return null
        val ex = n.extras
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        val msgs = style?.messages.orEmpty().filter { !it.text.isNullOrBlank() }
        val anterior = Store.get(key)
        val nome: String; val texto: String; var remetente: String? = null; var tel: String? = null
        val grupo: Boolean; var cont: Int; var hora = sbn.postTime
        var iconePessoa: Icon? = null
        if (msgs.isNotEmpty()) {
            val ult = msgs.last()
            val eu = style!!.user.name?.toString()
            val deOutros = msgs.filter { it.person != null && it.person?.name?.toString() != eu }
            grupo = style.isGroupConversation || ex.getBoolean(Notification.EXTRA_IS_GROUP_CONVERSATION) ||
                (style.conversationTitle != null && deOutros.mapNotNull { it.person?.name?.toString() }.distinct().size > 1)
            remetente = ult.person?.name?.toString()
            nome = titulo(n)?.takeIf { grupo || style.conversationTitle != null } ?: remetente ?: titulo(n) ?: return null
            texto = ult.text.toString()
            if (ult.timestamp > 0) hora = ult.timestamp
            cont = maxOf(if (deOutros.isEmpty()) msgs.size else deOutros.size, n.number)
            val pOutro = deOutros.lastOrNull()?.person
            tel = pOutro?.uri?.takeIf { it.startsWith("tel:") }
            if (!grupo) iconePessoa = runCatching { pOutro?.icon?.toIcon(this) }.getOrNull()
        } else {
            grupo = false
            nome = titulo(n) ?: return null
            texto = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: return null
            cont = when {
                anterior != null && anterior.ativa && anterior.texto != texto -> anterior.pendentes + 1
                anterior != null && anterior.ativa -> anterior.pendentes
                else -> maxOf(1, n.number)
            }
            @Suppress("DEPRECATION")
            val pessoas = ex.getParcelableArrayList<android.app.Person>(Notification.EXTRA_PEOPLE_LIST)
            tel = pessoas?.firstNotNullOfOrNull { it.uri?.takeIf { u -> u.startsWith("tel:") } }
        }
        if (texto.isBlank()) return null
        tel = tel ?: anterior?.tel
        val av = salvarAvatar(key, iconePessoa ?: n.getLargeIcon()) ?: anterior?.avatar
        Store.upsert(this, Conversa(key, sbn.packageName, nome, remetente, texto, cont, hora, av, grupo, true, tel), n.contentIntent)
        return key
    }

    private fun salvarAvatar(key: String, icon: Icon?): String? {
        icon ?: return null
        return runCatching {
            val bmp = icon.loadDrawable(this)!!.toBitmap(128, 128)
            val dir = File(filesDir, "avatars").apply { mkdirs() }
            val f = File(dir, "${key.hashCode().toUInt()}.png")
            f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            f.path
        }.getOrNull()
    }
}
