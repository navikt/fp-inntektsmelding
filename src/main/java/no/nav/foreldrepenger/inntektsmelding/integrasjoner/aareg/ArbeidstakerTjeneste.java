package no.nav.foreldrepenger.inntektsmelding.integrasjoner.aareg;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import no.nav.foreldrepenger.inntektsmelding.typer.kodeverk.ArbeidsforholdType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import no.nav.foreldrepenger.inntektsmelding.integrasjoner.person.PersonIdent;
import no.nav.foreldrepenger.inntektsmelding.pip.AltinnTilgangTjeneste;
import no.nav.foreldrepenger.inntektsmelding.typer.domene.Arbeidsgiver;
import no.nav.vedtak.exception.ManglerTilgangException;

@ApplicationScoped
public class ArbeidstakerTjeneste {
    private static final Logger LOG = LoggerFactory.getLogger(ArbeidstakerTjeneste.class);
    private ArbeidsforholdTjeneste arbeidsforholdTjeneste;
    private AltinnTilgangTjeneste altinnTilgangTjeneste;

    public ArbeidstakerTjeneste() {
        // CDI
    }

    @Inject
    public ArbeidstakerTjeneste(ArbeidsforholdTjeneste arbeidsforholdTjeneste, AltinnTilgangTjeneste altinnTilgangTjeneste) {
        this.arbeidsforholdTjeneste = arbeidsforholdTjeneste;
        this.altinnTilgangTjeneste = altinnTilgangTjeneste;
    }

    public List<Arbeidsforhold> finnSøkersArbeidsforholdSomArbeidsgiverHarTilgangTil(PersonIdent ident, LocalDate førsteFraværsdag) {
        var alleArbeidsforholdTilSøker = arbeidsforholdTjeneste.hentArbeidsforhold(ident, førsteFraværsdag)
            .stream()
            .filter(af -> ArbeidsforholdType.ORDINÆRT_ARBEIDSFORHOLD.equals(af.type())
                || ArbeidsforholdType.MARITIMT_ARBEIDSFORHOLD.equals(af.type()))
            .toList();
        LOG.info("Fant {} arbeidsforhold i Aa-registeret for {}", alleArbeidsforholdTilSøker.size(), ident);

        if (alleArbeidsforholdTilSøker.isEmpty()) {
            LOG.info("Fant ingen arbeidsforhold i Aa-registeret for {}", ident);
            return Collections.emptyList();
        }

        var arbeidsforholdArbeidsgiverHarTilgangTil = alleArbeidsforholdTilSøker.stream()
            .filter(dto -> altinnTilgangTjeneste.harTilgangTilBedriften(dto.organisasjonsnummer()))
            .toList();

        if (alleArbeidsforholdTilSøker.size() > arbeidsforholdArbeidsgiverHarTilgangTil.size()) {
            LOG.info("Innsender har tilgang til {} av {} arbeidsforhold for {}", arbeidsforholdArbeidsgiverHarTilgangTil.size(), alleArbeidsforholdTilSøker.size(), ident);
        }

        LOG.info("Returnerer informasjon om arbeidsforhold for {}", ident);
        return arbeidsforholdArbeidsgiverHarTilgangTil;
    }

    public void sjekkAtSøkerHarArbeidsforholdHosArbeidsgiver(PersonIdent ident, LocalDate førsteFraværsdag, Arbeidsgiver arbeidsgiver) {
        var harArbeidsforhold = finnSøkersArbeidsforholdSomArbeidsgiverHarTilgangTil(ident, førsteFraværsdag).stream()
            .anyMatch(arbeidsforhold -> arbeidsgiver.orgnr().equals(arbeidsforhold.organisasjonsnummer()));
        if (!harArbeidsforhold) {
            throw new ManglerTilgangException("IM-00403", "Søker har ikke et registrert arbeidsforhold hos bedriften.");
        }
    }

    public List<Arbeidsgiver> finnOrganisasjonerArbeidsgiverHarTilgangTil(PersonIdent ident) {
        var organisasjoner = altinnTilgangTjeneste.hentBedrifterArbeidsgiverHarTilgangTil().stream()
            .map(Arbeidsgiver::new)
            .toList();

        LOG.info("Arbeidsgiver har tilgang til følgende organisasjoner {} for {}", organisasjoner, ident);

        return organisasjoner;
    }
}
