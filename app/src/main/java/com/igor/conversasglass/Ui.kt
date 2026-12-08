package com.igor.conversasglass

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

fun cor(v: Long) = Color(v.toInt())

/** Fundo do app: degradê do tema + manchas de cor desfocadas (dão o efeito do vidro por cima). */
@Composable
fun FundoGlass(t: Tema, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(t.fundo.map(::cor), Offset.Zero, Offset(1200f, 2400f)))) {
        val b = t.blobs.map(::cor)
        Box(Modifier.matchParentSize().blur(90.dp)) {
            Box(Modifier.offset((-60).dp, 40.dp).size(260.dp).clip(CircleShape).background(b[0].copy(alpha = 0.75f)))
            Box(Modifier.align(Alignment.CenterEnd).offset(80.dp, (-60).dp).size(300.dp).clip(CircleShape).background(b[1].copy(alpha = 0.7f)))
            Box(Modifier.align(Alignment.BottomStart).offset(20.dp, 40.dp).size(280.dp).clip(CircleShape).background(b[2].copy(alpha = 0.6f)))
        }
        content()
    }
}

/** Superfície Liquid Glass: preenchimento translúcido, brilho no topo e borda luminosa. */
@Composable
fun Glass(t: Tema, modifier: Modifier = Modifier, raio: Dp = 24.dp, content: @Composable BoxScope.() -> Unit) {
    val shape: Shape = RoundedCornerShape(raio)
    Box(
        modifier.clip(shape)
            .background(
                if (t.id == "pretoborda") Brush.verticalGradient(listOf(cor(t.bgA), cor(t.bgB)))
                else Brush.linearGradient(listOf(cor(t.bgA).copy(alpha = cor(t.bgA).alpha * 0.85f), cor(t.bgB).copy(alpha = cor(t.bgB).alpha * 0.8f)))
            )
            .background(Brush.verticalGradient(0f to cor(t.brilho), 0.45f to Color.Transparent))
            .border(1.dp, if (t.id == "pretoborda") Brush.verticalGradient(listOf(Color(0xB3E6E6E6), Color(0x4DCCCCCC), Color(0x33BFBFBF)))
                else Brush.linearGradient(listOf(Color.White.copy(alpha = if (t.claro) 0.95f else 0.45f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = if (t.claro) 0.6f else 0.22f))), shape),
        content = content,
    )
}

@Composable
fun Avatar(ctx: Context, c: Conversa?, tam: Dp) {
    val bmp = remember(c?.avatar, c?.nome, c?.hora) { Store.avatarRedondo(ctx, c, 144).asImageBitmap() }
    Image(bmp, null, Modifier.size(tam))
}

@Composable
fun AppIcone(ctx: Context, pkg: String, tam: Dp) {
    val bmp = remember(pkg) { Store.appIcone(ctx, pkg)?.asImageBitmap() }
    if (bmp != null) Image(bmp, null, Modifier.size(tam))
}
