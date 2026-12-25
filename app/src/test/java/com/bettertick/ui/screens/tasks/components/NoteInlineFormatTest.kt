package com.bettertick.ui.screens.tasks.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.bettertick.data.model.NoteBlockKind
import com.bettertick.data.model.Task
import com.bettertick.data.model.TaskMemo
import com.bettertick.data.model.commonNoteText
import com.bettertick.data.model.memosOn
import com.bettertick.ui.screens.tasks.MilitaryPay
import com.bettertick.ui.screens.tasks.MilitaryRank
import com.bettertick.ui.screens.tasks.won
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class NoteInlineFormatTest {
    private val fixedTime = com.google.firebase.Timestamp(java.util.Date(0))

    @Test fun annotatedValuesRetainOriginalOffsetsAcrossFormatting() {
        val raw = "\u200B**\$식비** / \$식비"
        val shown = InlineFormatTransformation(Color.Blue, Color.Gray, Color.Yellow,
            NoteValues(custom = mapOf("식비" to "15,000원"))).filter(AnnotatedString(raw)).text
        val markers = shown.getStringAnnotations(NOTE_VARIABLE_TAG, 0, shown.length)
        assertEquals(listOf(raw.indexOf('$'), raw.lastIndexOf('$')), markers.map { it.item.toInt() })
        assertEquals(listOf("15,000원", "15,000원"), markers.map { shown.text.substring(it.start, it.end) })
    }

    @Test fun replacingCommonValuePreservesChecklistAttachmentsAndDateBlocks() {
        val blocks = listOf(
            TaskMemo(id = "first", kind = NoteBlockKind.HEADING, text = "월급"),
            TaskMemo(id = "pic", kind = NoteBlockKind.IMAGE, attachment = "image|example|photo"),
            TaskMemo(id = "day", kind = NoteBlockKind.TEXT, day = "2026-12-25", text = MILITARY_PAYCHECK),
            TaskMemo(id = "todo", kind = NoteBlockKind.TODO, indent = 2, checked = true,
                text = " **$MILITARY_PAYCHECK** $MILITARY_PAYCHECK "))
        val task = Task(memos = blocks, notes = blocks.commonNoteText(), createdAt = fixedTime, updatedAt = fixedTime)
        val match = NoteValues("금액").resolve(task.notes.trim()).last()
        val next = requireNotNull(task.replaceDisplayedVariable(null, match.range, "직접 입력"))
        val expected = blocks.dropLast(1) + blocks.last().copy(text = " **$MILITARY_PAYCHECK** 직접 입력 ")
        assertEquals(expected, next.memos)
        assertEquals(expected.commonNoteText(), next.notes)
        assertSame(task, next.editorOriginal)
        assertNull(task.copy(notes = "다른 내용 \$식비").replaceDisplayedVariable(null, 6..8, "변경"))
    }

    @Test fun legacyDailyAndPlainValuesAreReplacedIndependently() {
        val day = LocalDate.of(2026, 12, 25)
        val task = Task(notes = "  \$식비  ", dayNotes = mapOf(day.toString() to "  \$식비  "),
            createdAt = fixedTime, updatedAt = fixedTime)
        val daily = requireNotNull(task.replaceDisplayedVariable(task.memosOn(day).single(), 0..2, "점심"))
        assertEquals(task.notes, daily.notes)
        assertEquals("  점심  ", daily.memosOn(day).single().text)
        val common = requireNotNull(task.replaceDisplayedVariable(null, 0..2, "저녁"))
        assertEquals("  저녁  ", common.notes)
        assertEquals("  \$식비  ", common.memosOn(day).single().text)
    }

    @Test fun linkedNamesUseTheOccurrenceAndDoNotExpandStoredValuesRecursively() {
        val day = LocalDate.parse("2026-12-31")
        val entries = listOf(NoteVariable("날짜"), NoteVariable("요일", NoteSource.WEEKDAY),
            NoteVariable("place", NoteSource.TEXT, "카페 \$요일"))
        val values = noteValues(day, entries)
        val raw = "\$날짜 / \$요일 / \$PLACE"
        assertEquals("2026년 12월 31일 / 목요일 / 카페 \$요일", values.render(raw))
        assertEquals("2027년 1월 1일 / 금요일 / 카페 \$요일", noteValues(day.plusDays(1), entries).render(raw))
        assertEquals("목요일입니다", values.render("\${요일}입니다"))
        assertEquals("\$요일표", values.render("\$요일표"))
        val formatted = InlineFormatTransformation(Color.Black, Color.Gray, Color.Yellow, values)
            .filter(AnnotatedString("**\$날짜** / \$요일 / \$PLACE"))
        assertEquals(values.render(raw), formatted.text.text)
        assertEquals(0, formatted.text.spanStyles.single().start)
        assertEquals("2026년 12월 31일".length, formatted.text.spanStyles.single().end)
        val map = (0..formatted.text.length).map(formatted.offsetMapping::transformedToOriginal)
        assertEquals(map.sorted(), map)
    }

    @Test fun aliasesKeepExistingNotesAndReservedNamesCannotBeOverwritten() {
        val store = NoteVariableStore()
        val first = NoteVariable("급여", NoteSource.ARMY_PAY)
        store.save(null, first)
        store.save(first, NoteVariable("월급", NoteSource.TEXT, "새 값"))
        assertEquals("새 값 새 값", noteValues(null, store.entries).render("\$급여 \$월급"))
        for (name in listOf("급여", "월급", "Military-paycheck", "millitary-paycheck", "잘못 된", "12")) {
            assertNotNull(name, variableNameError(name, store.entries))
        }
        store.delete(store.entries.single())
        assertEquals("\$급여 \$월급", noteValues(null, store.entries).render("\$급여 \$월급"))
    }

    @Test fun suggestionsRespectTheCursorAndLiteralDollarSigns() {
        val values = NoteValues("월급", mapOf("회의실" to "3층"))
        assertEquals("\$회", variableQuery("장소 \$회 옆", 5, values)?.value)
        assertNull(variableQuery("\$회의실", 4, values))
        assertNull(variableQuery("\\$", 2, values))
        assertNull(variableQuery("`$", 2, values))
        assertNull(variableQuery("$$", 2, values))
    }

    @Test fun paycheckIsLiveAcrossPromotionAndKeepsTheStoredNote() {
        val pay = MilitaryPay(true, LocalDate.parse("2026-11-01"), listOf(
            MilitaryRank("이병", 2, 710000), MilitaryRank("일병", 2, 912345)
        ))
        val raw = AnnotatedString("이번 달 **\$millitary-paycheck** / $MILITARY_PAYCHECK")
        val date = LocalDate.parse("2026-12-25")
        fun display(day: LocalDate) = InlineFormatTransformation(Color.Black, Color.Gray, Color.Yellow,
            NoteValues(won(pay.payIn(YearMonth.from(day))!!))).filter(raw)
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
        assertEquals(date, TaskMemo(day = date.toString(), text = raw.text).variableDate(date.plusMonths(1)))
    }

    @Test fun codeLinksEscapesAndPartialNamesStayLiteral() {
        val t = MILITARY_PAYCHECK
        val literal = "`$t` [주소](https://example.org/$t) https://example.org/$t \\$t ${t}Extra ${t}_other ${t}-other \$military-paychec"
        assertEquals(literal, NoteValues("월급").render(literal))
        assertEquals(t, TaskMemo(kind = NoteBlockKind.CODE, text = t).previewText(null))
        assertTrue(NoteValues("월급").resolve("```\n$t\n```").none())
        assertEquals(2, NoteValues("월급").resolve("__${t}__ ${t}입니다").count())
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
