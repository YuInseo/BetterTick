package com.bettertick.ui.screens.tasks.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.bettertick.data.model.NoteBlockKind
import com.bettertick.data.model.TaskMemo
import com.bettertick.ui.screens.tasks.MilitaryPay
import com.bettertick.ui.screens.tasks.MilitaryRank
import com.bettertick.ui.screens.tasks.won
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class NoteInlineFormatTest {
    @Test fun paycheckIsLiveAcrossPromotionAndKeepsTheStoredNote() {
        val pay = MilitaryPay(true, LocalDate.parse("2026-11-01"), listOf(
            MilitaryRank("이병", 2, 710000), MilitaryRank("일병", 2, 912345)
        ))
        val raw = AnnotatedString("이번 달 **\$millitary-paycheck** / $MILITARY_PAYCHECK")
        val date = LocalDate.parse("2026-12-25")
        fun display(day: LocalDate) = InlineFormatTransformation(Color.Black, Color.Gray, Color.Yellow,
            won(pay.payIn(YearMonth.from(day))!!)).filter(raw)
        val result = display(date)
        assertEquals("이번 달 ${won(710000)} / ${won(710000)}", result.text.text)
        assertEquals("이번 달 ${won(912345)} / ${won(912345)}", display(date.plusMonths(1)).text.text)
        assertEquals("이번 달 **\$millitary-paycheck** / $MILITARY_PAYCHECK", raw.text)
        assertEquals(won(710000), result.text.spanStyles.single().let { result.text.text.substring(it.start, it.end) })
        val toShown = (0..raw.length).map(result.offsetMapping::originalToTransformed)
        val toRaw = (0..result.text.length).map(result.offsetMapping::transformedToOriginal)
        assertEquals(toShown.sorted(), toShown)
        assertEquals(toRaw.sorted(), toRaw)
        assertEquals(raw.length, toRaw.last())
        assertEquals(result.text.length, toShown.last())
        assertEquals(date, TaskMemo(day = date.toString(), text = raw.text).paycheckDate(date.plusMonths(1)))
    }

    @Test fun codeLinksEscapesAndPartialNamesStayLiteral() {
        val t = MILITARY_PAYCHECK
        val literal = "`$t` [주소](https://example.org/$t) https://example.org/$t \\$t ${t}Extra ${t}_other ${t}-other \$military-paychec"
        assertEquals(literal, literal.showPaycheck(null))
        assertEquals(t, TaskMemo(kind = NoteBlockKind.CODE, text = t).previewText(null))
        assertTrue(paycheckTokens("```\n$t\n```").none())
        assertEquals(2, paycheckTokens("__${t}__ ${t}입니다").count())
    }

    private fun shown(text: String): String {
        val p = parseInline(text)
        return text.filterIndexed { i, _ -> !p.hidden[i] }
    }

    @Test fun markersAreHiddenAndStyled() {
        assertEquals("굵게 and 기울임", shown("**굵게** and *기울임*"))
        assertEquals("a b c d", shown("__a__ ~~b~~ `c` ==d=="))
        assertEquals("링크", shown("[링크](https://x.y)"))
        assertEquals(listOf("https://x.y"), inlineLinks("[링크](https://x.y) 끝"))
        val marks = parseInline("**a** *b*").spans.map { it.mark }.toSet()
        assertEquals(setOf(InlineMark.BOLD, InlineMark.ITALIC), marks)
    }

    @Test fun unclosedMarkersStayVisible() {
        assertEquals("**미완", shown("**미완"))
        assertEquals("2 * 3", shown("2 * 3"))
    }

    @Test fun codeContentIsNotParsed() {
        assertEquals("**x**", shown("`**x**`"))
    }

    @Test fun toggleWrapsAndUnwrapsTheSelection() {
        val wrapped = toggleInlineMark(TextFieldValue("가나다", TextRange(0, 2)), InlineMark.BOLD)
        assertEquals("**가나**다", wrapped.text)
        assertEquals(TextRange(2, 4), wrapped.selection)
        val back = toggleInlineMark(wrapped, InlineMark.BOLD)
        assertEquals("가나다", back.text)
        assertEquals(TextRange(0, 2), back.selection)
    }

    @Test fun emptySelectionPutsTheCaretBetweenMarkers() {
        val v = toggleInlineMark(TextFieldValue("ab", TextRange(1)), InlineMark.STRIKE)
        assertEquals("a~~~~b", v.text)
        assertEquals(TextRange(3), v.selection)
        val link = toggleInlineMark(TextFieldValue("링크", TextRange(0, 2)), InlineMark.LINK)
        assertEquals("[링크]()", link.text)
        assertEquals(TextRange(5), link.selection)
    }
}
