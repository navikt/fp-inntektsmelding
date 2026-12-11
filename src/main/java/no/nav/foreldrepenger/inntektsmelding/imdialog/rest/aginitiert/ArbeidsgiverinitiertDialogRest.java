package no.nav.foreldrepenger.inntektsmelding.imdialog.rest.aginitiert;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.Comparator;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import no.nav.foreldrepenger.inntektsmelding.imdialog.tjenester.GrunnlagDtoTjeneste;
import no.nav.foreldrepenger.inntektsmelding.imdialog.tjenester.UregistrertValiderer;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.aareg.ArbeidstakerTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.fpsak.FpsakFagsak;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.fpsak.FpsakTjeneste;
import no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.PersonIdent;
import no.nav.foreldrepenger.inntektsmelding.server.auth.api.AutentisertMedTokenX;
import no.nav.foreldrepenger.inntektsmelding.server.auth.api.Tilgangskontrollert;
import no.nav.foreldrepenger.inntektsmelding.server.exceptions.InntektsmeldingException;
import no.nav.foreldrepenger.inntektsmelding.server.tilgangsstyring.Tilgang;
import no.nav.foreldrepenger.inntektsmelding.typer.domene.Arbeidsgiver;
import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.Ytelsetype;
import no.nav.vedtak.feil.FeilDto;
import no.nav.vedtak.log.mdc.MDCOperations;

@AutentisertMedTokenX
@RequestScoped
@Transactional
@Consumes(MediaType.APPLICATION_JSON)
@Path(ArbeidsgiverinitiertDialogRest.BASE_PATH)
public class ArbeidsgiverinitiertDialogRest {
    public static final String BASE_PATH = "/arbeidsgiverinitiert";
    private static final Logger LOG = LoggerFactory.getLogger(ArbeidsgiverinitiertDialogRest.class);
    private static final String HENT_ARBEIDSFORHOLD = "/arbeidsforhold";
    private static final String HENT_ARBEIDSGIVERE_FOR_UREGISTRERT = "/arbeidsgivereForUregistrert";
    private static final String HENT_OPPLYSNINGER = "/opplysninger";
    private static final String HENT_OPPLYSNINGER_UREGISTRERT = "/opplysningerUregistrert";

    private GrunnlagDtoTjeneste grunnlagDtoTjeneste;
    private FpsakTjeneste fpsakTjeneste;
    private Tilgang tilgang;
    private ArbeidstakerTjeneste arbeidstakerTjeneste;

    ArbeidsgiverinitiertDialogRest() {
        // CDI
    }

    @Inject
    public ArbeidsgiverinitiertDialogRest(GrunnlagDtoTjeneste grunnlagDtoTjeneste,
                                          FpsakTjeneste fpsakTjeneste,
                                          Tilgang tilgang,
                                          ArbeidstakerTjeneste arbeidstakerTjeneste) {
        this.grunnlagDtoTjeneste = grunnlagDtoTjeneste;
        this.fpsakTjeneste = fpsakTjeneste;
        this.tilgang = tilgang;
        this.arbeidstakerTjeneste = arbeidstakerTjeneste;
    }

    @POST
    @Path(HENT_ARBEIDSFORHOLD)
    @Produces(MediaType.APPLICATION_JSON + ";charset=utf-8")
    @Tilgangskontrollert
    public Response hentArbeidsforhold(@Valid @NotNull HentArbeidsgiverRequest request) {
        LOG.info("Henter arbeidsforhold for søker {}", request.fødselsnummer());
        var personInfo = grunnlagDtoTjeneste.finnPersoninfo(request.fødselsnummer(), request.ytelseType());
        if (personInfo == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        var aktørId = personInfo.aktørId();
        var eksisterendeForepørslersisteTreÅr = grunnlagDtoTjeneste.finnForespørslerSisteTreÅr(request.ytelseType(),
            request.førsteFraværsdag(),
            aktørId);
        if (eksisterendeForepørslersisteTreÅr.isEmpty()) {
            LOG.info("Fant ikke forespørsel siste tre år for aktør {}, spør fpsak.", aktørId);

            var sakerIFpsak = fpsakTjeneste.henterInfoOmSakIFagsystem(aktørId, request.ytelseType());
            var finnesYtelseIFpsak = sakerIFpsak.stream().anyMatch(s -> s.statusInntektsmelding().equals(FpsakFagsak.StatusSakInntektsmelding.ÅPEN_FOR_BEHANDLING));

            if (!finnesYtelseIFpsak) {
                LOG.info("{}: kan ikke sende inn inntektsmelding for {} for person med aktørId {}",
                    InntektsmeldingException.LokalFeilKode.INGEN_SAK_FUNNET, request.ytelseType(), aktørId);
                throw new InntektsmeldingException(InntektsmeldingException.LokalFeilKode.INGEN_SAK_FUNNET);
            }
        }
        var dto = grunnlagDtoTjeneste.finnArbeidsforholdForFnr(personInfo, request.førsteFraværsdag());
        return dto.map(d -> Response.ok(d).build()).orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    @POST
    @Path(HENT_ARBEIDSGIVERE_FOR_UREGISTRERT)
    @Produces(MediaType.APPLICATION_JSON + ";charset=utf-8")
    @Tilgangskontrollert
    public Response hentArbeidsgivereforUregistrert(@Valid @NotNull ArbeidsgiverinitiertDialogRest.HentArbeidsgivereUregistrert request) {
        LOG.info("Henter personinformasjon for {}, og organisasjoner som innsender har tilgang til", request.fødselsnummer());
        var personInfo = grunnlagDtoTjeneste.finnPersoninfo(request.fødselsnummer(), request.ytelseType());
        if (personInfo == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        var dto = grunnlagDtoTjeneste.hentSøkerinfoOgOrganisasjonerArbeidsgiverHarTilgangTil(personInfo);
        return dto.map(d -> Response.ok(d).build()).orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    @POST
    @Path(HENT_OPPLYSNINGER)
    @Produces(MediaType.APPLICATION_JSON + ";charset=utf-8")
    @Tilgangskontrollert
    public Response hentOpplysninger(@Valid @NotNull OpplysningerRequestDto request) {
        var arbeidsgiver = Arbeidsgiver.fra(request.organisasjonsnummer().orgnr());
        tilgang.sjekkAtArbeidsgiverHarTilgangTilBedrift(arbeidsgiver);
        arbeidstakerTjeneste.sjekkAtSøkerHarArbeidsforholdHosArbeidsgiver(request.fødselsnummer(), request.førsteFraværsdag(), arbeidsgiver);
        LOG.info("Henter opplysninger for søker {}", request.fødselsnummer());
        var dto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertNyansattDialogDto(request.fødselsnummer(),
            request.ytelseType(),
            request.førsteFraværsdag(),
            arbeidsgiver);
        return Response.ok(dto).build();
    }

    @POST
    @Path(HENT_OPPLYSNINGER_UREGISTRERT)
    @Produces(MediaType.APPLICATION_JSON + ";charset=utf-8")
    @Tilgangskontrollert
    public Response hentOpplysningerUregistrert(@Valid @NotNull OpplysningerUregistrertRequestDto request) {
        tilgang.sjekkAtArbeidsgiverHarTilgangTilBedrift(Arbeidsgiver.fra(request.organisasjonsnummer().orgnr()));
        LOG.info("Henter opplysninger for søker {}", request.fødselsnummer());

        var personInfo = grunnlagDtoTjeneste.finnPersoninfo(request.fødselsnummer(), request.ytelseType());
        if (personInfo == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        var aktørId = personInfo.aktørId();

        var sakerIFpsak = fpsakTjeneste.henterInfoOmSakIFagsystem(aktørId, request.ytelseType());
        var infoOmSak = sakerIFpsak.stream()
            .filter(sak -> sak.statusInntektsmelding().equals(FpsakFagsak.StatusSakInntektsmelding.ÅPEN_FOR_BEHANDLING))
            .min(Comparator.comparing(FpsakFagsak::førsteUttaksdato))
            .or(() -> sakerIFpsak.stream().min(Comparator.comparing(FpsakFagsak::førsteUttaksdato)))
            .orElseThrow(() -> new InntektsmeldingException(InntektsmeldingException.LokalFeilKode.INGEN_SAK_FUNNET));

        UregistrertValiderer.validerOmUregistrertKanOpprettes(infoOmSak, request.ytelseType(), personInfo);

        var dto = grunnlagDtoTjeneste.lagArbeidsgiverinitiertUregistrertDialogDto(request.fødselsnummer(),
            request.ytelseType(),
            infoOmSak.førsteUttaksdato(),
            Arbeidsgiver.fra(request.organisasjonsnummer().orgnr()),
            infoOmSak.skjæringstidspunkt());
        return dto.map(d -> Response.ok(d).build()).orElseGet(ArbeidsgiverinitiertDialogRest::ikkeFunnetMedGenerellFeil);
    }

    private static Response ikkeFunnetMedGenerellFeil() {
        var status = Response.Status.NOT_FOUND;
        var callId = Optional.ofNullable(MDCOperations.getCallId()).orElseGet(MDCOperations::generateCallId);
        return Response.status(status)
            .entity(new FeilDto(status.getStatusCode(), "GENERELL", status.getReasonPhrase(), callId))
            .build();
    }

    public record HentArbeidsgivereUregistrert(@Valid @NotNull PersonIdent fødselsnummer, @Valid @NotNull Ytelsetype ytelseType) {
    }
}
