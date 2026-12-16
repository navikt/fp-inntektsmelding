package no.nav.foreldrepenger.inntektsmelding.imdialog.tjenester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import no.nav.foreldrepenger.inntektsmelding.inntektsmelding.FellesGrunnlagTjeneste;

import org.assertj.core.api.AssertionsForClassTypes;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import no.nav.foreldrepenger.inntektsmelding.forespørsel.lager.ForespørselEntitet;
import no.nav.foreldrepenger.inntektsmelding.forespørsel.tjenester.ForespørselBehandlingTjeneste;
import no.nav.foreldrepenger.inntektsmelding.forespørsel.tjenester.ForespørselDtoMapper;
import no.nav.foreldrepenger.inntektsmelding.imdialog.rest.InntektsmeldingDialogDto;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.aareg.Arbeidsforhold;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.aareg.ArbeidsforholdTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.aareg.ArbeidstakerTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.inntektskomponent.InntektTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.inntektskomponent.Inntektsopplysninger;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.organisasjon.Organisasjon;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.organisasjon.OrganisasjonTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.PersonIdent;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.PersonInfo;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.PersonTjeneste;
import no.nav.foreldrepenger.inntektsmelding.server.exceptions.InntektsmeldingException;
import no.nav.foreldrepenger.inntektsmelding.typer.domene.Arbeidsgiver;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.ArbeidsforholdType;
import no.nav.foreldrepenger.inntektsmelding.typer.dto.MånedslønnStatus;
import no.nav.foreldrepenger.inntektsmelding.typer.dto.YtelseTypeDto;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.ForespørselType;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.Ytelsetype;
import no.nav.foreldrepenger.inntektsmelding.typer.lager.AktørIdEntitet;
import no.nav.vedtak.konfig.Tid;
import no.nav.vedtak.sikkerhet.kontekst.IdentType;
import no.nav.vedtak.sikkerhet.kontekst.KontekstHolder;
import no.nav.vedtak.sikkerhet.kontekst.RequestKontekst;
import no.nav.vedtak.sikkerhet.oidc.config.OpenIDProvider;
import no.nav.vedtak.sikkerhet.oidc.token.OpenIDToken;
import no.nav.vedtak.sikkerhet.oidc.token.TokenString;

@ExtendWith(MockitoExtension.class)
class GrunnlagDtoTjenesteTest {
    private static final String INNMELDER_UID = "12324312345";

    @Mock
    private ForespørselBehandlingTjeneste forespørselBehandlingTjeneste;
    @Mock
    private PersonTjeneste personTjeneste;
    @Mock
    private OrganisasjonTjeneste organisasjonTjeneste;
    @Mock
    private InntektTjeneste inntektTjeneste;
    @Mock
    private ArbeidstakerTjeneste arbeidstakerTjeneste;
    @Mock
    ArbeidsforholdTjeneste arbeidsforholdTjeneste;
    @Mock
    FellesGrunnlagTjeneste fellesGrunnlagTjeneste;
    @Mock

    private GrunnlagDtoTjeneste grunnlagDtoTjeneste;

    @BeforeAll
    static void beforeAll() {
        KontekstHolder.setKontekst(RequestKontekst.forRequest(INNMELDER_UID, "kompakt", IdentType.EksternBruker,
            new OpenIDToken(OpenIDProvider.TOKENX, new TokenString("token")), UUID.randomUUID(), Set.of()));
    }

    @AfterAll
    static void afterAll() {
        KontekstHolder.fjernKontekst();
    }

    @BeforeEach
    void setUp() {
        grunnlagDtoTjeneste = new GrunnlagDtoTjeneste(forespørselBehandlingTjeneste, personTjeneste,
            organisasjonTjeneste, inntektTjeneste, arbeidstakerTjeneste, arbeidsforholdTjeneste, fellesGrunnlagTjeneste);
    }

    @Test
    void skal_lage_DialogDto() {
        // Arrange
        var uuid = UUID.randomUUID();
        var orgnr = "999999999";
        var stp = LocalDate.now();
        var forespørsel = new ForespørselEntitet(orgnr,
            stp,
            new AktørIdEntitet("9999999999999"),
            Ytelsetype.FORELDREPENGER,
            "123",
            stp,
            ForespørselType.BESTILT_AV_FAGSYSTEM);
        when(forespørselBehandlingTjeneste.hentForespørsel(uuid)).thenReturn(ForespørselDtoMapper.mapFraEntitet(forespørsel));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(forespørsel.getOrganisasjonsnummer()))).thenReturn(
            new Organisasjon("Bedriften", forespørsel.getOrganisasjonsnummer()));
        var personIdent = new PersonIdent("12121212122");
        when(personTjeneste.hentPersonInfoFraAktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(forespørsel.getAktørId().getAktørId()), forespørsel.getYtelseType())).thenReturn(
            new PersonInfo("Navn", null, "Navnesen", personIdent, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(forespørsel.getAktørId().getAktørId()), stp, null, null));
        var innsenderNavn = "Ine";
        var innsenderEtternavn = "Sender";
        var innsenderTelefonnummer = "+4711111111";
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), forespørsel.getYtelseType())).thenReturn(
            new PersonInfo(innsenderNavn, null, innsenderEtternavn, new PersonIdent(INNMELDER_UID), null, stp, innsenderTelefonnummer, null));

        var inntekt1 = new Inntektsopplysninger.InntektMåned(BigDecimal.valueOf(52000), YearMonth.of(2024, 3), MånedslønnStatus.BRUKT_I_GJENNOMSNITT);
        var inntekt2 = new Inntektsopplysninger.InntektMåned(BigDecimal.valueOf(52000), YearMonth.of(2024, 4), MånedslønnStatus.BRUKT_I_GJENNOMSNITT);
        var inntekt3 = new Inntektsopplysninger.InntektMåned(BigDecimal.valueOf(52000), YearMonth.of(2024, 5), MånedslønnStatus.BRUKT_I_GJENNOMSNITT);
        when(fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(any(), any(), any())).thenReturn(true);
        when(inntektTjeneste.hentInntekt(AktørId.fra(forespørsel.getAktørId().getAktørId()), stp, stp,
            Arbeidsgiver.fra(forespørsel.getOrganisasjonsnummer()), true)).thenReturn(new Inntektsopplysninger(BigDecimal.valueOf(52000),
            forespørsel.getOrganisasjonsnummer(),
            List.of(inntekt1, inntekt2, inntekt3)));

        // Act
        var imDialogDto = grunnlagDtoTjeneste.lagDialogDto(uuid);

        // Assert
        assertThat(imDialogDto.skjæringstidspunkt()).isEqualTo(forespørsel.getSkjæringstidspunkt().orElse(null));
        assertThat(imDialogDto.ytelse()).isEqualTo(YtelseTypeDto.FORELDREPENGER);

        assertThat(imDialogDto.person().aktørId()).isEqualTo(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(forespørsel.getAktørId().getAktørId()).getAktørId());
        assertThat(imDialogDto.person().fornavn()).isEqualTo("Navn");
        assertThat(imDialogDto.person().etternavn()).isEqualTo("Navnesen");

        assertThat(imDialogDto.arbeidsgiver().organisasjonNavn()).isEqualTo("Bedriften");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNummer()).isEqualTo(forespørsel.getOrganisasjonsnummer());

        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(stp);

        assertThat(imDialogDto.innsender().fornavn()).isEqualTo(innsenderNavn);
        assertThat(imDialogDto.innsender().etternavn()).isEqualTo(innsenderEtternavn);
        assertThat(imDialogDto.innsender().mellomnavn()).isNull();
        assertThat(imDialogDto.innsender().telefon()).isEqualTo(innsenderTelefonnummer);

        assertThat(imDialogDto.inntektsopplysninger().månedsinntekter()).hasSize(3);
        assertThat(imDialogDto.inntektsopplysninger().gjennomsnittLønn()).isEqualByComparingTo(BigDecimal.valueOf(52_000));
        assertThat(imDialogDto.inntektsopplysninger().månedsinntekter()).contains(
            new InntektsmeldingDialogDto.InntektsopplysningerDto.MånedsinntektDto(LocalDate.of(2024, 3, 1),
                LocalDate.of(2024, 3, 31),
                BigDecimal.valueOf(52_000),
                MånedslønnStatus.BRUKT_I_GJENNOMSNITT));
        assertThat(imDialogDto.inntektsopplysninger().månedsinntekter()).contains(
            new InntektsmeldingDialogDto.InntektsopplysningerDto.MånedsinntektDto(LocalDate.of(2024, 4, 1),
                LocalDate.of(2024, 4, 30),
                BigDecimal.valueOf(52_000),
                MånedslønnStatus.BRUKT_I_GJENNOMSNITT));
        assertThat(imDialogDto.inntektsopplysninger().månedsinntekter()).contains(
            new InntektsmeldingDialogDto.InntektsopplysningerDto.MånedsinntektDto(LocalDate.of(2024, 5, 1),
                LocalDate.of(2024, 5, 31),
                BigDecimal.valueOf(52_000),
                MånedslønnStatus.BRUKT_I_GJENNOMSNITT));
        assertThat(imDialogDto.ansettelsePerioder()).isEmpty();
    }

    @Test
    void skal_lage_dto_med_første_uttaksdato() {
        // Arrange
        var uuid = UUID.randomUUID();
        var stp = LocalDate.now();
        var orgnr = "999999999";
        var forespørsel = new ForespørselEntitet(orgnr,
            stp,
            new AktørIdEntitet("9999999999999"),
            Ytelsetype.FORELDREPENGER,
            "123",
            stp.plusDays(10), ForespørselType.BESTILT_AV_FAGSYSTEM);
        when(forespørselBehandlingTjeneste.hentForespørsel(uuid)).thenReturn(ForespørselDtoMapper.mapFraEntitet(forespørsel));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(forespørsel.getOrganisasjonsnummer()))).thenReturn(
            new Organisasjon("Bedriften", forespørsel.getOrganisasjonsnummer()));
        var personIdent = new PersonIdent("12121212122");
        when(personTjeneste.hentPersonInfoFraAktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(forespørsel.getAktørId().getAktørId()).getAktørId()), forespørsel.getYtelseType())).thenReturn(
            new PersonInfo("Navn", null, "Navnesen", personIdent, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(forespørsel.getAktørId().getAktørId()).getAktørId()), stp, null, null));
        var innsenderNavn = "Ine";
        var innsenderEtternavn = "Sender";
        var innsenderTelefonnummer = "+4711111111";
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), forespørsel.getYtelseType())).thenReturn(
            new PersonInfo(innsenderNavn, null, innsenderEtternavn, new PersonIdent(INNMELDER_UID), null, stp, innsenderTelefonnummer, null));
        when(fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(any(), any(), any())).thenReturn(true);
        when(inntektTjeneste.hentInntekt(AktørId.fra(forespørsel.getAktørId().getAktørId()), stp, stp,
            Arbeidsgiver.fra(forespørsel.getOrganisasjonsnummer()), true)).thenReturn(new Inntektsopplysninger(BigDecimal.valueOf(52000),
            forespørsel.getOrganisasjonsnummer(),
            List.of()));

        // Act
        var imDialogDto = grunnlagDtoTjeneste.lagDialogDto(uuid);

        // Assert
        assertThat(imDialogDto.skjæringstidspunkt()).isEqualTo(forespørsel.getSkjæringstidspunkt().orElse(null));
        assertThat(imDialogDto.ytelse()).isEqualTo(YtelseTypeDto.FORELDREPENGER);

        assertThat(imDialogDto.person().aktørId()).isEqualTo(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(forespørsel.getAktørId().getAktørId()).getAktørId());
        assertThat(imDialogDto.person().fornavn()).isEqualTo("Navn");
        assertThat(imDialogDto.person().etternavn()).isEqualTo("Navnesen");

        assertThat(imDialogDto.arbeidsgiver().organisasjonNavn()).isEqualTo("Bedriften");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNummer()).isEqualTo(forespørsel.getOrganisasjonsnummer());

        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(stp.plusDays(10));

        assertThat(imDialogDto.innsender().fornavn()).isEqualTo(innsenderNavn);
        assertThat(imDialogDto.innsender().etternavn()).isEqualTo(innsenderEtternavn);
        assertThat(imDialogDto.innsender().mellomnavn()).isNull();
        assertThat(imDialogDto.innsender().telefon()).isEqualTo(innsenderTelefonnummer);
    }

    @Test
    void skal_hente_arbeidsforhold_gitt_fnr() {
        // Arrange
        var fnr = new PersonIdent("11111111111");
        var førsteFraværsdag = LocalDate.now();
        var aktørId = new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId("9999999999999");
        var personInfo = new PersonInfo("Navn", "Mellomnavn", "Navnesen", fnr, aktørId, LocalDate.now(), null, null);
        var orgnr = "999999999";
        when(arbeidstakerTjeneste.finnSøkersArbeidsforholdSomArbeidsgiverHarTilgangTil(fnr, førsteFraværsdag)).thenReturn(List.of(new Arbeidsforhold(orgnr,
            new Arbeidsforhold.Ansettelsesperiode(LocalDate.now().minusMonths(2), Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(orgnr))).thenReturn(new Organisasjon("Bedriften", orgnr));
        // Act
        var response = grunnlagDtoTjeneste.finnArbeidsforholdForFnr(personInfo, førsteFraværsdag).orElse(null);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.fornavn()).isEqualTo("Navn");
        assertThat(response.mellomnavn()).isEqualTo("Mellomnavn");
        assertThat(response.etternavn()).isEqualTo("Navnesen");
        assertThat(response.arbeidsforhold()).hasSize(1);
        assertThat(response.arbeidsforhold().stream().toList().getFirst().organisasjonsnavn()).isEqualTo("Bedriften");
        assertThat(response.arbeidsforhold().stream().toList().getFirst().organisasjonsnummer()).isEqualTo(orgnr);
        assertThat(response.kjønn()).isNull();
    }

    @Test
    void skal_hente_personinfo_og_organisasjoner_arbeidsgiver_har_tilgang_til_gitt_fnr() {
        // Arrange
        var fnr = new PersonIdent("11111111111");
        var aktørId = new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId("9999999999999");
        var personInfo = new PersonInfo("Navn", "Mellomnavn", "Navnesen", fnr, aktørId, LocalDate.now(), null, null);
        var orgnr1 = Arbeidsgiver.fra("123456789");
        var orgnr2 = Arbeidsgiver.fra("987654321");
        var navn1 = "Organisasjon 1";
        var navn2 = "Organisasjon 2";
        when(arbeidstakerTjeneste.finnOrganisasjonerArbeidsgiverHarTilgangTil(fnr)).thenReturn(List.of(orgnr1, orgnr2));
        when(organisasjonTjeneste.finnOrganisasjonOptional(Arbeidsgiver.fra(orgnr1.orgnr()))).thenReturn(Optional.of(new Organisasjon(navn1, orgnr1.orgnr())));
        when(organisasjonTjeneste.finnOrganisasjonOptional(Arbeidsgiver.fra(orgnr2.orgnr()))).thenReturn(Optional.of(new Organisasjon(navn2, orgnr2.orgnr())));
        // Act
        var response = grunnlagDtoTjeneste.hentSøkerinfoOgOrganisasjonerArbeidsgiverHarTilgangTil(personInfo).orElse(null);

        // Assert
        assertThat(response).isNotNull();
        assertThat(response.fornavn()).isEqualTo("Ukjent");
        assertThat(response.mellomnavn()).isNull();
        assertThat(response.etternavn()).isEqualTo("Ukjent");
        assertThat(response.arbeidsforhold()).hasSize(2);
        assertThat(response.arbeidsforhold().stream()).anyMatch(o -> o.organisasjonsnavn().equals(navn1));
        assertThat(response.arbeidsforhold().stream()).anyMatch(o -> o.organisasjonsnavn().equals(navn2));
        assertThat(response.arbeidsforhold().stream()).anyMatch(o -> o.organisasjonsnummer().equals(orgnr1.orgnr()));
        assertThat(response.arbeidsforhold().stream()).anyMatch(o -> o.organisasjonsnummer().equals(orgnr2.orgnr()));
        assertThat(response.kjønn()).isEqualTo(PersonInfo.Kjønn.UKJENT);
    }

    @Test
    void skal_ikke_få_lov_å_sende_inn_hvis_ingen_eksisterende_forespørsler_for_personen_finnes() {
        // Arrange
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var eksForespørselDato = LocalDate.now().minusYears(4);
        var førsteFraværsdag = LocalDate.now();
        var aktørId = AktørId.fra("9999999999999");
        var forespørsel = new ForespørselEntitet("999999998",
            eksForespørselDato,
            new AktørIdEntitet(aktørId.getAktørId()),
            ytelsetype,
            "123",
            eksForespørselDato, ForespørselType.BESTILT_AV_FAGSYSTEM);
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel)));

        var forespørsler = grunnlagDtoTjeneste.finnForespørslerSisteTreÅr(ytelsetype, førsteFraværsdag, aktørId);

        assertThat(forespørsler).isEmpty();
    }

    @Test
    void skal_ikke_få_lov_å_sende_inn_hvis_ingen_eksisterende_forespørsler_før_fraværsdato_finnes() {
        // Arrange
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var eksForespørselDato = LocalDate.now().plusDays(10);
        var førsteFraværsdag = LocalDate.now();
        var aktørId = AktørId.fra("9999999999999");
        var forespørsel = new ForespørselEntitet("999999998",
            eksForespørselDato,
            new AktørIdEntitet(aktørId.getAktørId()),
            ytelsetype,
            "123",
            eksForespørselDato, ForespørselType.BESTILT_AV_FAGSYSTEM);
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel)));

        var forespørsler = grunnlagDtoTjeneste.finnForespørslerSisteTreÅr(ytelsetype, førsteFraværsdag, aktørId);

        assertThat(forespørsler).isEmpty();
    }

    @Test
    void skal_lage_arbeidsgiverinitiert_nyansatt_dialog_ny() {
        // Arrange
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var eksForespørselDato = LocalDate.now().minusYears(1);
        var førsteDatoMedRefusjon = LocalDate.now();
        var organisasjonsnummer = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var forespørsel = new ForespørselEntitet("999999998",
            eksForespørselDato,
            new AktørIdEntitet(aktørId.getAktørId()),
            ytelsetype,
            "123",
            eksForespørselDato, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var ansattfraDato1 = LocalDate.now().minusMonths(1);
        var ansattFraDato2 = LocalDate.now().plusMonths(1);
        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, PersonInfo.Kjønn.MANN);

        // Kun perioden personen faktisk er ansatt i på fraværsdatoen preutfylles, fremtidig periode tas ikke med
        var forventetAnsPerioder = List.of(new InntektsmeldingDialogDto.AnsettelsePeriodeDto(ansattfraDato1, Tid.TIDENES_ENDE));

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", null));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel)));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(organisasjonsnummer))).thenReturn(
            new Organisasjon("Bedriften", organisasjonsnummer));
        when(arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, førsteDatoMedRefusjon)).thenReturn(List.of(
            new Arbeidsforhold(organisasjonsnummer, new Arbeidsforhold.Ansettelsesperiode(ansattfraDato1, Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD),
            new Arbeidsforhold(organisasjonsnummer, new Arbeidsforhold.Ansettelsesperiode(ansattFraDato2, Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));

        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer,
            ytelsetype,
            førsteDatoMedRefusjon,
            Arbeidsgiver.fra(organisasjonsnummer));

        // Assert
        assertThat(imDialogDto.person().aktørId()).isEqualTo(aktørId.getAktørId());
        assertThat(imDialogDto.person().fornavn()).isEqualTo("Navn");
        assertThat(imDialogDto.person().etternavn()).isEqualTo("Navnesen");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNavn()).isEqualTo("Bedriften");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNummer()).isEqualTo(organisasjonsnummer);
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(førsteDatoMedRefusjon);
        assertThat(imDialogDto.forespørselUuid()).isNull();
        assertThat(imDialogDto.inntektsopplysninger().gjennomsnittLønn()).isNull();
        assertThat(imDialogDto.inntektsopplysninger().månedsinntekter()).isEmpty();
        assertThat(imDialogDto.ansettelsePerioder()).isEqualTo(forventetAnsPerioder);
    }

    @Test
    void skal_rute_til_eksisterende_forespørsel_hvis_finnes_når_arbeidsgiverinitiert_nyansatt() {
        // Arrange
        var personIdent = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var førsteFraværsdag = LocalDate.now();
        var eksFpFørsteUttaksdato = LocalDate.now().minusDays(2);
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var forespørsel = new ForespørselEntitet("999999999", eksFpFørsteUttaksdato, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", eksFpFørsteUttaksdato, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var personInfo = new PersonInfo("Navn", null, "Navnesen", personIdent, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(personIdent, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonInfoFraAktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", PersonInfo.Kjønn.MANN));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel)));
        when(forespørselBehandlingTjeneste.hentForespørsel(forespørsel.getUuid())).thenReturn(ForespørselDtoMapper.mapFraEntitet(forespørsel));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(orgnr))).thenReturn(new Organisasjon("Bedriften",
            orgnr));
        // Ansatt både på skjæringstidspunktet til eksisterende forespørsel og på oppgitt fraværsdato
        when(arbeidsforholdTjeneste.hentArbeidsforhold(any(), any(), any())).thenReturn(List.of(
            new Arbeidsforhold(orgnr, new Arbeidsforhold.Ansettelsesperiode(eksFpFørsteUttaksdato.minusMonths(1), Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));
        when(fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(any(), any(), any())).thenReturn(true);
        when(inntektTjeneste.hentInntekt(aktørId,
            eksFpFørsteUttaksdato,
            LocalDate.now(),// Act
            Arbeidsgiver.fra(orgnr), true)).thenReturn(new Inntektsopplysninger(BigDecimal.valueOf(52000), orgnr, List.of()));

        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(personIdent, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(orgnr));

        // Assert
        assertThat(imDialogDto.person().aktørId()).isEqualTo(aktørId.getAktørId());
        assertThat(imDialogDto.person().fornavn()).isEqualTo("Navn");
        assertThat(imDialogDto.person().etternavn()).isEqualTo("Navnesen");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNavn()).isEqualTo("Bedriften");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNummer()).isEqualTo(orgnr);
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(eksFpFørsteUttaksdato);
        assertThat(imDialogDto.forespørselUuid()).isEqualTo(forespørsel.getUuid());
        assertThat(imDialogDto.inntektsopplysninger().gjennomsnittLønn()).isEqualByComparingTo(BigDecimal.valueOf(52000));
        assertThat(imDialogDto.ansettelsePerioder()).isEmpty();
    }

    @Test
    void skal_gi_eksisterende_forespørsel_med_ansettelsesperioder_hvis_finnes_for_arbeidsgiver_nyansatt() {
        // Arrange
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var førsteFraværsdag = LocalDate.now();
        var eksFpFørsteUttaksdato = LocalDate.now().minusDays(2);
        var organisasjonsnummer = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var forespørsel = new ForespørselEntitet("999999999", eksFpFørsteUttaksdato, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", eksFpFørsteUttaksdato, ForespørselType.ARBEIDSGIVERINITIERT_NYANSATT);
        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, null);
        var ansattfraDato1 = LocalDate.now().minusYears(2);
        var forventetAnsattPeriode = new InntektsmeldingDialogDto.AnsettelsePeriodeDto(ansattfraDato1, Tid.TIDENES_ENDE);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonInfoFraAktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", PersonInfo.Kjønn.MANN));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel)));
        when(forespørselBehandlingTjeneste.hentForespørsel(forespørsel.getUuid())).thenReturn(ForespørselDtoMapper.mapFraEntitet(forespørsel));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(organisasjonsnummer))).thenReturn(new Organisasjon("Bedriften",
            organisasjonsnummer));
        // Ansatt både på skjæringstidspunktet (første uttaksdato for nyansatt-forespørsel) og på oppgitt fraværsdato
        when(arbeidsforholdTjeneste.hentArbeidsforhold(any(), any(), any())).thenReturn(List.of(
            new Arbeidsforhold(organisasjonsnummer, new Arbeidsforhold.Ansettelsesperiode(ansattfraDato1, Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));
        when(fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(any(), any(), any())).thenReturn(true);
        when(inntektTjeneste.hentInntekt(aktørId,
            eksFpFørsteUttaksdato,
            LocalDate.now(),
            Arbeidsgiver.fra(organisasjonsnummer), true)).thenReturn(new Inntektsopplysninger(null, null, List.of()));
        // Act
        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(organisasjonsnummer));

        // Assert
        assertThat(imDialogDto.person().aktørId()).isEqualTo(aktørId.getAktørId());
        assertThat(imDialogDto.person().fornavn()).isEqualTo("Navn");
        assertThat(imDialogDto.person().etternavn()).isEqualTo("Navnesen");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNavn()).isEqualTo("Bedriften");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNummer()).isEqualTo(organisasjonsnummer);
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(eksFpFørsteUttaksdato);
        assertThat(imDialogDto.forespørselUuid()).isEqualTo(forespørsel.getUuid());
        assertThat(imDialogDto.inntektsopplysninger().gjennomsnittLønn()).isNull();
        assertThat(imDialogDto.inntektsopplysninger().månedsinntekter()).isEmpty();
        assertThat(imDialogDto.ansettelsePerioder()).isEqualTo(List.of(forventetAnsattPeriode));
    }

    @Test
    void skal_velge_siste_forespørsel_med_uttaksdato_før_eller_lik_fraværsdag_når_flere_finnes_for_samme_orgnr() {
        // Arrange: tre forespørsler på samme orgnr med økende førsteUttaksdato. Den siste (T3) ligger etter
        // førsteFraværsdag og filtreres dermed bort. Av de to gjenværende (T1, T2) velges den med størst
        // uttaksdato (T2), siden personen var ansatt både på skjæringstidspunktet til T2 og på fraværsdatoen.
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var t1 = LocalDate.now().minusMonths(6);
        var t2 = LocalDate.now().minusMonths(1);
        var t3 = LocalDate.now().plusMonths(1);
        var førsteFraværsdag = LocalDate.now();

        var forespørsel1 = new ForespørselEntitet(orgnr, t1, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", t1, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var forespørsel2 = new ForespørselEntitet(orgnr, t2, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", t2, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var forespørsel3 = new ForespørselEntitet(orgnr, t3, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", t3, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonInfoFraAktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", PersonInfo.Kjønn.MANN));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(
            List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel1), ForespørselDtoMapper.mapFraEntitet(forespørsel2), ForespørselDtoMapper.mapFraEntitet(forespørsel3)));
        when(forespørselBehandlingTjeneste.hentForespørsel(forespørsel2.getUuid())).thenReturn(ForespørselDtoMapper.mapFraEntitet(forespørsel2));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(orgnr))).thenReturn(new Organisasjon("Bedriften", orgnr));
        when(arbeidsforholdTjeneste.hentArbeidsforhold(any(), any(), any())).thenReturn(List.of(
            new Arbeidsforhold(orgnr, new Arbeidsforhold.Ansettelsesperiode(t1, Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));
        when(fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(any(), any(), any())).thenReturn(true);
        when(inntektTjeneste.hentInntekt(aktørId, t2, LocalDate.now(), Arbeidsgiver.fra(orgnr), true)).thenReturn(
            new Inntektsopplysninger(BigDecimal.valueOf(52000), orgnr, List.of()));

        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(orgnr));

        assertThat(imDialogDto.forespørselUuid()).isEqualTo(forespørsel2.getUuid());
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(t2);
    }

    @Test
    void skal_velge_forespørsel_med_uttaksdato_lik_første_fraværsdag_når_flere_finnes_for_samme_orgnr() {
        // Arrange: en forespørsel har uttaksdato nøyaktig lik oppgitt førsteFraværsdag - den skal velges selv om det
        // finnes en eldre forespørsel på samme orgnr.
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var t1 = LocalDate.now().minusMonths(6);
        var førsteFraværsdag = LocalDate.now();

        var forespørsel1 = new ForespørselEntitet(orgnr, t1, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", t1, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var forespørsel2 = new ForespørselEntitet(orgnr, førsteFraværsdag, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", førsteFraværsdag, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonInfoFraAktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", PersonInfo.Kjønn.MANN));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(
            List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel1), ForespørselDtoMapper.mapFraEntitet(forespørsel2)));
        when(forespørselBehandlingTjeneste.hentForespørsel(forespørsel2.getUuid())).thenReturn(ForespørselDtoMapper.mapFraEntitet(forespørsel2));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(orgnr))).thenReturn(new Organisasjon("Bedriften", orgnr));
        when(arbeidsforholdTjeneste.hentArbeidsforhold(any(), any(), any())).thenReturn(List.of(
            new Arbeidsforhold(orgnr, new Arbeidsforhold.Ansettelsesperiode(t1, Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));
        when(fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(any(), any(), any())).thenReturn(true);
        when(inntektTjeneste.hentInntekt(aktørId, førsteFraværsdag, LocalDate.now(), Arbeidsgiver.fra(orgnr), true)).thenReturn(
            new Inntektsopplysninger(BigDecimal.valueOf(52000), orgnr, List.of()));

        // Act
        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(orgnr));

        // Assert
        assertThat(imDialogDto.forespørselUuid()).isEqualTo(forespørsel2.getUuid());
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(førsteFraværsdag);
    }

    @Test
    void skal_velge_forespørsel_når_uttaksdato_er_før_oppgitt_fraværsdag_for_samme_orgnr() {
        // Arrange: én forespørsel har uttaksdato før oppgitt førsteFraværsdag og skal derfor velges, siden personen
        // var ansatt både på skjæringstidspunktet til forespørselen og på fraværsdatoen.
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var førsteUttaksdato = LocalDate.now().minusYears(1);
        var førsteFraværsdag = LocalDate.now();

        var forespørsel1 = new ForespørselEntitet(orgnr, førsteUttaksdato, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", førsteUttaksdato, ForespørselType.BESTILT_AV_FAGSYSTEM);

        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonInfoFraAktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", PersonInfo.Kjønn.MANN));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(
            List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel1)));
        when(forespørselBehandlingTjeneste.hentForespørsel(forespørsel1.getUuid())).thenReturn(ForespørselDtoMapper.mapFraEntitet(forespørsel1));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(orgnr))).thenReturn(new Organisasjon("Bedriften", orgnr));
        when(arbeidsforholdTjeneste.hentArbeidsforhold(any(), any(), any())).thenReturn(List.of(
            new Arbeidsforhold(orgnr, new Arbeidsforhold.Ansettelsesperiode(førsteUttaksdato.minusYears(1), Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));
        when(fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(any(), any(), any())).thenReturn(true);
        when(inntektTjeneste.hentInntekt(aktørId, førsteUttaksdato, LocalDate.now(), Arbeidsgiver.fra(orgnr), true)).thenReturn(
            new Inntektsopplysninger(BigDecimal.valueOf(52000), orgnr, List.of()));

        // Act
        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(orgnr));

        // Assert
        assertThat(imDialogDto.forespørselUuid()).isEqualTo(forespørsel1.getUuid());
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(førsteUttaksdato);
    }

    @Test
    void skal_lage_ny_dialog_når_personen_ikke_var_ansatt_på_stp_til_siste_forespørsel() {
        // Arrange: det finnes to forespørsler på samme orgnr med uttaksdato før fraværsdatoen, men personen var ikke
        // ansatt hos arbeidsgiveren på skjæringstidspunktet til siste forespørsel. Det er dermed en reell
        // nyansettelse, og det skal opprettes en ny dialog i stedet for å rute til en av de eksisterende forespørslene.
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var organisasjonsnummer = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var førsteFraværsdag = LocalDate.now();
        var t1 = førsteFraværsdag.minusMonths(19);
        var t2 = førsteFraværsdag.minusMonths(1);

        var forespørsel1 = new ForespørselEntitet(organisasjonsnummer, t1, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", t1, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var forespørsel2 = new ForespørselEntitet(organisasjonsnummer, t2, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", t2, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, PersonInfo.Kjønn.MANN);
        var ansettelsesperiode = new Arbeidsforhold.Ansettelsesperiode(førsteFraværsdag.minusDays(10), Tid.TIDENES_ENDE);
        var arbeidsforhold = new Arbeidsforhold(organisasjonsnummer, ansettelsesperiode, ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", null));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(
            List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel1), ForespørselDtoMapper.mapFraEntitet(forespørsel2)));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(organisasjonsnummer))).thenReturn(new Organisasjon("Bedriften", organisasjonsnummer));
        // Ansatt på fraværsdato, men ikke på skjæringstidspunktet til siste forespørsel (t2)
        when(arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, t2, førsteFraværsdag)).thenReturn(List.of(arbeidsforhold));

        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(organisasjonsnummer));

        assertThat(imDialogDto.forespørselUuid()).isNull();
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(førsteFraværsdag);
        assertThat(imDialogDto.ansettelsePerioder()).containsExactly(
            new InntektsmeldingDialogDto.AnsettelsePeriodeDto(ansettelsesperiode.fom(), ansettelsesperiode.tom()));
    }

    @Test
    void skal_rute_til_eksisterende_forespørsel_selv_om_ansettelsen_var_slutt_før_fraværsdato() {
        // Arrange: det finnes en forespørsel på samme orgnr, og personen var ansatt på skjæringstidspunktet til
        // forespørselen, men ansettelsesforholdet var slutt før oppgitt førsteFraværsdag. Innsendingen kan være
        // opphør av refusjon, og rutes til den eksisterende forespørselen.
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var stpEksisterende = LocalDate.now().minusYears(1);
        var førsteFraværsdag = LocalDate.now();

        var forespørsel = new ForespørselEntitet(orgnr, stpEksisterende, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", stpEksisterende, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonInfoFraAktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", null));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel)));
        when(forespørselBehandlingTjeneste.hentForespørsel(forespørsel.getUuid())).thenReturn(ForespørselDtoMapper.mapFraEntitet(forespørsel));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(orgnr))).thenReturn(new Organisasjon("Bedriften", orgnr));
        // Ansatt på stp, men ansettelsen sluttet før fraværsdato
        when(arbeidsforholdTjeneste.hentArbeidsforhold(any(), any(), any())).thenReturn(List.of(
            new Arbeidsforhold(orgnr, new Arbeidsforhold.Ansettelsesperiode(stpEksisterende.minusMonths(6), stpEksisterende.plusMonths(1)), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));
        when(fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(any(), any(), any())).thenReturn(true);
        when(inntektTjeneste.hentInntekt(aktørId, stpEksisterende, LocalDate.now(), Arbeidsgiver.fra(orgnr), true)).thenReturn(
            new Inntektsopplysninger(BigDecimal.valueOf(52000), orgnr, List.of()));

        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(orgnr));

        assertThat(imDialogDto.forespørselUuid()).isEqualTo(forespørsel.getUuid());
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(stpEksisterende);
    }

    @Test
    void skal_rute_til_eksisterende_forespørsel_ved_ikke_kontinuerlig_ansettelse() {
        // Arrange: to separate arbeidsforhold hos samme arbeidsgiver. Det første dekker skjæringstidspunktet til
        // forespørselen, men er avsluttet. Det andre dekker fraværsdatoen. Ingen enkelt forhold dekker begge
        // datoene, men personen var ansatt på stp og er ansatt på fraværsdato, og innsendingen rutes til
        // forespørselen.
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var stpEksisterende = LocalDate.now().minusYears(1);
        var førsteFraværsdag = LocalDate.now();

        var forespørsel = new ForespørselEntitet(orgnr, stpEksisterende, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", stpEksisterende, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonInfoFraAktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", null));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel)));
        when(forespørselBehandlingTjeneste.hentForespørsel(forespørsel.getUuid())).thenReturn(ForespørselDtoMapper.mapFraEntitet(forespørsel));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(orgnr))).thenReturn(new Organisasjon("Bedriften", orgnr));
        // Forhold 1 dekker stp, forhold 2 dekker fraværsdato - med opphold mellom dem
        when(arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, stpEksisterende, førsteFraværsdag)).thenReturn(List.of(
            new Arbeidsforhold(orgnr, new Arbeidsforhold.Ansettelsesperiode(stpEksisterende.minusMonths(6), stpEksisterende.plusMonths(1)), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD),
            new Arbeidsforhold(orgnr, new Arbeidsforhold.Ansettelsesperiode(førsteFraværsdag.minusMonths(1), Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));
        when(fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(any(), any(), any())).thenReturn(true);
        when(inntektTjeneste.hentInntekt(aktørId, stpEksisterende, LocalDate.now(), Arbeidsgiver.fra(orgnr), true)).thenReturn(
            new Inntektsopplysninger(BigDecimal.valueOf(52000), orgnr, List.of()));

        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(orgnr));

        assertThat(imDialogDto.forespørselUuid()).isEqualTo(forespørsel.getUuid());
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(stpEksisterende);
    }

    @Test
    void skal_lage_ny_dialog_når_forespørsel_for_samme_arbeidsgiver_ikke_matcher_første_fraværsdag() {
        // Arrange: forespørsel 1 (ag1) og forespørsel 2 (ag2). Det kommer inn en nyansatt agi for ag2 med
        // førsteFraværsdag FØR forespørsel 2 sin førsteUttaksdato. Forespørsel 2 filtreres dermed bort, og
        // forespørsel 1 tilhører en annen arbeidsgiver og er ikke relevant.
        // Forventet resultat: ingen eksisterende forespørsel matcher for ag2, og det opprettes en ny dialog.
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var orgnrAg1 = "111111111";
        var orgnrAg2 = "222222222";
        var aktørId = AktørId.fra("9999999999999");
        var uttaksdatoAg1 = LocalDate.now().minusYears(1);
        var uttaksdatoAg2 = LocalDate.now();
        var førsteFraværsdag = uttaksdatoAg2.minusMonths(19);

        var forespørsel1 = new ForespørselEntitet(orgnrAg1, uttaksdatoAg1, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", uttaksdatoAg1, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var forespørsel2 = new ForespørselEntitet(orgnrAg2, uttaksdatoAg2, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "124", uttaksdatoAg2, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, PersonInfo.Kjønn.MANN);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", null));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(
            List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel1), ForespørselDtoMapper.mapFraEntitet(forespørsel2)));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(orgnrAg2))).thenReturn(new Organisasjon("Bedriften AG2", orgnrAg2));
        when(arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, førsteFraværsdag)).thenReturn(List.of(
            new Arbeidsforhold(orgnrAg2, new Arbeidsforhold.Ansettelsesperiode(førsteFraværsdag.minusMonths(1), Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));

        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(orgnrAg2));

        assertThat(imDialogDto.forespørselUuid()).isNull();
        assertThat(imDialogDto.arbeidsgiver().organisasjonNummer()).isEqualTo(orgnrAg2);
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(førsteFraværsdag);
    }

    @Test
    void skal_lage_ny_dialog_når_siste_forespørsel_er_eldre_enn_tre_og_et_halvt_år() {
        // Arrange: det finnes en forespørsel på samme orgnr, men den er eldre enn 3,5 år og skal ikke vurderes for
        // ruting. Det opprettes en ny dialog selv om personen var ansatt både på stp og fraværsdato.
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var stpEksisterende = LocalDate.now().minusYears(4);
        var førsteFraværsdag = LocalDate.now();

        var forespørsel = new ForespørselEntitet(orgnr, stpEksisterende, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", stpEksisterende, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", null));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel)));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(orgnr))).thenReturn(new Organisasjon("Bedriften", orgnr));
        when(arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, førsteFraværsdag)).thenReturn(List.of(
            new Arbeidsforhold(orgnr, new Arbeidsforhold.Ansettelsesperiode(førsteFraværsdag.minusMonths(1), Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));

        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(orgnr));

        assertThat(imDialogDto.forespørselUuid()).isNull();
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(førsteFraværsdag);
    }

    @Test
    void skal_kaste_feil_når_ingen_forespørsel_og_ikke_ansatt_på_fraværsdato() {
        // Arrange: det finnes ingen forespørsel på orgnummeret, og personen er ikke ansatt hos arbeidsgiveren på
        // oppgitt fraværsdato. Da er verken ruting eller nyansatt-innsending mulig, og vi kaster feil.
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var førsteFraværsdag = LocalDate.now();
        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of());
        when(arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, førsteFraværsdag)).thenReturn(List.of());

        var ex = assertThrows(InntektsmeldingException.class,
            () -> grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(orgnr)));

        AssertionsForClassTypes.assertThat(ex.getFeilkode()).isEqualTo(InntektsmeldingException.LokalFeilKode.IKKE_ANSATT_PÅ_FRAVÆRSDATO.name());
    }

    @Test
    void skal_kaste_feil_når_ikke_ansatt_på_stp_eller_fraværsdato_selv_om_forespørsel_finnes() {
        // Arrange: det finnes en forespørsel på orgnummeret, men personen var verken ansatt på skjæringstidspunktet
        // til forespørselen eller på oppgitt fraværsdato. Da er det ingenting å rute til, og nyansatt er ikke
        // tillatt - vi kaster feil.
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var stpEksisterende = LocalDate.now().minusMonths(2);
        var førsteFraværsdag = LocalDate.now();

        var forespørsel = new ForespørselEntitet(orgnr, stpEksisterende, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", stpEksisterende, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel)));
        when(arbeidsforholdTjeneste.hentArbeidsforhold(any(), any(), any())).thenReturn(List.of());

        var ex = assertThrows(InntektsmeldingException.class,
            () -> grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(fødselsnummer, ytelsetype, førsteFraværsdag, Arbeidsgiver.fra(orgnr)));

        AssertionsForClassTypes.assertThat(ex.getFeilkode()).isEqualTo(InntektsmeldingException.LokalFeilKode.IKKE_ANSATT_PÅ_FRAVÆRSDATO.name());
    }

    @Test
    void skal_lage_arbeidsgiverinitiert_uregistrert_dialog_ny() {
        // Arrange
        var personIdent = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var eksForespørselDato = LocalDate.now().minusYears(1);
        var førsteUttaksdato = LocalDate.of(2024, 12, 20);
        var skjæringstidspunkt = LocalDate.of(2024, 12, 21);
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var forespørsel = new ForespørselEntitet("999999998",
            eksForespørselDato,
            new AktørIdEntitet(aktørId.getAktørId()),
            ytelsetype,
            "123",
            eksForespørselDato, ForespørselType.ARBEIDSGIVERINITIERT_UREGISTRERT);

        var personInfo = new PersonInfo("Navn", "Mellomnavn", "Navnesen", personIdent, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, PersonInfo.Kjønn.MANN);

        var inntekt1 = new Inntektsopplysninger.InntektMåned(BigDecimal.valueOf(35000), YearMonth.of(2025, 1), MånedslønnStatus.BRUKT_I_GJENNOMSNITT);
        var inntekt2 = new Inntektsopplysninger.InntektMåned(BigDecimal.valueOf(35000), YearMonth.of(2025, 2), MånedslønnStatus.BRUKT_I_GJENNOMSNITT);
        var inntekt3 = new Inntektsopplysninger.InntektMåned(BigDecimal.valueOf(35000), YearMonth.of(2025, 3), MånedslønnStatus.BRUKT_I_GJENNOMSNITT);
        var sumInntekt = inntekt1.beløp().add(inntekt2.beløp().add(inntekt3.beløp()));
        var gjennomsnittInntekt = sumInntekt.divide(BigDecimal.valueOf(3),2, RoundingMode.HALF_UP);
        when(arbeidsforholdTjeneste.hentArbeidsforhold(personIdent, førsteUttaksdato.minusYears(1), førsteUttaksdato.plusYears(1)))
            .thenReturn(List.of());
        when(fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(any(), any(), any())).thenReturn(false);
        when(inntektTjeneste.hentInntekt(aktørId, skjæringstidspunkt, LocalDate.now(),
            Arbeidsgiver.fra(orgnr), false)).thenReturn(new Inntektsopplysninger(BigDecimal.valueOf(35000),
            orgnr,
            List.of(inntekt1, inntekt2, inntekt3)));
        when(personTjeneste.hentPersonFraIdent(personIdent, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", null));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel)));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(orgnr))).thenReturn(
            new Organisasjon("Bedriften", orgnr));

        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertUregistrertDialogDto(personIdent,
            ytelsetype,
            førsteUttaksdato,
            Arbeidsgiver.fra(orgnr),
            skjæringstidspunkt).orElseThrow();

        // Assert
        assertThat(imDialogDto.person().aktørId()).isEqualTo(aktørId.getAktørId());
        assertThat(imDialogDto.person().fornavn()).isEqualTo("Ukjent");
        assertThat(imDialogDto.person().mellomnavn()).isEmpty();
        assertThat(imDialogDto.person().etternavn()).isEqualTo("Ukjent");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNavn()).isEqualTo("Bedriften");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNummer()).isEqualTo(orgnr);
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(førsteUttaksdato);
        assertThat(imDialogDto.skjæringstidspunkt()).isEqualTo(skjæringstidspunkt);
        assertThat(imDialogDto.forespørselUuid()).isNull();
        assertThat(imDialogDto.inntektsopplysninger().gjennomsnittLønn()).isEqualByComparingTo(gjennomsnittInntekt);
        assertThat(imDialogDto.inntektsopplysninger().månedsinntekter()).hasSize(3);
        assertThat(imDialogDto.inntektsopplysninger().månedsinntekter()).anyMatch(m -> m.beløp().compareTo(inntekt1.beløp()) == 0);
        assertThat(imDialogDto.inntektsopplysninger().månedsinntekter()).anyMatch(m -> m.beløp().compareTo(inntekt2.beløp()) == 0);
        assertThat(imDialogDto.inntektsopplysninger().månedsinntekter()).anyMatch(m -> m.beløp().compareTo(inntekt3.beløp()) == 0);
    }

    @Test
    void skal_rute_til_eksisterende_forespørsel_hvis_finnes_når_arbeidsgiverinitiert_uregistrert() {
        // Arrange
        var personIdent = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var førsteUttaksdato = LocalDate.now().minusMonths(1);
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var forespørsel = new ForespørselEntitet("999999999", førsteUttaksdato, new AktørIdEntitet(aktørId.getAktørId()), ytelsetype, "123", førsteUttaksdato, ForespørselType.BESTILT_AV_FAGSYSTEM);
        var personInfo = new PersonInfo("Navn", "Mellomnavn", "Navnesen", personIdent, new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(personIdent, ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonInfoFraAktørId(new no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId(aktørId.getAktørId()), ytelsetype)).thenReturn(personInfo);
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", PersonInfo.Kjønn.MANN));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of(ForespørselDtoMapper.mapFraEntitet(forespørsel)));
        when(forespørselBehandlingTjeneste.hentForespørsel(forespørsel.getUuid())).thenReturn(ForespørselDtoMapper.mapFraEntitet(forespørsel));
        when(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(orgnr))).thenReturn(new Organisasjon("Bedriften",
            orgnr));
        when(fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(any(), any(), any())).thenReturn(true);
        when(inntektTjeneste.hentInntekt(aktørId,
            førsteUttaksdato,
            LocalDate.now(),// Act
            Arbeidsgiver.fra(orgnr), true)).thenReturn(new Inntektsopplysninger(BigDecimal.valueOf(52000), orgnr, List.of()));

        var imDialogDto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertUregistrertDialogDto(personIdent, ytelsetype, førsteUttaksdato, Arbeidsgiver.fra(orgnr), førsteUttaksdato).orElseThrow();

        // Assert
        assertThat(imDialogDto.person().aktørId()).isEqualTo(aktørId.getAktørId());
        assertThat(imDialogDto.person().fornavn()).isEqualTo("Navn");
        assertThat(imDialogDto.person().mellomnavn()).isEqualTo("Mellomnavn");
        assertThat(imDialogDto.person().etternavn()).isEqualTo("Navnesen");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNavn()).isEqualTo("Bedriften");
        assertThat(imDialogDto.arbeidsgiver().organisasjonNummer()).isEqualTo(orgnr);
        assertThat(imDialogDto.førsteUttaksdato()).isEqualTo(førsteUttaksdato);
        assertThat(imDialogDto.skjæringstidspunkt()).isEqualTo(førsteUttaksdato);
        assertThat(imDialogDto.forespørselUuid()).isEqualTo(forespørsel.getUuid());
        assertThat(imDialogDto.inntektsopplysninger().gjennomsnittLønn()).isEqualByComparingTo(BigDecimal.valueOf(52000));
        assertThat(imDialogDto.ansettelsePerioder()).isEmpty();
    }

    @Test
    void skal_kaste_exception_når_ingen_forespørsel_og_orgnummer_finnes_i_aareg_arbeidsgiverinitiert_uregistrert() {
        // Arrange
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var førsteUttaksdato = LocalDate.now().minusMonths(1);
        var organisasjonsnummer = "999999999";
        var aktørId = AktørId.fra("9999999999999");

        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, aktørId, LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of());
        when(arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, førsteUttaksdato.minusYears(1), førsteUttaksdato.plusYears(1))).thenReturn(List.of(new Arbeidsforhold(organisasjonsnummer, new Arbeidsforhold.Ansettelsesperiode(førsteUttaksdato.minusYears(1), Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));

        var arbeidsgiver = Arbeidsgiver.fra(organisasjonsnummer);
        var ex = assertThrows(InntektsmeldingException.class, () -> grunnlagDtoTjeneste.lagArbeidsgiverinitiertUregistrertDialogDto(fødselsnummer, ytelsetype, førsteUttaksdato, arbeidsgiver, førsteUttaksdato));

        // Assert
        AssertionsForClassTypes.assertThat(ex.getFeilkode()).isEqualTo(InntektsmeldingException.LokalFeilKode.FINNES_I_AAREG.name());
    }

    @Test
    void skal_kaste_exception_når_arbeidsforhold_i_aareg_starter_etter_første_uttaksdato_innenfor_ett_år() {
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var førsteUttaksdato = LocalDate.now().minusMonths(1);
        var organisasjonsnummer = "999999999";
        var aktørId = AktørId.fra("9999999999999");

        var personInfo = new PersonInfo("Navn", null, "Navnesen", fødselsnummer, aktørId, LocalDate.now(), null, null);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(personInfo);
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of());
        when(arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, førsteUttaksdato.minusYears(1), førsteUttaksdato.plusYears(1)))
            .thenReturn(List.of(new Arbeidsforhold(organisasjonsnummer,
                new Arbeidsforhold.Ansettelsesperiode(førsteUttaksdato.plusMonths(1), Tid.TIDENES_ENDE), ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD)));

        var arbeidsgiver = Arbeidsgiver.fra(organisasjonsnummer);
        var ex = assertThrows(InntektsmeldingException.class, () -> grunnlagDtoTjeneste.lagArbeidsgiverinitiertUregistrertDialogDto(fødselsnummer, ytelsetype, førsteUttaksdato, arbeidsgiver, førsteUttaksdato));

        AssertionsForClassTypes.assertThat(ex.getFeilkode()).isEqualTo(InntektsmeldingException.LokalFeilKode.FINNES_I_AAREG.name());
    }

    @Test
    void skal_returnere_tom_når_ingen_inntekt_arbeidsgiverinitiert_uregistrert() {
        var fødselsnummer = new PersonIdent("11111111111");
        var ytelsetype = Ytelsetype.FORELDREPENGER;
        var førsteUttaksdato = LocalDate.now().minusMonths(1);
        var orgnr = "999999999";
        var aktørId = AktørId.fra("9999999999999");
        var arbeidsgiver = Arbeidsgiver.fra(orgnr);

        when(personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype)).thenReturn(
            new PersonInfo("Navn", null, "Navnesen", fødselsnummer, aktørId, LocalDate.now(), null, PersonInfo.Kjønn.KVINNE));
        when(personTjeneste.hentPersonFraIdent(PersonIdent.fra(INNMELDER_UID), ytelsetype)).thenReturn(
            new PersonInfo("Ine", null, "Sender", new PersonIdent(INNMELDER_UID), null, LocalDate.now(), "+4711111111", null));
        when(forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype)).thenReturn(List.of());
        when(arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, førsteUttaksdato.minusYears(1), førsteUttaksdato.plusYears(1))).thenReturn(List.of());
        when(organisasjonTjeneste.finnOrganisasjon(arbeidsgiver)).thenReturn(new Organisasjon("Bedriften", orgnr));
        when(inntektTjeneste.hentInntekt(any(), any(), any(), any(), anyBoolean())).thenReturn(new Inntektsopplysninger(null, orgnr, List.of()));

        var resultat = grunnlagDtoTjeneste.lagArbeidsgiverinitiertUregistrertDialogDto(fødselsnummer, ytelsetype, førsteUttaksdato, arbeidsgiver, førsteUttaksdato);

        assertThat(resultat).isEmpty();
    }
}
