package app.desprocrastina

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import android.content.Context
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat

/** Inter Tight (licença OFL), nos quatro pesos que o desenho usa. */
val INTER = FontFamily(
    Font(R.font.inter_tight_300, FontWeight.Light),
    Font(R.font.inter_tight_400, FontWeight.Normal),
    Font(R.font.inter_tight_600, FontWeight.SemiBold),
    Font(R.font.inter_tight_800, FontWeight.ExtraBold),
)

/** A mesma fonte para as telas por cima das redes, que são Views comuns. */
fun Context.inter(weight: Int): Typeface = ResourcesCompat.getFont(
    this,
    when (weight) {
        300 -> R.font.inter_tight_300
        600 -> R.font.inter_tight_600
        800 -> R.font.inter_tight_800
        else -> R.font.inter_tight_400
    },
) ?: Typeface.DEFAULT

val TYPE = Typography().run {
    fun TextStyle.inter() = copy(fontFamily = INTER)
    Typography(
        displayLarge = displayLarge.inter(), displayMedium = displayMedium.inter(), displaySmall = displaySmall.inter(),
        headlineLarge = headlineLarge.inter(), headlineMedium = headlineMedium.inter(), headlineSmall = headlineSmall.inter(),
        titleLarge = titleLarge.inter(), titleMedium = titleMedium.inter(), titleSmall = titleSmall.inter(),
        bodyLarge = bodyLarge.inter(), bodyMedium = bodyMedium.inter(), bodySmall = bodySmall.inter(),
        labelLarge = labelLarge.inter(), labelMedium = labelMedium.inter(), labelSmall = labelSmall.inter(),
    )
}

/** Números e títulos gigantes. */
fun huge(size: Int, weight: FontWeight = FontWeight.ExtraBold) = TextStyle(
    fontFamily = INTER, fontWeight = weight, fontSize = size.sp, lineHeight = size.sp, letterSpacing = (-0.03).em,
)

private val CORNER = RoundedCornerShape(4.dp)

@Composable
fun SolidButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 60.dp), enabled = enabled, shape = CORNER) {
        Text(text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun LineButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick, modifier.fillMaxWidth().heightIn(min = 56.dp), shape = CORNER,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
    }
}

/** Opção escolhida por texto: a ativa fica em negrito. */
@Composable
fun Pick(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(Modifier.clickable(onClick = onClick).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
        Text(
            text,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Bloco com borda, para ficar claro onde cada assunto começa e termina. */
@Composable
fun Block(modifier: Modifier = Modifier, title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth()
            .background(colors.surfaceVariant, RoundedCornerShape(10.dp))
            .border(1.dp, colors.outline, RoundedCornerShape(10.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (title != null) Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        content()
    }
}
