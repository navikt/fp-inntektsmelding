package no.nav.foreldrepenger.inntektsmelding.inntektsmelding.lager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Set;

import jakarta.persistence.OptimisticLockException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import no.nav.foreldrepenger.inntektsmelding.database.JpaExtension;
import no.nav.foreldrepenger.inntektsmelding.forespørsel.lager.ForespørselEntitet;
import no.nav.foreldrepenger.inntektsmelding.forespørsel.lager.ForespørselRepository;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.EndringsårsakType;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.ForespørselType;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.InntektsmeldingStatus;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.Kildesystem;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.Ytelsetype;
import no.nav.foreldrepenger.inntektsmelding.typer.lager.AktørIdEntitet;
import no.nav.vedtak.felles.testutilities.db.EntityManagerAwareTest;
import no.nav.vedtak.konfig.Tid;

@ExtendWith(JpaExtension.class)
class InntektsmeldingRepositoryTest extends EntityManagerAwareTest {

    private InntektsmeldingRepository inntektsmeldingRepository;
    private ForespørselRepository forespørselRepository;

    @BeforeEach
    void setUp() {
        this.forespørselRepository = new ForespørselRepository(getEntityManager());
        this.inntektsmeldingRepository = new InntektsmeldingRepository(getEntityManager());
    }

    @ParameterizedTest
    @EnumSource(value = InntektsmeldingStatus.class, names = {"UTDATERT", "GODKJENT", "AVVIST"})
    void skal_avvise_utdatert_statusendring_og_lese_committet_status_ved_nytt_forsøk(InntektsmeldingStatus committetStatus) {
        var forespørsel = new ForespørselEntitet("999999999", LocalDate.now(), new AktørIdEntitet("9999999999999"),
            Ytelsetype.FORELDREPENGER, "123", LocalDate.now(), ForespørselType.BESTILT_AV_FAGSYSTEM);
        var inntektsmelding = InntektsmeldingEntitet.builder()
            .medAktørId(forespørsel.getAktørId())
            .medArbeidsgiverIdent(forespørsel.getOrganisasjonsnummer())
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medStartDato(LocalDate.now())
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medForespørsel(forespørsel)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .medStatus(InntektsmeldingStatus.VENTER_VURDERING)
            .build();
        var uuid = inntektsmelding.getUuid();
        var emf = getEntityManager().getEntityManagerFactory();

        try (var førsteEm = emf.createEntityManager(); var utdatertEm = emf.createEntityManager()) {
            var førsteRepository = new InntektsmeldingRepository(førsteEm);
            var utdatertRepository = new InntektsmeldingRepository(utdatertEm);
            try {
                førsteEm.getTransaction().begin();
                new ForespørselRepository(førsteEm).lagreForespørsel(forespørsel);
                førsteRepository.lagreInntektsmelding(inntektsmelding);
                førsteEm.getTransaction().commit();
                førsteEm.clear();

                utdatertEm.getTransaction().begin();
                assertThat(utdatertRepository.finnInntektsmelding(uuid).orElseThrow().getStatus())
                    .isEqualTo(InntektsmeldingStatus.VENTER_VURDERING);

                førsteEm.getTransaction().begin();
                førsteRepository.oppdaterStatusTilInntektsmelding(uuid, committetStatus);
                førsteEm.getTransaction().commit();

                var utdatertStatus = committetStatus == InntektsmeldingStatus.GODKJENT
                    ? InntektsmeldingStatus.AVVIST : InntektsmeldingStatus.GODKJENT;
                assertThatThrownBy(() -> utdatertRepository.oppdaterStatusTilInntektsmelding(uuid, utdatertStatus))
                    .isInstanceOf(OptimisticLockException.class);
                utdatertEm.getTransaction().rollback();
                utdatertEm.clear();

                utdatertEm.getTransaction().begin();
                var etterNyttForsøk = utdatertRepository.finnInntektsmelding(uuid).orElseThrow();
                assertThat(etterNyttForsøk.getStatus()).isEqualTo(committetStatus);
                utdatertEm.getTransaction().commit();
            } finally {
                if (førsteEm.getTransaction().isActive()) {
                    førsteEm.getTransaction().rollback();
                }
                if (utdatertEm.getTransaction().isActive()) {
                    utdatertEm.getTransaction().rollback();
                }
            }
        } finally {
            try (var ryddingEm = emf.createEntityManager()) {
                ryddingEm.getTransaction().begin();
                new InntektsmeldingRepository(ryddingEm).finnInntektsmelding(uuid).ifPresent(ryddingEm::remove);
                ryddingEm.flush();
                new ForespørselRepository(ryddingEm).hentForespørsel(forespørsel.getUuid()).ifPresent(ryddingEm::remove);
                ryddingEm.getTransaction().commit();
            }
        }
    }

    @Test
    void skal_lagre_inntektsmelding() {
        // Arrange
        var forespørselEntitet = lagreForespørsel("9999999999999", "999999999", Ytelsetype.FORELDREPENGER);
        var førLagring = InntektsmeldingEntitet.builder()
            .medAktørId(new AktørIdEntitet("9999999999999"))
            .medKontaktperson(new KontaktpersonEntitet("Testy test", "999999999"))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medForespørsel(forespørselEntitet)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medStartDato(LocalDate.now())
            .medArbeidsgiverIdent("999999999")
            .build();

        // Act
        inntektsmeldingRepository.lagreInntektsmelding(førLagring);
        var etterLagring = inntektsmeldingRepository.finnInntektsmelding(førLagring.getUuid());

        // Assert
        assertThat(etterLagring).isPresent();
        assertThat(etterLagring.get().getKontaktperson().getTelefonnummer()).isEqualTo(førLagring.getKontaktperson().getTelefonnummer());
        assertThat(etterLagring.get().getKontaktperson().getNavn()).isEqualTo(førLagring.getKontaktperson().getNavn());
        assertThat(etterLagring.get().getMånedInntekt()).isEqualByComparingTo(førLagring.getMånedInntekt());
        assertThat(etterLagring.get().getArbeidsgiverIdent()).isEqualTo(førLagring.getArbeidsgiverIdent());
        assertThat(etterLagring.get().getAktørId()).isEqualTo(førLagring.getAktørId());
        assertThat(etterLagring.get().getStartDato()).isEqualTo(førLagring.getStartDato());
        assertThat(etterLagring.get().getYtelsetype()).isEqualTo(førLagring.getYtelsetype());
    }

    @Test
    void skal_lagre_inntektsmelding_med_refusjon() {
        // Arrange
        var forespørselEntitet = lagreForespørsel("9999999999999", "999999999", Ytelsetype.FORELDREPENGER);
        var startdato = LocalDate.now();
        var førLagring = InntektsmeldingEntitet.builder()
            .medAktørId(new AktørIdEntitet("9999999999999"))
            .medKontaktperson(new KontaktpersonEntitet("Testy test", "999999999"))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medMånedRefusjon(BigDecimal.valueOf(4000))
            .medRefusjonOpphørsdato(Tid.TIDENES_ENDE)
            .medStartDato(startdato)
            .medRefusjonsendringer(Collections.singletonList(new RefusjonsendringEntitet(startdato.plusDays(3), BigDecimal.valueOf(2000))))
            .medArbeidsgiverIdent("999999999")
            .medForespørsel(forespørselEntitet)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .build();

        // Act
        inntektsmeldingRepository.lagreInntektsmelding(førLagring);
        var etterLagring = inntektsmeldingRepository.finnInntektsmelding(førLagring.getUuid());

        // Assert
        assertThat(etterLagring).isPresent();
        assertThat(etterLagring.get().getKontaktperson().getTelefonnummer()).isEqualTo(førLagring.getKontaktperson().getTelefonnummer());
        assertThat(etterLagring.get().getKontaktperson().getNavn()).isEqualTo(førLagring.getKontaktperson().getNavn());
        assertThat(etterLagring.get().getMånedInntekt()).isEqualByComparingTo(førLagring.getMånedInntekt());
        assertThat(etterLagring.get().getArbeidsgiverIdent()).isEqualTo(førLagring.getArbeidsgiverIdent());
        assertThat(etterLagring.get().getAktørId()).isEqualTo(førLagring.getAktørId());
        assertThat(etterLagring.get().getStartDato()).isEqualTo(førLagring.getStartDato());
        assertThat(etterLagring.get().getYtelsetype()).isEqualTo(førLagring.getYtelsetype());
        assertThat(etterLagring.get().getOpphørsdatoRefusjon()).isEqualTo(førLagring.getOpphørsdatoRefusjon());
        assertThat(etterLagring.get().getMånedRefusjon()).isEqualByComparingTo(førLagring.getMånedRefusjon());
        assertThat(etterLagring.get().getRefusjonsendringer()).hasSize(1);
        assertThat(etterLagring.get().getRefusjonsendringer().getFirst().getFom()).isEqualTo(førLagring.getRefusjonsendringer().getFirst().getFom());
        assertThat(etterLagring.get().getRefusjonsendringer().getFirst().getRefusjonPrMnd()).isEqualByComparingTo(førLagring.getRefusjonsendringer()
            .getFirst()
            .getRefusjonPrMnd());
    }

    @Test
    void skal_lagre_inntektsmelding_med_endringsårsaker() {
        // Arrange
        var forespørselEntitet = lagreForespørsel("9999999999999", "999999999", Ytelsetype.FORELDREPENGER);
        var endring = EndringsårsakEntitet.builder()
            .medÅrsak(EndringsårsakType.TARIFFENDRING)
            .medFom(LocalDate.now())
            .medBleKjentFra(LocalDate.now().plusDays(10))
            .build();
        var førLagring = InntektsmeldingEntitet.builder()
            .medAktørId(new AktørIdEntitet("9999999999999"))
            .medKontaktperson(new KontaktpersonEntitet("Testy test", "999999999"))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medMånedRefusjon(BigDecimal.valueOf(4000))
            .medRefusjonOpphørsdato(Tid.TIDENES_ENDE)
            .medStartDato(LocalDate.now())
            .medEndringsårsaker(Collections.singletonList(endring))
            .medArbeidsgiverIdent("999999999")
            .medForespørsel(forespørselEntitet)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .build();

        // Act
        inntektsmeldingRepository.lagreInntektsmelding(førLagring);
        var etterLagring = inntektsmeldingRepository.finnInntektsmelding(førLagring.getUuid());

        // Assert
        assertThat(etterLagring).isPresent();
        assertThat(etterLagring.get().getKontaktperson().getTelefonnummer()).isEqualTo(førLagring.getKontaktperson().getTelefonnummer());
        assertThat(etterLagring.get().getKontaktperson().getNavn()).isEqualTo(førLagring.getKontaktperson().getNavn());
        assertThat(etterLagring.get().getMånedInntekt()).isEqualByComparingTo(førLagring.getMånedInntekt());
        assertThat(etterLagring.get().getArbeidsgiverIdent()).isEqualTo(førLagring.getArbeidsgiverIdent());
        assertThat(etterLagring.get().getAktørId()).isEqualTo(førLagring.getAktørId());
        assertThat(etterLagring.get().getStartDato()).isEqualTo(førLagring.getStartDato());
        assertThat(etterLagring.get().getYtelsetype()).isEqualTo(førLagring.getYtelsetype());
        assertThat(etterLagring.get().getOpphørsdatoRefusjon()).isEqualTo(førLagring.getOpphørsdatoRefusjon());
        assertThat(etterLagring.get().getMånedRefusjon()).isEqualByComparingTo(førLagring.getMånedRefusjon());
        assertThat(etterLagring.get().getEndringsårsaker()).hasSize(1);
        assertThat(etterLagring.get().getEndringsårsaker().getFirst().getÅrsak()).isEqualTo(EndringsårsakType.TARIFFENDRING);
        assertThat(etterLagring.get().getEndringsårsaker().getFirst().getFom().orElse(null)).isEqualTo(LocalDate.now());
        assertThat(etterLagring.get().getEndringsårsaker().getFirst().getBleKjentFom().orElse(null)).isEqualTo(LocalDate.now().plusDays(10));
    }


    @Test
    void skal_hente_siste_inntektsmelding() {
        // Arrange
        var aktørId = new AktørIdEntitet("9999999999999");
        var arbeidsgiverIdent = "999999999";
        var startDato = LocalDate.now();
        var forespørselEntitet = lagreForespørsel("9999999999999", arbeidsgiverIdent, Ytelsetype.FORELDREPENGER);

        var im1 = InntektsmeldingEntitet.builder()
            .medAktørId(aktørId)
            .medKontaktperson(new KontaktpersonEntitet("Første", "999999999"))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medMånedRefusjon(BigDecimal.valueOf(4000))
            .medRefusjonOpphørsdato(Tid.TIDENES_ENDE)
            .medStartDato(startDato)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .medArbeidsgiverIdent(arbeidsgiverIdent)
            .medOpprettetTidspunkt(LocalDateTime.now().plusDays(1))
            .medForespørsel(forespørselEntitet)
            .build();

        var im2 = InntektsmeldingEntitet.builder()
            .medAktørId(aktørId)
            .medKontaktperson(new KontaktpersonEntitet("Andre", "999999999"))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medMånedRefusjon(BigDecimal.valueOf(4000))
            .medRefusjonOpphørsdato(Tid.TIDENES_ENDE)
            .medStartDato(startDato)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .medForespørsel(forespørselEntitet)
            .medRefusjonsendringer(Collections.singletonList(new RefusjonsendringEntitet(startDato.plusDays(10), BigDecimal.valueOf(2000))))
            .medArbeidsgiverIdent(arbeidsgiverIdent)
            .medOpprettetTidspunkt(LocalDateTime.now().plusDays(2))
            .build();

        // Act
        inntektsmeldingRepository.lagreInntektsmelding(im1);
        inntektsmeldingRepository.lagreInntektsmelding(im2);

        var etterLagring = inntektsmeldingRepository.hentInntektsmeldingerSortertNyesteFørst(aktørId, arbeidsgiverIdent, startDato, Ytelsetype.FORELDREPENGER).getFirst();

        // Assert
        assertThat(etterLagring).isNotNull();
        assertThat(etterLagring.getKontaktperson().getNavn()).isEqualTo(im2.getKontaktperson().getNavn());
    }

    @Test
    void skal_hente_alle_im_for_forespørsel() {
        // Arrange
        var aktørId = new AktørIdEntitet("9999999999999");
        var arbeidsgiverIdent = "999999999";
        var startDato = LocalDate.now();
        var forespørselEntitet = lagreForespørsel("9999999999999", arbeidsgiverIdent, Ytelsetype.FORELDREPENGER);

        var im1 = InntektsmeldingEntitet.builder()
            .medAktørId(aktørId)
            .medKontaktperson(new KontaktpersonEntitet("Første", "999999999"))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medMånedRefusjon(BigDecimal.valueOf(4000))
            .medRefusjonOpphørsdato(Tid.TIDENES_ENDE)
            .medStartDato(startDato)
            .medRefusjonsendringer(Collections.singletonList(new RefusjonsendringEntitet(startDato.plusDays(10), BigDecimal.valueOf(2000))))
            .medArbeidsgiverIdent(arbeidsgiverIdent)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .medForespørsel(forespørselEntitet)
            .medOpprettetTidspunkt(LocalDateTime.now().plusDays(1))
            .build();

        var im2 = InntektsmeldingEntitet.builder()
            .medAktørId(new AktørIdEntitet("1234567891111"))
            .medKontaktperson(new KontaktpersonEntitet("Andre", "999999999"))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medMånedRefusjon(BigDecimal.valueOf(4000))
            .medRefusjonOpphørsdato(Tid.TIDENES_ENDE)
            .medStartDato(startDato)
            .medRefusjonsendringer(Collections.singletonList(new RefusjonsendringEntitet(startDato.plusDays(10), BigDecimal.valueOf(2000))))
            .medArbeidsgiverIdent(arbeidsgiverIdent)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .medForespørsel(forespørselEntitet)
            .medOpprettetTidspunkt(LocalDateTime.now().plusDays(2))
            .build();

        var im3 = InntektsmeldingEntitet.builder()
            .medAktørId(aktørId)
            .medKontaktperson(new KontaktpersonEntitet("Tredje", "999999999"))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medMånedRefusjon(BigDecimal.valueOf(4000))
            .medRefusjonOpphørsdato(Tid.TIDENES_ENDE)
            .medStartDato(startDato)
            .medRefusjonsendringer(Collections.singletonList(new RefusjonsendringEntitet(startDato.plusDays(10), BigDecimal.valueOf(2000))))
            .medArbeidsgiverIdent(arbeidsgiverIdent)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .medForespørsel(forespørselEntitet)
            .medOpprettetTidspunkt(LocalDateTime.now().plusDays(3))
            .build();

        var im4 = InntektsmeldingEntitet.builder()
            .medAktørId(aktørId)
            .medKontaktperson(new KontaktpersonEntitet("Fjerde", "999999999"))
            .medYtelsetype(Ytelsetype.SVANGERSKAPSPENGER)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medMånedRefusjon(BigDecimal.valueOf(4000))
            .medRefusjonOpphørsdato(Tid.TIDENES_ENDE)
            .medStartDato(startDato)
            .medRefusjonsendringer(Collections.singletonList(new RefusjonsendringEntitet(startDato.plusDays(10), BigDecimal.valueOf(2000))))
            .medArbeidsgiverIdent(arbeidsgiverIdent)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .medForespørsel(forespørselEntitet)
            .medOpprettetTidspunkt(LocalDateTime.now().plusDays(4))
            .build();

        // Act
        inntektsmeldingRepository.lagreInntektsmelding(im1);
        inntektsmeldingRepository.lagreInntektsmelding(im2);
        inntektsmeldingRepository.lagreInntektsmelding(im3);
        inntektsmeldingRepository.lagreInntektsmelding(im4);

        var etterLagring = inntektsmeldingRepository.hentInntektsmeldingerSortertNyesteFørst(aktørId, arbeidsgiverIdent, startDato, Ytelsetype.FORELDREPENGER);

        // Assert
        assertThat(etterLagring).hasSize(2);
        assertThat(etterLagring.get(0).getKontaktperson().getNavn()).isEqualTo(im3.getKontaktperson().getNavn());
        assertThat(etterLagring.get(1).getKontaktperson().getNavn()).isEqualTo(im1.getKontaktperson().getNavn());
    }

    @Test
    void skal_hente_inntektsmelding_fra_uuid() {
        // Arrange
        var forespørselEntitet = lagreForespørsel("9999999999999", "999999999", Ytelsetype.FORELDREPENGER);
        var førLagring = InntektsmeldingEntitet.builder()
            .medAktørId(new AktørIdEntitet("9999999999999"))
            .medKontaktperson(new KontaktpersonEntitet("Testy test", "999999999"))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medStartDato(LocalDate.now())
            .medArbeidsgiverIdent("999999999")
            .medForespørsel(forespørselEntitet)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .build();

        var uuid = førLagring.getUuid();
        // Act
        inntektsmeldingRepository.lagreInntektsmelding(førLagring);
        var etterLagring = inntektsmeldingRepository.finnInntektsmelding(uuid);

        // Assert
        assertThat(etterLagring).isPresent();
    }

    @Test
    void skal_hente_inntektsmelding_for_forespørsel() {
        // Arrange
        var forespørsel = lagreForespørsel("9999999999999", "999999999", Ytelsetype.FORELDREPENGER);
        var annenForespørsel = lagreForespørsel("8888888888888", "888888888", Ytelsetype.FORELDREPENGER);
        var forventetInntektsmelding = InntektsmeldingEntitet.builder()
            .medAktørId(new AktørIdEntitet("9999999999999"))
            .medKontaktperson(new KontaktpersonEntitet("Testy test", "999999999"))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medStartDato(LocalDate.now())
            .medArbeidsgiverIdent("999999999")
            .medForespørsel(forespørsel)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .build();
        var annenInntektsmelding = InntektsmeldingEntitet.builder()
            .medAktørId(new AktørIdEntitet("8888888888888"))
            .medKontaktperson(new KontaktpersonEntitet("Annen test", "888888888"))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medMånedInntekt(BigDecimal.valueOf(5000))
            .medStartDato(LocalDate.now())
            .medArbeidsgiverIdent("888888888")
            .medForespørsel(annenForespørsel)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .build();
        var forventetUuid = forventetInntektsmelding.getUuid();
        inntektsmeldingRepository.lagreInntektsmelding(forventetInntektsmelding);
        inntektsmeldingRepository.lagreInntektsmelding(annenInntektsmelding);
        getEntityManager().clear();

        // Act
        var resultat = inntektsmeldingRepository.hentInntektsmeldingerForForespørsel(forespørsel);

        // Assert
        assertThat(resultat).hasSize(1);
        assertThat(resultat.getFirst().getUuid()).isEqualTo(forventetUuid);
        assertThat(resultat.getFirst().getForespørsel().orElseThrow().getId()).isEqualTo(forespørsel.getId());
    }

    @Test
    void skal_filtrere_kun_på_orgnr() {
        var orgnr = "999999999";
        var annetOrgnr = "888888888";
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.FORELDREPENGER);
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.SVANGERSKAPSPENGER);
        lagreInntektsmelding("9999999999999", annetOrgnr, Ytelsetype.FORELDREPENGER);

        var resultat = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, null, null, null, null, null, null);

        assertThat(resultat).hasSize(2);
    }

    @Test
    void skal_filtrere_på_orgnr_og_ytelsetype() {
        var orgnr = "999999999";
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.FORELDREPENGER);
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.SVANGERSKAPSPENGER);

        var resultat = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, null, Ytelsetype.SVANGERSKAPSPENGER, null, null, null, null);

        assertThat(resultat).hasSize(1);
        assertThat(resultat.getFirst().getYtelsetype()).isEqualTo(Ytelsetype.SVANGERSKAPSPENGER);
    }

    @Test
    void skal_filtrere_på_orgnr_og_aktørId() {
        var orgnr = "999999999";
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.FORELDREPENGER);
        lagreInntektsmelding("8888888888888", orgnr, Ytelsetype.FORELDREPENGER);
        lagreInntektsmelding("8888888888888", orgnr, Ytelsetype.SVANGERSKAPSPENGER);

        var resultat = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, new AktørIdEntitet("8888888888888"), null, null, null, null,
            null);

        assertThat(resultat).hasSize(2);
    }

    @Test
    void skal_filtrere_på_datointerval() {
        var orgnr = "999999999";
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.FORELDREPENGER);
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.SVANGERSKAPSPENGER);

        var resultat = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, null, null,
            Tid.TIDENES_BEGYNNELSE, Tid.TIDENES_ENDE, null, null);

        assertThat(resultat).hasSize(2);
    }

    @Test
    void skal_returnere_tomt_når_datointerval_ikke_treffer() {
        var orgnr = "999999999";
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.FORELDREPENGER);

        var resultat = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, null, null,
            LocalDate.now().plusDays(7), Tid.TIDENES_ENDE, null, null);

        assertThat(resultat).isEmpty();
    }

    @Test
    void skal_filtrere_med_kun_fom_dato() {
        var orgnr = "999999999";
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.FORELDREPENGER);

        var resultat = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, null, null,
            Tid.TIDENES_BEGYNNELSE, null, null, null);

        assertThat(resultat).hasSize(1);
    }
    @Test
    void skal_sette_unikt_loepe_nummer_ved_lagring() {
        var orgnr = "999999999";
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.FORELDREPENGER);
        lagreInntektsmelding("8888888888888", orgnr, Ytelsetype.FORELDREPENGER);
        lagreInntektsmelding("7777777777777", orgnr, Ytelsetype.SVANGERSKAPSPENGER);

        var resultat = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, null, null, null, null, null, null);

        assertThat(resultat).hasSize(3)
            .allSatisfy(im -> assertThat(im.getLøpenummer()).isNotNull())
            .extracting(InntektsmeldingEntitet::getLøpenummer)
            .doesNotHaveDuplicates();
    }

    @Test
    void skal_beholde_loepe_nummer_ved_gjentatt_lagring() {
        var inntektsmelding = lagInntektsmeldingEntitet("999999999", Ytelsetype.FORELDREPENGER, LocalDateTime.now());
        inntektsmeldingRepository.lagreInntektsmelding(inntektsmelding);
        var opprinneligLøpenummer = inntektsmelding.getLøpenummer();
        assertThat(opprinneligLøpenummer).isNotNull();

        inntektsmeldingRepository.lagreInntektsmelding(inntektsmelding);

        assertThat(inntektsmelding.getLøpenummer()).isEqualTo(opprinneligLøpenummer);
        getEntityManager().clear();
        var hentet = inntektsmeldingRepository.finnInntektsmelding(inntektsmelding.getUuid()).orElseThrow();
        assertThat(hentet.getLøpenummer()).isEqualTo(opprinneligLøpenummer);
    }

    @Test
    void skal_avvise_endring_av_tildelt_loepe_nummer() {
        var inntektsmelding = new InntektsmeldingEntitet();
        inntektsmelding.setLøpenummer(1000L);

        assertThatThrownBy(() -> inntektsmelding.setLøpenummer(1001L))
            .isInstanceOf(IllegalStateException.class);

        assertThat(inntektsmelding.getLøpenummer()).isEqualTo(1000L);
    }

    @Test
    void skal_tillate_gjentatt_tildeling_av_samme_loepe_nummer() {
        var inntektsmelding = new InntektsmeldingEntitet();
        inntektsmelding.setLøpenummer(1000L);

        inntektsmelding.setLøpenummer(1000L);

        assertThat(inntektsmelding.getLøpenummer()).isEqualTo(1000L);
    }

    @Test
    void skal_filtrere_på_loepenr_større_enn_fraLoepenr() {
        var orgnr = "999999999";
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.FORELDREPENGER);
        lagreInntektsmelding("8888888888888", orgnr, Ytelsetype.FORELDREPENGER);
        lagreInntektsmelding("8888888888888", orgnr, Ytelsetype.SVANGERSKAPSPENGER);

        var lavesteLøpenummer = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, null, null, null, null, null, null).stream()
            .map(InntektsmeldingEntitet::getLøpenummer)
            .min(Long::compareTo)
            .orElseThrow();


        var resultat = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, new AktørIdEntitet("8888888888888"), null, null, null, lavesteLøpenummer,
            null);

        assertThat(resultat).hasSize(2);
        assertThat(resultat.stream().noneMatch(im -> im.getLøpenummer() <= lavesteLøpenummer)).isTrue();
    }

    @Test
    void skal_sortere_stigende_på_loepe_nummer_uavhengig_av_opprettet_tidspunkt() {
        var orgnr = "999999999";
        var im1 = lagInntektsmeldingEntitet(orgnr, Ytelsetype.FORELDREPENGER, LocalDateTime.now());
        var im2 = lagInntektsmeldingEntitet(orgnr, Ytelsetype.FORELDREPENGER, LocalDateTime.now().minusDays(2));
        inntektsmeldingRepository.lagreInntektsmelding(im1);
        inntektsmeldingRepository.lagreInntektsmelding(im2);

        var resultat = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, null, null, null, null, null, null);

        assertThat(resultat).hasSize(2);
        assertThat(resultat.getFirst().getLøpenummer()).isLessThan(resultat.getLast().getLøpenummer());
        assertThat(resultat.getFirst().getUuid()).isEqualTo(im1.getUuid());
    }

    @Test
    void skal_filtrere_bort_inntektsmeldinger_overstyrt_av_saksbehandler_med_kildesystem_fpsak() {
        var orgnr = "999999999";
        lagreInntektsmelding("9999999999999", orgnr, Ytelsetype.FORELDREPENGER);
        lagreOverstyrtInntektsmeldingUtenForespørsel("9999999999999", orgnr);

        var resultat = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, null, null, null, null, null, null);

        assertThat(resultat).hasSize(1);
        assertThat(resultat.getFirst().getKildesystem()).isNotEqualTo(Kildesystem.FPSAK);
    }

    @Test
    void skal_filtrere_på_statuser() {
        var orgnr = "999999999";
        lagreInntektsmeldingMedStatus(orgnr, InntektsmeldingStatus.GODKJENT);
        lagreInntektsmeldingMedStatus(orgnr, InntektsmeldingStatus.AVVIST);
        lagreInntektsmeldingMedStatus(orgnr, InntektsmeldingStatus.VENTER_VURDERING);
        lagreInntektsmeldingMedStatus(orgnr, InntektsmeldingStatus.UTDATERT);

        var resultat = inntektsmeldingRepository.hentInntektsmeldingerFraFilter(orgnr, null, null, null, null, null,
            Set.of(InntektsmeldingStatus.UTDATERT, InntektsmeldingStatus.VENTER_VURDERING));

        assertThat(resultat).extracting(InntektsmeldingEntitet::getStatus)
            .containsExactlyInAnyOrder(InntektsmeldingStatus.UTDATERT, InntektsmeldingStatus.VENTER_VURDERING);
    }

    private void lagreInntektsmeldingMedStatus(String orgnr, InntektsmeldingStatus status) {
        var entitet = lagInntektsmeldingEntitet(orgnr, Ytelsetype.FORELDREPENGER, LocalDateTime.now());
        entitet.setInntektsmeldingStatus(status);
        inntektsmeldingRepository.lagreInntektsmelding(entitet);
    }

    private void lagreInntektsmelding(String aktørId, String orgnr, Ytelsetype ytelsetype) {
        var entitet = InntektsmeldingEntitet.builder()
            .medAktørId(new AktørIdEntitet(aktørId))
            .medKontaktperson(new KontaktpersonEntitet("Test", "999999999"))
            .medYtelsetype(ytelsetype)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medStartDato(LocalDate.now())
            .medArbeidsgiverIdent(orgnr)
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .medForespørsel(lagreForespørsel(aktørId, orgnr, ytelsetype))
            .build();
        inntektsmeldingRepository.lagreInntektsmelding(entitet);
    }

    private InntektsmeldingEntitet lagInntektsmeldingEntitet(String orgnr, Ytelsetype ytelsetype, LocalDateTime opprettetTidspunkt) {
        var aktørId = "9999999999999";
        return InntektsmeldingEntitet.builder()
            .medAktørId(new AktørIdEntitet(aktørId))
            .medKontaktperson(new KontaktpersonEntitet("Test", "999999999"))
            .medYtelsetype(ytelsetype)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medStartDato(LocalDate.now())
            .medArbeidsgiverIdent(orgnr)
            .medForespørsel(lagreForespørsel(aktørId, orgnr, ytelsetype))
            .medKildesystem(Kildesystem.ARBEIDSGIVERPORTAL)
            .medOpprettetTidspunkt(opprettetTidspunkt)
            .build();
    }

    private ForespørselEntitet lagreForespørsel(String aktørId, String orgnr, Ytelsetype ytelsetype) {
        var forespørselEntitet = new ForespørselEntitet(orgnr,
            LocalDate.now(),
            new AktørIdEntitet(aktørId),
            ytelsetype,
            "123",
            LocalDate.now(),
            ForespørselType.BESTILT_AV_FAGSYSTEM);
        forespørselRepository.lagreForespørsel(forespørselEntitet);
        return forespørselEntitet;
    }

    private void lagreOverstyrtInntektsmeldingUtenForespørsel(String aktørId, String orgnr) {
        var entitet = InntektsmeldingEntitet.builder()
            .medAktørId(new AktørIdEntitet(aktørId))
            .medYtelsetype(Ytelsetype.FORELDREPENGER)
            .medMånedInntekt(BigDecimal.valueOf(4000))
            .medStartDato(LocalDate.now())
            .medArbeidsgiverIdent(orgnr)
            .medKildesystem(Kildesystem.FPSAK)
            .medOpprettetAv("Z999999")
            .build();
        inntektsmeldingRepository.lagreInntektsmelding(entitet);
    }

}
