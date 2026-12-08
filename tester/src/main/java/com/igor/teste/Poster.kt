package com.igor.teste

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.graphics.drawable.IconCompat

/** Ferramenta de teste: posta notificações MessagingStyle falsas.
 *  am broadcast -n com.igor.teste/.Poster -a com.igor.teste.POST --ei id 1 --es chat "Ana" --es msgs "Ana:Oi|Ana:Tudo bem?" [--es tel +5511999999999] [--ez group true]
 */
class Poster : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val id = i.getIntExtra("id", 1)
        if (i.action == "com.igor.teste.CANCEL") { nm.cancel(id); return }
        nm.createNotificationChannel(NotificationChannel("msg", "Mensagens", NotificationManager.IMPORTANCE_HIGH))
        val chat = i.getStringExtra("chat") ?: "Contato"
        val group = i.getBooleanExtra("group", false)
        val tel = i.getStringExtra("tel")
        val me = Person.Builder().setName("Eu").build()
        val style = NotificationCompat.MessagingStyle(me)
        if (group) style.setConversationTitle(chat).setGroupConversation(true)
        var t = System.currentTimeMillis() - 60000
        val people = HashMap<String, Person>()
        (i.getStringExtra("msgs") ?: "Contato:Oi").split("|").forEach { m ->
            val who = m.substringBefore(":"); val txt = m.substringAfter(":")
            val p = people.getOrPut(who) {
                Person.Builder().setName(who).setKey(who).setIcon(IconCompat.createWithBitmap(avatar(who)))
                    .apply { if (tel != null && !group) setUri("tel:$tel") }.build()
            }
            style.addMessage(txt, t, p); t += 5000
        }
        val pi = PendingIntent.getBroadcast(ctx, id, Intent("noop").setPackage(ctx.packageName), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, "msg")
            .setSmallIcon(android.R.drawable.sym_action_chat)
            .setStyle(style).setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(pi).setAutoCancel(true)
            .setGroup("msgs").build()
        nm.notify(id, n)
        // resumo do grupo (deve ser ignorado pelo app)
        nm.notify(999, NotificationCompat.Builder(ctx, "msg").setSmallIcon(android.R.drawable.sym_action_chat)
            .setContentTitle("Zap Teste").setContentText("Novas mensagens").setGroup("msgs").setGroupSummary(true).build())
    }

    private fun avatar(name: String): Bitmap {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val hue = (name.hashCode() and 0xffff) % 360
        c.drawColor(Color.HSVToColor(floatArrayOf(hue.toFloat(), 0.55f, 0.85f)))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 52f; textAlign = Paint.Align.CENTER; isFakeBoldText = true }
        c.drawText(name.take(1).uppercase(), 48f, 66f, p)
        return b
    }
}
