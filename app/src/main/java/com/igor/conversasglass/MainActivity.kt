package com.igor.conversasglass

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        enableEdgeToEdge()
        setContent { App() }
    }
}

private enum class Tela { LISTA, TEMAS, APPS }

@Composable
private fun App() {
    val ctx = LocalContext.current
    val tema by Store.tema.collectAsState()
    val t = Temas.porId(tema)
    var permitido by remember { mutableStateOf(NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) permitido = NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        }
        owner.lifecycle.addObserver(obs); onDispose { owner.lifecycle.removeObserver(obs) }
    }
    var tela by remember { mutableStateOf(Tela.LISTA) }
    BackHandler(tela != Tela.LISTA) { tela = Tela.LISTA }
    MaterialTheme(colorScheme = if (t.claro) lightColorScheme() else darkColorScheme()) {
        FundoGlass(t) {
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 16.dp)) {
                when (tela) {
                    Tela.LISTA -> Lista(t, permitido, { tela = Tela.TEMAS }, { tela = Tela.APPS })
                    Tela.TEMAS -> Temas(t) { tela = Tela.LISTA }
                    Tela.APPS -> Apps(t) { tela = Tela.LISTA }
                }
            }
        }
    }
}

@Composable
private fun Cabecalho(t: Tema, titulo: String, sub: String?, voltar: (() -> Unit)?, acoes: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (voltar != null) {
            BotaoGlass(t, { voltar() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = cor(t.texto)) }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(titulo, color = cor(t.texto), fontSize = 28.sp, fontWeight = FontWeight.Bold)
            if (sub != null) Text(sub, color = cor(t.sub), fontSize = 14.sp)
        }
        acoes()
    }
}

@Composable
private fun BotaoGlass(t: Tema, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(cor(t.botao))
            .border(1.dp, Color.White.copy(alpha = if (t.claro) 0.9f else 0.3f), CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun Lista(t: Tema, permitido: Boolean, temas: () -> Unit, apps: () -> Unit) {
    val ctx = LocalContext.current
    val todas by Store.conversas.collectAsState()
    val excl by Store.excluidos.collectAsState()
    val lista = todas.filter { it.pkg !in excl }
    val pend = lista.sumOf { it.pendentes }
    var confirmar by remember { mutableStateOf<Conversa?>(null) }
    var limpar by remember { mutableStateOf(false) }
    Cabecalho(t, "Conversas", if (pend > 0) "$pend ${if (pend == 1) "mensagem pendente" else "mensagens pendentes"}" else "Tudo em dia", null) {
        BotaoGlass(t, apps) { Icon(Icons.Filled.Apps, "Apps", tint = cor(t.texto)) }
        Spacer(Modifier.width(8.dp))
        BotaoGlass(t, temas) { Icon(Icons.Filled.Palette, "Temas", tint = cor(t.texto)) }
        if (lista.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            BotaoGlass(t, { limpar = true }) { Icon(Icons.Filled.DeleteSweep, "Limpar", tint = cor(t.texto)) }
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (!permitido) item { Onboarding(t) }
        if (permitido && lista.isEmpty()) item {
            Glass(t, Modifier.fillMaxWidth()) {
                Text("Nenhuma conversa ainda.\nAs novas mensagens do WhatsApp, Telegram, Instagram e outros apps aparecerão aqui.",
                    color = cor(t.sub), modifier = Modifier.padding(20.dp))
            }
        }
        items(lista, key = { it.key }) { c -> Cartao(t, c, { Store.abrir(ctx, c.key) }, { confirmar = c }) }
    }
    confirmar?.let { c ->
        AlertDialog(onDismissRequest = { confirmar = null },
            title = { Text("Remover conversa?") }, text = { Text("\"${c.nome}\" sairá da lista e dos widgets.") },
            confirmButton = { TextButton({ Store.remover(ctx, c.key); confirmar = null }) { Text("Remover") } },
            dismissButton = { TextButton({ confirmar = null }) { Text("Cancelar") } })
    }
    if (limpar) AlertDialog(onDismissRequest = { limpar = false },
        title = { Text("Limpar todas as conversas?") }, text = { Text("A lista será esvaziada. Novas mensagens voltarão a aparecer.") },
        confirmButton = { TextButton({ Store.limparTudo(ctx); limpar = false }) { Text("Limpar") } },
        dismissButton = { TextButton({ limpar = false }) { Text("Cancelar") } })
}

@Composable
private fun Onboarding(t: Tema) {
    val ctx = LocalContext.current
    Glass(t, Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text("Permita o acesso às notificações", color = cor(t.texto), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("O Conversas Glass lê as notificações de mensagens (WhatsApp e qualquer outro app) para mostrar o nome, a última mensagem e quantas estão pendentes. Tudo fica só no seu celular.",
                color = cor(t.sub), fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))
            Button({ ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }, Modifier.fillMaxWidth()) { Text("Permitir acesso") }
            Spacer(Modifier.height(12.dp))
            Text("Se a opção aparecer bloqueada (\"Configuração restrita\"): abra Informações do app, toque em ⋮ no canto e escolha \"Permitir configurações restritas\". Depois volte aqui.",
                color = cor(t.sub), fontSize = 12.sp)
            TextButton({
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
            }) { Text("Abrir informações do app", color = cor(t.texto)) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Cartao(t: Tema, c: Conversa, onClick: () -> Unit, onLongo: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    Glass(t, Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).combinedClickable(onClick = onClick, onLongClick = onLongo)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                Avatar(ctx, c, 52.dp)
                Box(Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp)) { AppIcone(ctx, c.pkg, 20.dp) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(c.nome, color = cor(t.texto), fontWeight = FontWeight.SemiBold, fontSize = 16.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(Store.hora(c.hora), color = cor(t.sub), fontSize = 12.sp)
                }
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Store.linha(c), color = cor(t.sub), fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (c.pendentes > 0) {
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(cor(t.badge)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Text("${c.pendentes}", color = cor(t.badgeTexto), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(Store.appNome(ctx, c.pkg), color = cor(t.sub).copy(alpha = 0.7f), fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun Temas(t: Tema, voltar: () -> Unit) {
    val ctx = LocalContext.current
    Cabecalho(t, "Temas", "Estilos Liquid Glass do app e dos widgets", voltar)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        items(Temas.todos, key = { it.id }) { op ->
            Box(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(op.fundo.map(::cor) + op.blobs.take(1).map(::cor)))
                .clickable { Store.setTema(ctx, op.id) }.padding(10.dp)) {
                Glass(op, Modifier.fillMaxSize(), 18.dp) {
                    Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(op.nome, color = cor(op.texto), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (op.id == t.id) Icon(Icons.Filled.Check, "Selecionado", tint = cor(op.texto))
                    }
                }
            }
        }
    }
}

@Composable
private fun Apps(t: Tema, voltar: () -> Unit) {
    val ctx = LocalContext.current
    val todas by Store.conversas.collectAsState()
    val excl by Store.excluidos.collectAsState()
    val pkgs = (todas.map { it.pkg } + excl).distinct().sortedBy { Store.appNome(ctx, it).lowercase() }
    Cabecalho(t, "Apps", "Escolha de quais apps mostrar as conversas", voltar)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (pkgs.isEmpty()) item {
            Glass(t, Modifier.fillMaxWidth()) {
                Text("Os apps aparecem aqui assim que enviarem a primeira mensagem. Por padrão, todos são incluídos.",
                    color = cor(t.sub), modifier = Modifier.padding(20.dp))
            }
        }
        items(pkgs, key = { it }) { p ->
            Glass(t, Modifier.fillMaxWidth()) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppIcone(ctx, p, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Store.appNome(ctx, p), color = cor(t.texto), fontWeight = FontWeight.SemiBold)
                        Text("${todas.count { it.pkg == p }} conversas", color = cor(t.sub), fontSize = 12.sp)
                    }
                    Switch(p !in excl, { Store.setIncluido(ctx, p, it) })
                }
            }
        }
    }
}
