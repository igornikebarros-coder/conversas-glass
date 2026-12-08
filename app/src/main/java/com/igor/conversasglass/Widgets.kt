package com.igor.conversasglass

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews

object Widgets {
    fun atualizarTodos(ctx: Context) {
        val m = AppWidgetManager.getInstance(ctx)
        fun ids(c: Class<*>) = m.getAppWidgetIds(ComponentName(ctx, c))
        runCatching {
            ids(WidgetContato::class.java).forEach { m.updateAppWidget(it, contato(ctx, it)) }
            ids(WidgetLista::class.java).forEach { m.updateAppWidget(it, lista(ctx, it)) }
            ids(WidgetCarrossel::class.java).forEach { m.updateAppWidget(it, carrossel(ctx, it)) }
        }.onFailure { android.util.Log.e("ConversasGlass", "widget", it) }
    }

    private fun piAbrir(ctx: Context, wid: Int, acao: String, key: String?): PendingIntent {
        val i = Intent(ctx, AbrirActivity::class.java).setAction(acao)
            .setData(Uri.parse("conversas://w/$wid/$acao")).putExtra("key", key).putExtra("wid", wid)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return PendingIntent.getActivity(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun piApp(ctx: Context) = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)

    private fun piModelo(ctx: Context, wid: Int): PendingIntent {
        val i = Intent(ctx, AbrirActivity::class.java).setData(Uri.parse("conversas://t/$wid"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        return PendingIntent.getActivity(ctx, 2, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
    }

    /** Preenche o cartão de um contato (layout w_contato). */
    private fun preencher(ctx: Context, rv: RemoteViews, c: Conversa?, t: Tema) {
        rv.setImageViewResource(R.id.fundo, WRes.bg(t.id))
        rv.setInt(R.id.btnLigar, "setBackgroundResource", WRes.btn(t.id))
        rv.setInt(R.id.btnMsg, "setBackgroundResource", WRes.btn(t.id))
        rv.setInt(R.id.interno, "setBackgroundResource", WRes.interno(t.id))
        rv.setInt(R.id.badge, "setBackgroundResource", WRes.badge(t.id))
        rv.setInt(R.id.icLigar, "setColorFilter", t.texto.toInt())
        rv.setInt(R.id.icMsg, "setColorFilter", t.texto.toInt())
        rv.setTextColor(R.id.nome, t.texto.toInt())
        rv.setTextColor(R.id.texto, t.texto.toInt())
        rv.setTextColor(R.id.hora, t.sub.toInt())
        rv.setTextColor(R.id.badge, t.badgeTexto.toInt())
        rv.setImageViewBitmap(R.id.avatar, Store.avatarRedondo(ctx, c))
        if (c == null) {
            rv.setTextViewText(R.id.nome, "")
            rv.setTextViewText(R.id.texto, "Nenhuma mensagem ainda")
            rv.setTextViewText(R.id.hora, "")
            rv.setViewVisibility(R.id.badge, View.GONE)
            rv.setViewVisibility(R.id.appIcone, View.GONE)
            return
        }
        rv.setTextViewText(R.id.nome, c.nome)
        rv.setTextViewText(R.id.texto, Store.linha(c))
        rv.setTextViewText(R.id.hora, if (c.hora > 0) Store.hora(c.hora) else "")
        rv.setViewVisibility(R.id.badge, if (c.pendentes > 0) View.VISIBLE else View.GONE)
        rv.setTextViewText(R.id.badge, "+${c.pendentes}")
        val ic = Store.appIcone(ctx, c.pkg)
        rv.setViewVisibility(R.id.appIcone, if (ic != null) View.VISIBLE else View.GONE)
        ic?.let { rv.setImageViewBitmap(R.id.appIcone, it) }
    }

    fun contato(ctx: Context, wid: Int): RemoteViews {
        Store.init(ctx)
        val t = Temas.porId(Store.tema.value)
        val c = Store.conversaDoWidget(ctx, wid)
        fun montar(comNome: Boolean): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.w_contato)
            preencher(ctx, rv, c, t)
            if (!comNome) rv.setViewVisibility(R.id.nome, View.INVISIBLE)
            if (c == null) {
                rv.setOnClickPendingIntent(R.id.raiz, piApp(ctx))
            } else {
                rv.setOnClickPendingIntent(R.id.raiz, piAbrir(ctx, wid, "abrir", c.key))
                rv.setOnClickPendingIntent(R.id.btnMsg, piAbrir(ctx, wid, "abrir", c.key))
                rv.setOnClickPendingIntent(R.id.btnLigar, piAbrir(ctx, wid, "ligar", c.key))
            }
            return rv
        }
        // Responsivo: no tamanho 2x2 fica igual à referência (só foto); mais largo mostra também o nome.
        return RemoteViews(mapOf(SizeF(100f, 90f) to montar(false), SizeF(215f, 90f) to montar(true)))
    }

    fun lista(ctx: Context, wid: Int): RemoteViews {
        Store.init(ctx)
        val t = Temas.porId(Store.tema.value)
        val v = Store.visiveis(ctx).take(15)
        val rv = RemoteViews(ctx.packageName, R.layout.w_lista)
        rv.setImageViewResource(R.id.fundo, WRes.bg(t.id))
        rv.setTextColor(R.id.titulo, t.texto.toInt())
        rv.setTextColor(R.id.vazio, t.sub.toInt())
        val total = v.sumOf { it.pendentes }
        rv.setTextViewText(R.id.total, if (total > 0) "$total" else "")
        rv.setViewVisibility(R.id.total, if (total > 0) View.VISIBLE else View.GONE)
        rv.setInt(R.id.total, "setBackgroundResource", WRes.badge(t.id))
        rv.setTextColor(R.id.total, t.badgeTexto.toInt())
        rv.setOnClickPendingIntent(R.id.cabecalho, piApp(ctx))
        val b = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(1)
        v.forEach { c ->
            val it = RemoteViews(ctx.packageName, R.layout.w_lista_item)
            it.setInt(R.id.item, "setBackgroundResource", WRes.interno(t.id))
            it.setImageViewBitmap(R.id.avatar, Store.avatarRedondo(ctx, c, 96))
            Store.appIcone(ctx, c.pkg)?.let { b2 -> it.setImageViewBitmap(R.id.appIcone, b2) }
            it.setTextViewText(R.id.nome, c.nome); it.setTextColor(R.id.nome, t.texto.toInt())
            it.setTextViewText(R.id.hora, if (c.hora > 0) Store.hora(c.hora) else ""); it.setTextColor(R.id.hora, t.sub.toInt())
            it.setTextViewText(R.id.texto, Store.linha(c)); it.setTextColor(R.id.texto, t.sub.toInt())
            it.setViewVisibility(R.id.badge, if (c.pendentes > 0) View.VISIBLE else View.GONE)
            it.setTextViewText(R.id.badge, "${c.pendentes}")
            it.setInt(R.id.badge, "setBackgroundResource", WRes.badge(t.id)); it.setTextColor(R.id.badge, t.badgeTexto.toInt())
            it.setOnClickFillInIntent(R.id.item, Intent().putExtra("key", c.key).putExtra("acao", "abrir"))
            b.addItem(c.key.hashCode().toLong(), it)
        }
        rv.setRemoteAdapter(R.id.lista, b.build())
        rv.setEmptyView(R.id.lista, R.id.vazio)
        rv.setTextViewText(R.id.vazio, Store.vazioTexto(ctx) + ". Toque aqui para abrir o app.")
        rv.setPendingIntentTemplate(R.id.lista, piModelo(ctx, wid))
        return rv
    }

    fun carrossel(ctx: Context, wid: Int): RemoteViews {
        Store.init(ctx)
        val t = Temas.porId(Store.tema.value)
        val v = Store.visiveis(ctx).take(10)
        val rv = RemoteViews(ctx.packageName, R.layout.w_carrossel)
        rv.setInt(R.id.vazio, "setBackgroundResource", WRes.bg(t.id))
        rv.setTextColor(R.id.vazio, t.sub.toInt())
        rv.setOnClickPendingIntent(R.id.vazio, piApp(ctx))
        rv.setTextViewText(R.id.vazio, Store.vazioTexto(ctx))
        val b = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(1)
        v.forEach { c ->
            val it = RemoteViews(ctx.packageName, R.layout.w_pilha_item)
            it.setImageViewResource(R.id.fundo, WRes.bg(t.id))
            it.setImageViewBitmap(R.id.avatar, Store.avatarRedondo(ctx, c, 96))
            it.setTextViewText(R.id.nome, c.nome); it.setTextColor(R.id.nome, t.texto.toInt())
            it.setTextViewText(R.id.texto, Store.linha(c)); it.setTextColor(R.id.texto, t.texto.toInt())
            it.setTextViewText(R.id.hora, if (c.hora > 0) Store.hora(c.hora) else ""); it.setTextColor(R.id.hora, t.sub.toInt())
            Store.appIcone(ctx, c.pkg)?.let { b2 -> it.setImageViewBitmap(R.id.appIcone, b2) }
            it.setViewVisibility(R.id.badge, if (c.pendentes > 0) View.VISIBLE else View.GONE)
            it.setTextViewText(R.id.badge, "+${c.pendentes}")
            it.setInt(R.id.badge, "setBackgroundResource", WRes.badge(t.id)); it.setTextColor(R.id.badge, t.badgeTexto.toInt())
            it.setOnClickFillInIntent(R.id.raiz, Intent().putExtra("key", c.key).putExtra("acao", "abrir"))
            b.addItem(c.key.hashCode().toLong(), it)
        }
        rv.setRemoteAdapter(R.id.pilha, b.build())
        rv.setEmptyView(R.id.pilha, R.id.vazio)
        rv.setPendingIntentTemplate(R.id.pilha, piModelo(ctx, wid))
        return rv
    }
}

open class BaseWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) = Widgets.atualizarTodos(ctx)
    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: android.os.Bundle) = Widgets.atualizarTodos(ctx)
}
class WidgetContato : BaseWidget()
class WidgetLista : BaseWidget()
class WidgetCarrossel : BaseWidget()
