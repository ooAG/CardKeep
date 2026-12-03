package app.cardkeep.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * What an amount field keeps of what was typed: digits and one decimal point, at most 2 decimals and
 * 10 whole digits, no leading zeros. Commas from a paste are dropped; the field shows its own.
 */
fun cleanAmount(input: String): String {
    val raw = input.filter { it.isDigit() || it == '.' }
    val dot = raw.indexOf('.')
    var whole = (if (dot < 0) raw else raw.substring(0, dot)).trimStart('0').take(10)
    val frac = if (dot < 0) null else raw.substring(dot + 1).filter(Char::isDigit).take(2)
    if (whole.isEmpty() && frac != null) whole = "0"
    return if (frac == null) whole else "$whole.$frac"
}

/** Shows an amount's whole part in Indian groups as it's typed: 1234567.5 reads 12,34,567.5. */
object IndianGrouping : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val s = text.text
        val dot = s.indexOf('.').let { if (it < 0) s.length else it }
        // Positions (within the whole part) that get a comma before them: thousands, then every two digits.
        val commas = buildSet {
            var p = dot - 3
            while (p > 0) { add(p); p -= 2 }
        }
        val out = StringBuilder()
        val toOut = IntArray(s.length + 1)
        for (i in s.indices) {
            if (i in commas) out.append(',')
            toOut[i] = out.length
            out.append(s[i])
        }
        toOut[s.length] = out.length
        val toIn = IntArray(out.length + 1)
        var o = 0
        for (t in 0..out.length) {
            while (o < s.length && toOut[o] < t) o++
            toIn[t] = o
        }
        return TransformedText(
            AnnotatedString(out.toString()),
            object : OffsetMapping {
                override fun originalToTransformed(offset: Int) = toOut[offset.coerceIn(0, s.length)]
                override fun transformedToOriginal(offset: Int) = toIn[offset.coerceIn(0, out.length)]
            },
        )
    }
}
