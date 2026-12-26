package app.nanalu.domain

import app.nanalu.domain.content.ContentCatalog
import app.nanalu.domain.content.ContentCategory
import app.nanalu.domain.content.EMERGENCY_NOTE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentCatalogTest {
    private val articles = ContentCatalog.articles

    @Test fun idsAreUniqueAndEveryArticleHasText() {
        assertEquals(articles.size, articles.map { it.id }.toSet().size)
        assertTrue(articles.all { it.title.isNotBlank() && it.summary.isNotBlank() && it.paragraphs.isNotEmpty() })
    }

    @Test fun scientificContentAlwaysCarriesVerifiableReferencesFR038() {
        articles.filter { it.category != ContentCategory.ABOUT }.forEach {
            assertTrue("${it.id} sem referências", it.references.isNotEmpty())
            assertTrue(it.references.all { r -> r.url.startsWith("https://") && r.title.isNotBlank() && r.source.isNotBlank() })
        }
    }

    @Test fun everyCategoryThatIsNotAboutHasContent() {
        ContentCategory.entries.forEach { c -> assertTrue("sem artigo em $c", articles.any { it.category == c }) }
    }

    @Test fun ageFilteringKeepsGeneralArticlesAndMatchesRanges() {
        val needs = ContentCatalog.byId("necessidades-4-12-meses")!!
        assertTrue(needs.appliesTo(4))
        assertTrue(needs.appliesTo(12))
        assertFalse(needs.appliesTo(3))
        assertFalse(needs.appliesTo(13))
        assertTrue(needs.appliesTo(null))
        assertTrue(ContentCatalog.byId("limites")!!.appliesTo(30))
    }

    @Test fun safeSleepDoesNotPromiseProtectionAndKeepsTheEmergencyGuidance() {
        val safe = ContentCatalog.byId("sono-seguro")!!
        val text = safe.paragraphs.joinToString(" ")
        assertTrue(text.contains("não previne"))
        assertTrue(text.contains("não a cama"))
        assertTrue(safe.paragraphs.contains(EMERGENCY_NOTE))
        assertFalse(text.contains("compartilhar a cama é seguro", ignoreCase = true))
    }

    @Test fun limitsArticleStatesTheAppIsNotAMedicalDevice() {
        val limits = ContentCatalog.byId("limites")!!.paragraphs.joinToString(" ")
        assertTrue(limits.contains("não é um dispositivo médico", ignoreCase = true))
        assertNotNull(ContentCatalog.byId("como-calculamos"))
        assertTrue(ContentCatalog.byId("como-calculamos")!!.paragraphs.joinToString(" ").contains("em validação"))
    }

    @Test fun needsArticlesKeepEachSourceRangeAsPublished() {
        assertTrue(ContentCatalog.byId("necessidades-0-3-meses")!!.paragraphs.joinToString(" ").contains("14 a 17 horas"))
        assertTrue(ContentCatalog.byId("necessidades-4-12-meses")!!.paragraphs.joinToString(" ").contains("12 a 16 horas"))
        val toddler = ContentCatalog.byId("necessidades-1-3-anos")!!.paragraphs.joinToString(" ")
        assertTrue(toddler.contains("11 a 14 horas"))
        assertTrue(toddler.contains("10 a 13 horas"))
    }
}
