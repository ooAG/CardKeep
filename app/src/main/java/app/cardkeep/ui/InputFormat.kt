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

/** Inserts [sep] between groups of [sizes] (the last size repeats), mapping the cursor across. */
class Grouped(private val sizes: List<Int>, private val sep: Char = ' ') : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val s = text.text
        val breaks = buildSet {
            var at = 0; var i = 0
            while (true) {
                at += sizes[minOf(i, sizes.lastIndex)]; i++
                if (at >= s.length) break
                add(at)
            }
        }
        val out = StringBuilder()
        val toOut = IntArray(s.length + 1)
        for (i in s.indices) {
            if (i in breaks) out.append(sep)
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

    override fun equals(other: Any?) = other is Grouped && other.sizes == sizes && other.sep == sep
    override fun hashCode() = sizes.hashCode() * 31 + sep.hashCode()
}

/** Card number groups as printed: Amex 4-6-5, everything else blocks of 4. */
fun cardGroups(network: String?) = if (network == "Amex") Grouped(listOf(4, 6, 5)) else Grouped(listOf(4))

/** Longest number a network issues: Amex 15, Visa and Mastercard 16, the rest up to 19. */
fun cardLength(network: String?) = when (network) {
    "Amex" -> 15
    "Visa", "Mastercard", "RuPay" -> 16
    else -> 19
}

/** PAN as typed: 5 letters, 4 digits, 1 letter (ABCDE1234F), in capitals; anything out of place is dropped. */
fun cleanPan(input: String): String {
    val out = StringBuilder()
    for (c in input.uppercase()) {
        if (out.length == 10) break
        val want = if (out.length < 5 || out.length == 9) c in 'A'..'Z' else c.isDigit()
        if (want) out.append(c)
    }
    return out.toString()
}

/** App passwords show as "abcd efgh ijkl mnop": the spaces aren't part of it. */
fun cleanAppPassword(input: String) = input.filterNot(Char::isWhitespace)

/**
 * Applies [clean] to an edit and keeps the cursor where the typing was. A cursor at the end stays at the
 * end, however much the text grew or shrank ("5" becoming "05" puts it after the 5, not between); one in
 * the middle moves by the change in length after it.
 */
fun formatEdit(edit: androidx.compose.ui.text.input.TextFieldValue, clean: (String) -> String): androidx.compose.ui.text.input.TextFieldValue {
    val out = clean(edit.text)
    val atEnd = edit.selection.end >= edit.text.length
    val cursor = if (atEnd) out.length else (edit.selection.end + out.length - edit.text.length).coerceIn(0, out.length)
    return androidx.compose.ui.text.input.TextFieldValue(out, androidx.compose.ui.text.TextRange(cursor))
}

/**
 * Field state for a formatted text field whose value lives with the caller: it follows the caller's value
 * when that changes from outside (a scan, a reset), and otherwise keeps the cursor from [formatEdit].
 */
@androidx.compose.runtime.Composable
fun rememberFieldState(value: String): androidx.compose.runtime.MutableState<androidx.compose.ui.text.input.TextFieldValue> {
    val state = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(value, androidx.compose.ui.text.TextRange(value.length)))
    }
    if (state.value.text != value) state.value = androidx.compose.ui.text.input.TextFieldValue(value, androidx.compose.ui.text.TextRange(value.length))
    return state
}
