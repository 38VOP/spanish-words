package com.oleg.spanishwords

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.oleg.spanishwords.game.ALL_WORDS
import com.oleg.spanishwords.game.Flash
import com.oleg.spanishwords.game.GameState
import com.oleg.spanishwords.game.Look
import com.oleg.spanishwords.game.SaveStatus
import com.oleg.spanishwords.game.Side
import com.oleg.spanishwords.game.Word

// Кольори й розміри з v2.2 (index.html): 1px CSS = 1dp, розмір шрифту в sp.
private val Background = Color(0xFF0F1117)
private val Surface = Color(0xFF1C1F2E)
private val Outline = Color(0xFF2A2D3E)
private val GoodDark = Color(0xFF1A3A2A)
private val BadDark = Color(0xFF3A1A1A)
private val SelectedDark = Color(0xFF1E3A5F)
private val Green = Color(0xFF4AFF8A)
private val Red = Color(0xFFFF6B6B)
private val RedOutline = Color(0xFFFF4A4A)
private val Blue = Color(0xFF4A9EFF)
private val Gold = Color(0xFFFFD700)
private val TextMain = Color(0xFFE8EAF0)
private val TextMuted = Color(0xFF8890A8)
private val VersionColor = Color(0xFF3A3F5A)

private val CssEase = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private val CardShape = RoundedCornerShape(14.dp)
private val BarShape = RoundedCornerShape(6.dp)

@Composable
fun GameScreen(state: GameState, onTap: (Side, String) -> Unit, onSpeak: (String) -> Unit) {
    val background by animateColorAsState(
        when (state.flash) {
            Flash.GOOD -> GoodDark
            Flash.BAD -> BadDark
            Flash.NONE -> Background
        },
        tween(200, easing = CssEase),
    )
    Box(Modifier.fillMaxSize().background(background)) {
        if (!state.loaded) {
            Label("Завантаження...", Blue, 16, Modifier.align(Alignment.Center))
            return@Box
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .padding(horizontal = 16.dp, vertical = 20.dp),
        ) {
            Counters(state)
            Box(Modifier.fillMaxWidth().padding(top = 4.dp).height(19.dp), contentAlignment = Alignment.CenterEnd) {
                Label("v${BuildConfig.VERSION_NAME}", VersionColor, 10)
            }
            RoundBar(state.roundFraction, Modifier.padding(top = 8.dp, bottom = 24.dp))
            Label("Натисни пару слів", TextMuted, 13, Modifier.fillMaxWidth().padding(bottom = 18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.round.left.zip(state.round.right).forEach { (left, right) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WordCard(state, Side.LEFT, left, onTap, onSpeak, Modifier.weight(1f))
                        WordCard(state, Side.RIGHT, right, onTap, onSpeak, Modifier.weight(1f))
                    }
                }
            }
            if (state.mastered > 0) {
                Label(
                    masteredNote(state.mastered), Green, 12,
                    Modifier.fillMaxWidth().padding(top = 24.dp).alpha(0.6f),
                )
            }
        }
    }
}

private fun masteredNote(count: Int) = "$count слів вивчено — повторення через тиждень"

@Composable
private fun Counters(state: GameState) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label("✅ ${state.sessionCorrect}", Green, 13)
        Label("🎓 ${state.mastered}/${ALL_WORDS.size}", Gold, 13, weight = FontWeight.SemiBold)
        Label("❌ ${state.sessionWrong}", Red, 13)
        Label("${state.accuracy}%", if (state.accuracy >= 70) Green else Red, 13)
        val icon = when (state.saveStatus) {
            SaveStatus.SAVING -> "💾"
            SaveStatus.SAVED -> "✓"
            SaveStatus.ERROR -> "⚠️"
            SaveStatus.NONE -> ""
        }
        Label(icon, if (state.saveStatus == SaveStatus.ERROR) Red else Green, 13, Modifier.widthIn(min = 18.dp))
    }
}

@Composable
private fun RoundBar(fraction: Float, modifier: Modifier) {
    val width by animateFloatAsState(fraction, tween(300, easing = CssEase))
    Box(modifier.fillMaxWidth().height(5.dp).background(Surface, BarShape)) {
        Box(Modifier.fillMaxWidth(width).fillMaxHeight().background(Blue, BarShape))
    }
}

@Composable
private fun WordCard(
    state: GameState,
    side: Side,
    word: Word,
    onTap: (Side, String) -> Unit,
    onSpeak: (String) -> Unit,
    modifier: Modifier,
) {
    val look = state.look(side, word.uk)
    val matched = look.background == Look.MATCHED
    val spanish = side == Side.RIGHT
    Box(modifier) {
        Label(
            text = if (spanish) word.es else word.uk,
            color = if (matched) Green else TextMain,
            size = 15,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (matched) 0.4f else 1f)
                .background(look.background.fill, CardShape)
                .border(1.5.dp, look.border.outline, CardShape)
                .clickable(null, null, enabled = !matched, role = Role.Button) { onTap(side, word.uk) }
                .padding(1.5.dp)
                .padding(start = 8.dp, end = if (spanish) 28.dp else 8.dp, top = 14.dp, bottom = 14.dp),
        )
        if (spanish) {
            Label(
                text = "🔊",
                color = Blue,
                size = 16,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .alpha(if (matched) 0.3f else 0.7f)
                    .clickable(null, null, role = Role.Button) { onSpeak(word.uk) }
                    .semantics { contentDescription = "Вимовити ${word.es}" }
                    .padding(4.dp),
            )
        }
    }
}

private val Look.fill
    get() = when (this) {
        Look.NORMAL -> Surface
        Look.SELECTED -> SelectedDark
        Look.WRONG -> BadDark
        Look.MATCHED -> GoodDark
    }

private val Look.outline
    get() = when (this) {
        Look.NORMAL -> Outline
        Look.SELECTED -> Blue
        Look.WRONG -> RedOutline
        Look.MATCHED -> Green
    }

@Composable
private fun Label(
    text: String,
    color: Color,
    size: Int,
    modifier: Modifier = Modifier,
    weight: FontWeight = FontWeight.Normal,
) = BasicText(
    text,
    modifier,
    TextStyle(
        color = color,
        fontSize = size.sp,
        fontWeight = weight,
        textAlign = TextAlign.Center,
        // Стала висота рядка: інакше екран підстрибує, коли з'являється значок збереження.
        lineHeight = 1.172.em,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    ),
)
