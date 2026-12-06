package no.nav.helse.sykepenger.medlemskap.infra.kafka

import com.github.navikt.tbd_libs.rapids_and_rivers.test_support.TestRapid
import no.nav.helse.sykepenger.medlemskap.application.PersonAvstemmingService
import no.nav.helse.sykepenger.medlemskap.domain.Medlemskapsstatus
import no.nav.helse.sykepenger.medlemskap.domain.MedlemskapsvurderingId
import no.nav.helse.sykepenger.medlemskap.infra.db.Database
import no.nav.helse.sykepenger.medlemskap.infra.db.DatabaseTest
import no.nav.helse.sykepenger.medlemskap.infra.db.Lagret
import no.nav.helse.sykepenger.medlemskap.infra.spleis.ISpleisClient
import no.nav.helse.sykepenger.medlemskap.infra.spleis.SpleisMedlemskapsvurdering
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

internal class PersonAvstemmingRiverTest : DatabaseTest() {
    private val transaksjon = Database.transaksjonProvider
    private val medlemskapsvurderingId = MedlemskapsvurderingId(UUID.randomUUID())
    private var spleisVurderinger = listOf(spleisVurdering(medlemskapsvurderingId))
    private var spleisFeil: IOException? = null
    private val rapid =
        TestRapid().apply {
            PersonAvstemmingRiver(
                rapidsConnection = this,
                personAvstemmingService =
                    PersonAvstemmingService(
                        transaksjonProvider = transaksjon,
                        spleisClient =
                            object : ISpleisClient {
                                override fun hentMedlemskapsvurderinger(fødselsnummer: String): List<SpleisMedlemskapsvurdering> {
                                    spleisFeil?.let { throw it }
                                    return spleisVurderinger
                                }
                            },
                    ),
            )
        }

    @Test
    fun `lagrer medlemskapsvurderinger ved person-avstemming`() {
        rapid.sendTestMessage(
            """
            {
              "@event_name": "person_avstemming",
              "@id": "${UUID.randomUUID()}",
              "fødselsnummer": "$FØDSELSNUMMER"
            }
            """.trimIndent(),
        )

        assertEquals(1, Lagret.antallVurderinger())
        assertEquals(
            FØDSELSNUMMER,
            Lagret
                .vurderinger()
                .single()
                .fødselsnummer,
        )
    }

    @Test
    fun `ignorerer andre hendelser`() {
        rapid.sendTestMessage(
            """
            {
              "@event_name": "annen-hendelse",
              "@id": "${UUID.randomUUID()}",
              "fødselsnummer": "$FØDSELSNUMMER"
            }
            """.trimIndent(),
        )

        assertEquals(0, Lagret.antallVurderinger())
    }

    @Test
    fun `hopper over person med vurderings-ID som tilhører en annen person`() {
        rapid.sendTestMessage(personAvstemming(FØDSELSNUMMER))
        val nyVurderingId = MedlemskapsvurderingId(UUID.randomUUID())
        spleisVurderinger = listOf(spleisVurdering(nyVurderingId), spleisVurdering(medlemskapsvurderingId))

        assertDoesNotThrow {
            rapid.sendTestMessage(personAvstemming(ET_ANNET_FØDSELSNUMMER))
        }

        assertEquals(1, Lagret.antallVurderinger())
        assertEquals(
            listOf(FØDSELSNUMMER),
            Lagret.vurderinger().map { it.fødselsnummer },
        )
        assertEquals(
            listOf(Lagret.Nedlasting(FØDSELSNUMMER, antallVurderinger = 1, antallHoppetOver = 0)),
            Lagret.nedlastinger(),
        )
    }

    @Test
    fun `videresender andre feil fra Spleis uten å lagre vurderinger`() {
        spleisFeil = IOException("Spleis er utilgjengelig")

        assertThrows(IOException::class.java) {
            rapid.sendTestMessage(personAvstemming(FØDSELSNUMMER))
        }

        assertEquals(0, Lagret.antallVurderinger())
        assertEquals(0, Lagret.nedlastinger().size)
    }

    private fun spleisVurdering(id: MedlemskapsvurderingId) =
        SpleisMedlemskapsvurdering.Spleis(
            medlemskapsvurderingId = id,
            opprettet = Instant.now(),
            skjæringstidspunkt = LocalDate.of(2026, 1, 1),
            status = Medlemskapsstatus.Ja,
        )

    private fun personAvstemming(fødselsnummer: String) =
        """
        {
          "@event_name": "person_avstemming",
          "@id": "${UUID.randomUUID()}",
          "fødselsnummer": "$fødselsnummer"
        }
        """.trimIndent()

    private companion object {
        const val FØDSELSNUMMER = "12029240045"
        const val ET_ANNET_FØDSELSNUMMER = "12029240046"
    }
}
