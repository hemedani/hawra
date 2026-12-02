package ir.hawraa.quran

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import ir.hawraa.quran.data.quran.QuranContentRepository
import ir.hawraa.quran.domain.quran.MoveProblem
import ir.hawraa.quran.domain.quran.MoveQuery
import ir.hawraa.quran.domain.quran.MoveResolution
import ir.hawraa.quran.domain.quran.MoveTarget
import ir.hawraa.quran.ui.screens.reader.MushafAtlas
import ir.hawraa.quran.ui.screens.reader.QuickMoveState
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The quick-move command line (round 6, D55), pinned against the bundled mushaf.
 *
 * A search field that resolves «۵» to the wrong scale, or «نجم ۱۲» to the right page of the wrong
 * surah, does not look broken — the sheet still draws and the needle still moves. These assertions
 * are what keep the field's promises, so they are on exact targets rather than on "it matched
 * something".
 *
 * The second half tests [QuickMoveState] itself: the field and the map are supposed to be one
 * position seen twice, and that only holds if a keystroke moves the needle and a drag clears the
 * text.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MoveQueryTest {

    private val content by lazy {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking { QuranContentRepository(context).content() }
    }

    private val indexed by lazy { MushafAtlas.build(content.pages, content.surahs) }

    private fun atlas(): MushafAtlas =
        requireNotNull(indexed) { "the bundled mushaf must index into an atlas" }

    private fun parse(query: String, contextSurah: Int = 1): MoveResolution =
        MoveQuery.parse(query, atlas().book, contextSurah)

    // ---- one number: a page, unless it could be something else --------------------------------

    @Test
    fun a_bare_number_is_a_page() {
        assertEquals(MoveTarget.Page(115), parse("115").primary)
        assertTrue("115 is only a page", parse("115").alternatives.isEmpty())
        assertEquals(MoveTarget.Page(604), parse("604").primary)
    }

    @Test
    fun every_digit_system_is_the_same_number() {
        assertEquals(MoveTarget.Page(115), parse("۱۱۵").primary)
        assertEquals(MoveTarget.Page(115), parse("١١٥").primary)
        assertEquals(MoveTarget.Page(7), parse("٧").primary)
    }

    @Test
    fun a_small_number_offers_every_scale_it_could_name() {
        // «۵» is a page, a juz, a hizb and the fifth surah at once, in that order of likelihood.
        assertEquals(
            listOf(
                MoveTarget.Page(5),
                MoveTarget.Juz(5),
                MoveTarget.Hizb(5),
                MoveTarget.SurahAyah(5, 1),
            ),
            parse("5").options,
        )
    }

    @Test
    fun the_offer_shrinks_to_what_is_actually_in_range() {
        // 40 is a page, a hizb and a surah — there is no juz 40.
        assertEquals(
            listOf(MoveTarget.Page(40), MoveTarget.Hizb(40), MoveTarget.SurahAyah(40, 1)),
            parse("40").options,
        )
        // 60 is the last hizb, and 114 the last surah.
        assertEquals(
            listOf(MoveTarget.Page(60), MoveTarget.Hizb(60), MoveTarget.SurahAyah(60, 1)),
            parse("60").options,
        )
        assertEquals(
            listOf(MoveTarget.Page(114), MoveTarget.SurahAyah(114, 1)),
            parse("114").options,
        )
    }

    @Test
    fun a_number_past_the_last_page_is_an_error_not_a_guess() {
        val resolution = parse("605")
        assertNull(resolution.primary)
        assertEquals(MoveProblem.PageOutOfRange, resolution.problem)
    }

    // ---- surah names ---------------------------------------------------------------------------

    @Test
    fun a_surah_name_and_a_number_is_a_verse() {
        assertEquals(MoveTarget.SurahAyah(53, 12), parse("نجم ۱۲").primary)
        assertEquals(MoveTarget.SurahAyah(53, 12), parse("najm 12").primary)
        assertEquals(MoveTarget.SurahAyah(53, 12), parse("An-Najm 12").primary)
        assertEquals(MoveTarget.SurahAyah(53, 12), parse("an najm 12").primary)
    }

    @Test
    fun a_surah_name_alone_opens_the_surah() {
        assertEquals(MoveTarget.SurahAyah(18, 1), parse("کهف").primary)
        assertEquals(MoveTarget.SurahAyah(18, 1), parse("kahf").primary)
        assertEquals(MoveTarget.SurahAyah(18, 1), parse("Al-Kahf").primary)
    }

    @Test
    fun the_article_the_hyphen_and_the_spelling_are_all_optional() {
        assertEquals(MoveTarget.SurahAyah(36, 1), parse("yasin").primary)
        assertEquals(MoveTarget.SurahAyah(36, 1), parse("Ya-Sin").primary)
        assertEquals(MoveTarget.SurahAyah(67, 1), parse("mulk").primary)
        assertEquals(MoveTarget.SurahAyah(114, 1), parse("nas").primary)
        assertEquals(MoveTarget.SurahAyah(114, 1), parse("ناس").primary)
        assertEquals(MoveTarget.SurahAyah(2, 1), parse("baqarah").primary)
        assertEquals(MoveTarget.SurahAyah(2, 1), parse("بقره").primary)
    }

    @Test
    fun a_two_word_surah_name_works_whole_and_in_part() {
        assertEquals(MoveTarget.SurahAyah(3, 1), parse("آل عمران").primary)
        assertEquals(MoveTarget.SurahAyah(3, 1), parse("آل‌عمران").primary)
        assertEquals("the second word alone must still find it", MoveTarget.SurahAyah(3, 1), parse("عمران").primary)
        assertEquals(MoveTarget.SurahAyah(3, 1), parse("imran").primary)
    }

    @Test
    fun a_typo_still_lands_on_the_right_surah() {
        assertEquals(MoveTarget.SurahAyah(2, 1), parse("baqara").primary)
        assertEquals(MoveTarget.SurahAyah(53, 1), parse("najim").primary)
    }

    @Test
    fun the_surah_number_and_the_colon_are_the_same_as_a_name() {
        assertEquals(MoveTarget.SurahAyah(53, 12), parse("53:12").primary)
        assertEquals(MoveTarget.SurahAyah(53, 12), parse("۵۳:۱۲").primary)
        assertEquals(MoveTarget.SurahAyah(53, 12), parse("53 12").primary)
        assertEquals(MoveTarget.SurahAyah(53, 12), parse("سوره ۵۳ ۱۲").primary)
        assertEquals(MoveTarget.SurahAyah(53, 1), parse("surah 53").primary)
    }

    @Test
    fun an_ayah_past_the_end_says_how_long_the_surah_is() {
        assertEquals(MoveProblem.AyahOutOfRange(18, 110), parse("کهف ۲۰۰").problem)
        assertEquals(MoveProblem.AyahOutOfRange(2, 286), parse("بقره ۳۰۰").problem)
    }

    @Test
    fun an_unknown_name_is_not_guessed_at() {
        assertEquals(MoveProblem.NoMatch, parse("xyzabc").problem)
        assertEquals(MoveProblem.NoMatch, parse("سوره").problem)
    }

    // ---- explicit kind words -------------------------------------------------------------------

    @Test
    fun a_kind_word_removes_the_ambiguity() {
        assertEquals(MoveTarget.Page(40), parse("صفحه ۴۰").primary)
        assertTrue(parse("صفحه ۴۰").alternatives.isEmpty())
        assertEquals(MoveTarget.Page(40), parse("page 40").primary)
        assertEquals(MoveTarget.Juz(5), parse("جزء ۵").primary)
        assertEquals(MoveTarget.Juz(5), parse("juz 5").primary)
        assertEquals(MoveTarget.Hizb(30), parse("حزب ۳۰").primary)
        assertEquals(MoveTarget.Hizb(30), parse("hizb 30").primary)
        assertEquals(MoveTarget.SurahAyah(5, 1), parse("سوره ۵").primary)
    }

    @Test
    fun a_kind_word_out_of_range_is_its_own_error() {
        assertEquals(MoveProblem.JuzOutOfRange, parse("جزء ۳۱").problem)
        assertEquals(MoveProblem.HizbOutOfRange, parse("حزب ۶۱").problem)
        assertEquals(MoveProblem.SurahOutOfRange, parse("سوره ۱۱۵").problem)
    }

    @Test
    fun an_ayah_alone_belongs_to_the_surah_under_the_needle() {
        // «آیه ۵» is not a position on its own; it is a position *here*.
        assertEquals(MoveTarget.SurahAyah(18, 5), parse("آیه ۵", contextSurah = 18).primary)
        assertEquals(MoveTarget.SurahAyah(2, 255), parse("ayah 255", contextSurah = 2).primary)
        assertEquals(MoveTarget.SurahAyah(36, 5), parse("verse 5", contextSurah = 36).primary)
    }

    @Test
    fun an_empty_field_is_not_an_error() {
        val empty = parse("")
        assertTrue(empty.isEmpty)
        assertNull(empty.primary)
        assertNull(empty.problem)
        assertTrue(parse("   ").isEmpty)
    }

    // ---- the field and the map are one position ------------------------------------------------

    @Test
    fun typing_moves_the_needle_and_the_ribbon() {
        val atlas = atlas()
        val state = QuickMoveState(atlas, surah = 1, ayah = 1)
        assertEquals(0, state.page)

        state.type("نجم ۱۲")
        assertEquals(atlas.pageIndexOf(53, 12), state.page)
        assertEquals(53, state.surah)
        assertEquals(12, state.ayah)

        state.type("115")
        assertEquals(114, state.page)
        assertEquals(atlas.stop(114).surah, state.surah)
    }

    @Test
    fun picking_an_alternative_moves_the_needle_there() {
        val atlas = atlas()
        val state = QuickMoveState(atlas, surah = 1, ayah = 1)
        state.type("5")
        assertEquals(4, state.page)

        state.pick(MoveTarget.Juz(5))
        assertEquals(atlas.juzStartIndex(5), state.page)
        assertEquals(MoveTarget.Juz(5), state.target)

        state.pick(MoveTarget.Hizb(5))
        assertEquals(atlas.hizbStartIndex(5), state.page)
    }

    @Test
    fun editing_the_text_drops_the_old_choice() {
        val state = QuickMoveState(atlas(), surah = 1, ayah = 1)
        state.type("5")
        state.pick(MoveTarget.Juz(5))
        state.type("53:12")
        assertNull("a choice about «۵» means nothing for «۵۳:۱۲»", state.picked)
        assertEquals(MoveTarget.SurahAyah(53, 12), state.target)
    }

    @Test
    fun dragging_the_map_clears_the_text() {
        val atlas = atlas()
        val state = QuickMoveState(atlas, surah = 1, ayah = 1)
        state.type("نجم ۱۲")
        assertEquals("نجم ۱۲", state.query)

        state.scrubPage(300)
        assertEquals("", state.query)
        assertEquals(300, state.page)
        assertEquals(atlas.stop(300).surah, state.surah)
    }

    @Test
    fun dragging_the_ayah_ribbon_moves_the_page_too() {
        val atlas = atlas()
        val state = QuickMoveState(atlas, surah = 18, ayah = 1)
        state.scrubAyah(100)
        assertEquals(100, state.ayah)
        assertEquals(atlas.pageIndexOf(18, 100), state.page)
    }

    @Test
    fun an_unreadable_query_leaves_the_needle_where_it_was() {
        val state = QuickMoveState(atlas(), surah = 18, ayah = 10)
        val before = state.page
        state.type("کهف ۹۹۹")
        assertEquals(MoveProblem.AyahOutOfRange(18, 110), state.resolution.problem)
        assertNull(state.target)
        assertEquals("an impossible query must not move the map", before, state.page)
    }
}
