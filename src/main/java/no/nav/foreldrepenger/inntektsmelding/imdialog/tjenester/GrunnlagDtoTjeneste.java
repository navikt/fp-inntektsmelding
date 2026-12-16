package no.nav.foreldrepenger.inntektsmelding.imdialog.tjenester;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import no.nav.foreldrepenger.inntektsmelding.forespørsel.tjenester.ForespørselBehandlingTjeneste;
import no.nav.foreldrepenger.inntektsmelding.forespørsel.tjenester.ForespørselDto;
import no.nav.foreldrepenger.inntektsmelding.imdialog.rest.InntektsmeldingDialogDto;
import no.nav.foreldrepenger.inntektsmelding.imdialog.rest.SlåOppArbeidstakerResponseDto;
import no.nav.foreldrepenger.inntektsmelding.inntektsmelding.FellesGrunnlagTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.aareg.Arbeidsforhold;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.aareg.ArbeidsforholdTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.aareg.ArbeidstakerTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.inntektskomponent.InntektTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.metrikker.MetrikkerTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.organisasjon.OrganisasjonTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.AktørId;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.PersonIdent;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.PersonInfo;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.PersonTjeneste;
import no.nav.foreldrepenger.inntektsmelding.server.exceptions.InntektsmeldingException;
import no.nav.foreldrepenger.inntektsmelding.typer.domene.Arbeidsgiver;
import no.nav.foreldrepenger.inntektsmelding.typer.dto.KodeverkMapper;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.ArbeidsforholdType;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.ForespørselStatus;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.ForespørselType;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.Ytelsetype;
import no.nav.vedtak.konfig.Tid;
import no.nav.vedtak.sikkerhet.kontekst.IdentType;
import no.nav.vedtak.sikkerhet.kontekst.KontekstHolder;

@ApplicationScoped
public class GrunnlagDtoTjeneste {
    private static final Logger LOG = LoggerFactory.getLogger(GrunnlagDtoTjeneste.class);
    private static final String UKJENT_NAVN = "Ukjent";
    private ForespørselBehandlingTjeneste forespørselBehandlingTjeneste;
    private PersonTjeneste personTjeneste;
    private OrganisasjonTjeneste organisasjonTjeneste;
    private InntektTjeneste inntektTjeneste;
    private ArbeidstakerTjeneste arbeidstakerTjeneste;
    private ArbeidsforholdTjeneste arbeidsforholdTjeneste;
    private FellesGrunnlagTjeneste fellesGrunnlagTjeneste;

    GrunnlagDtoTjeneste() {
        // CDI
    }

    @Inject
    public GrunnlagDtoTjeneste(ForespørselBehandlingTjeneste forespørselBehandlingTjeneste,
                               PersonTjeneste personTjeneste,
                               OrganisasjonTjeneste organisasjonTjeneste,
                               InntektTjeneste inntektTjeneste,
                               ArbeidstakerTjeneste arbeidstakerTjeneste, ArbeidsforholdTjeneste arbeidsforholdTjeneste,
                               FellesGrunnlagTjeneste fellesGrunnlagTjeneste) {
        this.forespørselBehandlingTjeneste = forespørselBehandlingTjeneste;
        this.personTjeneste = personTjeneste;
        this.organisasjonTjeneste = organisasjonTjeneste;
        this.inntektTjeneste = inntektTjeneste;
        this.arbeidstakerTjeneste = arbeidstakerTjeneste;
        this.arbeidsforholdTjeneste = arbeidsforholdTjeneste;
        this.fellesGrunnlagTjeneste = fellesGrunnlagTjeneste;
    }

    public InntektsmeldingDialogDto lagDialogDto(UUID forespørselUuid) {
        return lagDialogDto(forespørselUuid, null);
    }

    private InntektsmeldingDialogDto lagDialogDto(UUID forespørselUuid, List<InntektsmeldingDialogDto.AnsettelsePeriodeDto> ansettelsePerioder) {
        var forespørsel = forespørselBehandlingTjeneste.hentForespørsel(forespørselUuid);

        var organisasjonsnummer = forespørsel.arbeidsgiver();
        var personInfo = personTjeneste.hentPersonInfoFraAktørId(forespørsel.aktørId(), forespørsel.ytelseType());
        var personDto = new InntektsmeldingDialogDto.PersonInfoResponseDto(personInfo.fornavn(), personInfo.mellomnavn(),
            personInfo.etternavn(),
            personInfo.fødselsnummer().getIdent(), personInfo.aktørId().getAktørId());

        var organisasjonDto = lagOrganisasjonDto(organisasjonsnummer);
        var innmelderDto = lagInnmelderDto(forespørsel.ytelseType());
        var erArbeidsgiverInitiertNyansatt = ForespørselType.ARBEIDSGIVERINITIERT_NYANSATT.equals(forespørsel.forespørselType());
        var datoForInntekter = erArbeidsgiverInitiertNyansatt ? forespørsel.førsteUttaksdato() : Optional.ofNullable(forespørsel.skjæringstidspunkt()).orElse(forespørsel.førsteUttaksdato());
        var inntektDtoer = lagInntekterDto(personInfo,
            datoForInntekter,
            forespørsel.arbeidsgiver());

        return new InntektsmeldingDialogDto(personDto,
            organisasjonDto,
            innmelderDto,
            inntektDtoer,
            datoForInntekter,
            KodeverkMapper.mapYtelsetype(forespørsel.ytelseType()),
            forespørsel.uuid(),
            KodeverkMapper.mapForespørselStatus(forespørsel.status()),
            forespørsel.førsteUttaksdato(),
            erArbeidsgiverInitiertNyansatt
                ? ansettelsePerioder != null ? ansettelsePerioder : finnAnsettelsesperioder(new PersonIdent(personDto.fødselsnummer()),
                    organisasjonsnummer,
                    forespørsel.førsteUttaksdato())
                : Collections.emptyList());
    }

    public InntektsmeldingDialogDto lagArbeidsgiverinitiertNyansattDialogDto(PersonIdent fødselsnummer,
                                                                             Ytelsetype ytelsetype,
                                                                             LocalDate førsteFraværsdag,
                                                                             Arbeidsgiver arbeidsgiver) {
        var personInfo = finnPersoninfo(fødselsnummer, ytelsetype);

        var eldsteRelevanteDato = LocalDate.now().minusYears(3).minusMonths(6);
        var sisteForespørselForArbeidsgiver = forespørselBehandlingTjeneste.finnForespørslerForAktørId(personInfo.aktørId(), ytelsetype).stream()
            .filter(f -> f.arbeidsgiver().orgnr().equals(arbeidsgiver.orgnr()))
            .filter(f -> !f.førsteUttaksdato().isBefore(eldsteRelevanteDato))
            .filter(f -> !f.førsteUttaksdato().isAfter(førsteFraværsdag))
            .max(Comparator.comparing(ForespørselDto::førsteUttaksdato));

        List<Arbeidsforhold> arbeidsforholdHosArbeidsgiver;
        if (sisteForespørselForArbeidsgiver.isPresent()) {
            var forespørsel = sisteForespørselForArbeidsgiver.get();
            var skjæringstidspunkt = Optional.ofNullable(forespørsel.skjæringstidspunkt()).orElse(forespørsel.førsteUttaksdato());
            arbeidsforholdHosArbeidsgiver = hentArbeidsforholdHosArbeidsgiver(fødselsnummer, arbeidsgiver, skjæringstidspunkt, førsteFraværsdag);

            // Var personen ansatt på skjæringstidspunktet til siste forespørsel er det ikke en nyansettelse, og
            // arbeidsgiver rutes til den, også når hen ikke er ansatt på fraværsdatoen.
            if (arbeidsforholdHosArbeidsgiver.stream().anyMatch(a -> erAnsattPåDato(a.ansettelsesperiode(), skjæringstidspunkt))) {
                LOG.info("Personen var ansatt hos arbeidsgiver på skjæringstidspunktet til forespørsel {}, ruter til eksisterende forespørsel",
                    forespørsel.uuid());
                if (forespørsel.forespørselType().equals(ForespørselType.BESTILT_AV_FAGSYSTEM)) {
                    MetrikkerTjeneste.loggRedirectFraAGITilVanligForespørsel(forespørsel);
                }
                return lagDialogDto(forespørsel.uuid(), lagAnsettelsePerioder(arbeidsforholdHosArbeidsgiver, forespørsel.førsteUttaksdato()));
            }

            if (arbeidsforholdHosArbeidsgiver.stream().noneMatch(a -> erAnsattPåDato(a.ansettelsesperiode(), førsteFraværsdag))) {
                LOG.info("Personen er ikke ansatt hos arbeidsgiver på oppgitt fraværsdato, og var ikke ansatt på skjæringstidspunktet til forespørsel {}",
                    forespørsel.uuid());
                throw new InntektsmeldingException(InntektsmeldingException.LokalFeilKode.IKKE_ANSATT_PÅ_FRAVÆRSDATO);
            }
        } else {
            arbeidsforholdHosArbeidsgiver = hentArbeidsforholdHosArbeidsgiver(fødselsnummer, arbeidsgiver, førsteFraværsdag);
            if (arbeidsforholdHosArbeidsgiver.stream().noneMatch(a -> erAnsattPåDato(a.ansettelsesperiode(), førsteFraværsdag))) {
                LOG.info("Personen er ikke ansatt hos arbeidsgiver på oppgitt fraværsdato, og det finnes ingen forespørsel å rute til");
                throw new InntektsmeldingException(InntektsmeldingException.LokalFeilKode.IKKE_ANSATT_PÅ_FRAVÆRSDATO);
            }
        }

        var personDto = new InntektsmeldingDialogDto.PersonInfoResponseDto(personInfo.fornavn(), personInfo.mellomnavn(), personInfo.etternavn(),
            personInfo.fødselsnummer().getIdent(), personInfo.aktørId().getAktørId());
        var organisasjonDto = lagOrganisasjonDto(arbeidsgiver);
        var innmelderDto = lagInnmelderDto(ytelsetype);
        var ansettelsePerioder = arbeidsforholdHosArbeidsgiver.stream()
            .filter(a -> erAnsattPåDato(a.ansettelsesperiode(), førsteFraværsdag))
            .map(a -> mapAnsettelsePeriode(a.ansettelsesperiode()))
            .toList();

        return new InntektsmeldingDialogDto(personDto,
            organisasjonDto,
            innmelderDto,
            // Vi preutfyller ikke inntekter på arbeidsgiverinitiert inntektsmelding(nyansatt)
            new InntektsmeldingDialogDto.InntektsopplysningerDto(null, Collections.emptyList()),
            førsteFraværsdag,
            KodeverkMapper.mapYtelsetype(ytelsetype),
            null,
            KodeverkMapper.mapForespørselStatus(ForespørselStatus.UNDER_BEHANDLING),
            førsteFraværsdag,
            ansettelsePerioder);
    }

    public Optional<InntektsmeldingDialogDto> lagArbeidsgiverinitiertUregistrertDialogDto(PersonIdent fødselsnummer, Ytelsetype ytelsetype, LocalDate førsteUttaksdato, Arbeidsgiver arbeidsgiver,
                                                                                          LocalDate skjæringstidspunkt) {
        var personInfo = finnPersoninfo(fødselsnummer, ytelsetype);

        var eksisterendeForespørselPåUttaksdato = finnForespørslerSisteTreÅr(ytelsetype, førsteUttaksdato, personInfo.aktørId()).stream()
            .filter(f -> f.arbeidsgiver().equals(arbeidsgiver))
            .filter(f -> førsteUttaksdato.isEqual(f.førsteUttaksdato()) && f.skjæringstidspunkt() != null
                && skjæringstidspunkt.isEqual(f.skjæringstidspunkt()))
            .max(Comparator.comparing(ForespørselDto::opprettetTidspunkt));

        if (eksisterendeForespørselPåUttaksdato.isPresent()) {
            var forespørsel = eksisterendeForespørselPåUttaksdato.get();

            if (forespørsel.forespørselType().equals(ForespørselType.BESTILT_AV_FAGSYSTEM)) {
                MetrikkerTjeneste.loggRedirectFraAGITilVanligForespørsel(forespørsel);
            }
            return Optional.of(lagDialogDto(forespørsel.uuid()));
        }
        var finnesOrgnummerIAaReg = finnesOrgnummerIAaregPåPerson(fødselsnummer, arbeidsgiver.orgnr(), førsteUttaksdato);
        if (finnesOrgnummerIAaReg) {
            throw new InntektsmeldingException(InntektsmeldingException.LokalFeilKode.FINNES_I_AAREG);
        }
        var personDto = new InntektsmeldingDialogDto.PersonInfoResponseDto(UKJENT_NAVN,"", UKJENT_NAVN,
            personInfo.fødselsnummer().getIdent(), personInfo.aktørId().getAktørId());
        var organisasjonDto = lagOrganisasjonDto(arbeidsgiver);
        var innmelderDto = lagInnmelderDto(ytelsetype);

        var inntektDtoer = lagInntekterDto(personInfo,
            skjæringstidspunkt.isEqual(Tid.TIDENES_ENDE) ? førsteUttaksdato : skjæringstidspunkt,
            arbeidsgiver);
        if (inntektDtoer.månedsinntekter().isEmpty() ||
            inntektDtoer.månedsinntekter().stream().allMatch(i -> i.beløp() == null || i.beløp().compareTo(BigDecimal.ZERO) == 0))  {
            LOG.info("Det finnes ikke inntekter for denne søkeren hos dette organisasjonsnummeret, kan ikke opprette uregistrert inntektsmelding");
            return Optional.empty();
        }

        return Optional.of(new InntektsmeldingDialogDto(personDto,
            organisasjonDto,
            innmelderDto,
            inntektDtoer,
            skjæringstidspunkt.isEqual(Tid.TIDENES_ENDE) ? førsteUttaksdato : skjæringstidspunkt,
            KodeverkMapper.mapYtelsetype(ytelsetype),
            null,
            KodeverkMapper.mapForespørselStatus(ForespørselStatus.UNDER_BEHANDLING),
            førsteUttaksdato,
            Collections.emptyList()));
    }

    private List<InntektsmeldingDialogDto.AnsettelsePeriodeDto> finnAnsettelsesperioder(PersonIdent fødselsnummer,
                                                                                        Arbeidsgiver arbeidsgiver,
                                                                                        LocalDate førsteFraværsdag) {
        return arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, førsteFraværsdag).stream()
            .filter(arbeidsforhold -> arbeidsforhold.organisasjonsnummer().equals(arbeidsgiver.orgnr()))
            .filter(arbeidsforhold -> ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD.equals(arbeidsforhold.type()))
            .map(arbeidsforhold -> mapAnsettelsePeriode(arbeidsforhold.ansettelsesperiode()))
            .toList();
    }

    private List<InntektsmeldingDialogDto.AnsettelsePeriodeDto> lagAnsettelsePerioder(List<Arbeidsforhold> arbeidsforhold, LocalDate dato) {
        return arbeidsforhold.stream()
            .filter(a -> erAnsattPåDato(a.ansettelsesperiode(), dato))
            .map(a -> mapAnsettelsePeriode(a.ansettelsesperiode()))
            .toList();
    }

    private InntektsmeldingDialogDto.AnsettelsePeriodeDto mapAnsettelsePeriode(Arbeidsforhold.Ansettelsesperiode ansettelsesperiode) {
        if (ansettelsesperiode != null) {
            return new InntektsmeldingDialogDto.AnsettelsePeriodeDto(ansettelsesperiode.fom(), ansettelsesperiode.tom());
        }
        return null;
    }

    private List<Arbeidsforhold> hentArbeidsforholdHosArbeidsgiver(PersonIdent fødselsnummer, Arbeidsgiver arbeidsgiver, LocalDate dato) {
        return filtrerArbeidsforholdHosArbeidsgiver(arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, dato), arbeidsgiver);
    }

    private List<Arbeidsforhold> hentArbeidsforholdHosArbeidsgiver(PersonIdent fødselsnummer,
                                                                   Arbeidsgiver arbeidsgiver,
                                                                   LocalDate dato1,
                                                                   LocalDate dato2) {
        var tidligsteDato = dato1.isBefore(dato2) ? dato1 : dato2;
        var senesteDato = dato1.isAfter(dato2) ? dato1 : dato2;
        return filtrerArbeidsforholdHosArbeidsgiver(arbeidsforholdTjeneste.hentArbeidsforhold(fødselsnummer, tidligsteDato, senesteDato), arbeidsgiver);
    }

    private static List<Arbeidsforhold> filtrerArbeidsforholdHosArbeidsgiver(List<Arbeidsforhold> arbeidsforhold, Arbeidsgiver arbeidsgiver) {
        return arbeidsforhold.stream()
            .filter(a -> a.organisasjonsnummer().equals(arbeidsgiver.orgnr()))
            .filter(a -> ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD.equals(a.type()))
            .toList();
    }

    private static boolean erAnsattPåDato(Arbeidsforhold.Ansettelsesperiode ansettelsesperiode, LocalDate dato) {
        if (ansettelsesperiode == null) {
            // Skal ikke skje: aareg-services filtrerer bort forhold uten ansettelsesperiode i spørringen
            LOG.warn("Arbeidsforhold fra Aa-reg manglet ansettelsesperiode, kan ikke bekrefte ansettelse på {}", dato);
            return false;
        }
        return !dato.isBefore(ansettelsesperiode.fom()) && !dato.isAfter(ansettelsesperiode.tom());
    }

    private boolean innnenforIntervallÅr(LocalDate førsteUttaksdato, LocalDate førsteFraværsdag) {
        if (førsteUttaksdato == null) {
            return false;
        }
        return (førsteUttaksdato.isEqual(førsteFraværsdag) || førsteUttaksdato.isBefore(førsteFraværsdag)) && førsteUttaksdato.isAfter(LocalDate.now()
            .minusYears(3));
    }

    private InntektsmeldingDialogDto.InnsenderDto lagInnmelderDto(Ytelsetype ytelsetype) {
        if (!KontekstHolder.harKontekst() || !IdentType.EksternBruker.equals(KontekstHolder.getKontekst().getIdentType())) {
            throw new IllegalStateException("Mangler innlogget bruker kontekst.");
        }
        var pid = KontekstHolder.getKontekst().getUid();
        var personInfo = finnPersoninfo(PersonIdent.fra(pid), ytelsetype);
        return new InntektsmeldingDialogDto.InnsenderDto(personInfo.fornavn(), personInfo.mellomnavn(), personInfo.etternavn(),
            personInfo.telefonnummer());
    }

    private InntektsmeldingDialogDto.InntektsopplysningerDto lagInntekterDto(PersonInfo personinfo,
                                                                             LocalDate skjæringstidspunkt,
                                                                             Arbeidsgiver arbeidsgiver) {
        var harJobbetHeleBeregningsperioden = fellesGrunnlagTjeneste.harJobbetHeleBeregningsperioden(personinfo, skjæringstidspunkt, arbeidsgiver);
        var inntektsopplysninger = inntektTjeneste.hentInntekt(personinfo.aktørId(), skjæringstidspunkt, LocalDate.now(),
            arbeidsgiver, harJobbetHeleBeregningsperioden);
        var inntekter = inntektsopplysninger.måneder()
            .stream()
            .map(i -> new InntektsmeldingDialogDto.InntektsopplysningerDto.MånedsinntektDto(i.månedÅr().atDay(1),
                i.månedÅr().atEndOfMonth(),
                i.beløp(),
                i.status()))
            .toList();
        return new InntektsmeldingDialogDto.InntektsopplysningerDto(inntektsopplysninger.gjennomsnitt(), inntekter);
    }

    private InntektsmeldingDialogDto.OrganisasjonInfoResponseDto lagOrganisasjonDto(Arbeidsgiver arbeidsgiver) {
        var orgdata = organisasjonTjeneste.finnOrganisasjon(arbeidsgiver);
        return new InntektsmeldingDialogDto.OrganisasjonInfoResponseDto(orgdata.navn(), orgdata.orgnr());
    }

    public Optional<SlåOppArbeidstakerResponseDto> finnArbeidsforholdForFnr(PersonInfo personInfo,
                                                                            LocalDate førsteFraværsdag) {
        var arbeidsforholdSøkerHarHosArbeidsgiver = arbeidstakerTjeneste.finnSøkersArbeidsforholdSomArbeidsgiverHarTilgangTil(personInfo.fødselsnummer(),
            førsteFraværsdag);
        if (arbeidsforholdSøkerHarHosArbeidsgiver.isEmpty()) {
            return Optional.empty();
        }

        var arbeidsforholdDto = arbeidsforholdSøkerHarHosArbeidsgiver.stream()
            .map(a -> new SlåOppArbeidstakerResponseDto.ArbeidsforholdDto(organisasjonTjeneste.finnOrganisasjon(Arbeidsgiver.fra(a.organisasjonsnummer())).navn(),
                a.organisasjonsnummer()))
            .collect(Collectors.toSet());
        return Optional.of(new SlåOppArbeidstakerResponseDto(personInfo.fornavn(),
            personInfo.mellomnavn(),
            personInfo.etternavn(),
            arbeidsforholdDto,
            personInfo.kjønn()));
    }


    public Optional<SlåOppArbeidstakerResponseDto> hentSøkerinfoOgOrganisasjonerArbeidsgiverHarTilgangTil(PersonInfo personInfo) {
        var organisasjonerArbeidsgiverHarTilgangTil = arbeidstakerTjeneste.finnOrganisasjonerArbeidsgiverHarTilgangTil(personInfo.fødselsnummer());

        var organisasjoner = organisasjonerArbeidsgiverHarTilgangTil.stream()
            .flatMap(orgnrDto -> organisasjonTjeneste.finnOrganisasjonOptional(orgnrDto)
                .map(org -> new SlåOppArbeidstakerResponseDto.ArbeidsforholdDto(org.navn(), orgnrDto.orgnr()))
                .stream())
            .collect(Collectors.toSet());
        return Optional.of(new SlåOppArbeidstakerResponseDto(UKJENT_NAVN,
            null,
            UKJENT_NAVN,
            organisasjoner,
            PersonInfo.Kjønn.UKJENT));
    }

    public PersonInfo finnPersoninfo(PersonIdent fødselsnummer, Ytelsetype ytelsetype) {
        return personTjeneste.hentPersonFraIdent(fødselsnummer, ytelsetype);
    }

    public List<ForespørselDto> finnForespørslerSisteTreÅr(Ytelsetype ytelsetype, LocalDate førsteFraværsdag, AktørId aktørId) {
        return forespørselBehandlingTjeneste.finnForespørslerForAktørId(aktørId, ytelsetype).stream()
            .filter(eksF -> innnenforIntervallÅr(eksF.førsteUttaksdato(), førsteFraværsdag))
            .toList();
    }

    public boolean finnesOrgnummerIAaregPåPerson(PersonIdent personIdent,
                                                 String organisasjonsnummer,
                                                 LocalDate førsteUttaksdato) {
        var fom = førsteUttaksdato.minusYears(1);
        var tom = førsteUttaksdato.plusYears(1);
        return arbeidsforholdTjeneste.hentArbeidsforhold(personIdent, fom, tom).stream()
            .filter(arbeidsforhold -> arbeidsforhold.organisasjonsnummer().equals(organisasjonsnummer))
            .anyMatch(arbeidsforhold -> overlapperPeriode(fom, tom,
                arbeidsforhold.ansettelsesperiode().fom(),
                arbeidsforhold.ansettelsesperiode().tom()));
    }

    private boolean overlapperPeriode(LocalDate fom, LocalDate tom, LocalDate ansattFom, LocalDate ansattTom) {
        return !ansattFom.isAfter(tom) && !ansattTom.isBefore(fom);
    }
}
