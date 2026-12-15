package no.nav.foreldrepenger.inntektsmelding.server.app.api;

import java.util.HashSet;
import java.util.Set;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

import no.nav.foreldrepenger.inntektsmelding.forespørsel.rest.ForespørselRest;
import no.nav.foreldrepenger.inntektsmelding.imapi.rest.forespørsel.ForespørselApiRest;
import no.nav.foreldrepenger.inntektsmelding.imapi.rest.inntekt.InntektApiRest;
import no.nav.foreldrepenger.inntektsmelding.imapi.rest.inntektsmelding.InntektsmeldingApiRest;
import no.nav.foreldrepenger.inntektsmelding.imdialog.rest.InntektsmeldingDialogRest;
import no.nav.foreldrepenger.inntektsmelding.imdialog.rest.aginitiert.ArbeidsgiverinitiertDialogRest;
import no.nav.foreldrepenger.inntektsmelding.imdialog.rest.kvittering.PdfDokumentRest;
import no.nav.foreldrepenger.inntektsmelding.overstyring.rest.InntektsmeldingFpsakRest;
import no.nav.foreldrepenger.inntektsmelding.server.auth.AutentiseringAnnoteringFilter;
import no.nav.vedtak.server.rest.AuthenticationFilter;
import no.nav.vedtak.server.rest.FpRestJacksonFeature;
import no.nav.vedtak.server.rest.RestSecureLogFeature;

@ApplicationPath(ApiConfig.API_URI)
public class ApiConfig extends Application {

    public static final String API_URI = "/api";

    @Override
    public Set<Class<?>> getClasses() {
        var classes = new HashSet<>(getApplicationClasses());
        classes.add(AuthenticationFilter.class);
        classes.add(FpRestJacksonFeature.class);
        // Sørger for logging av feil (validering og annet) til sikkerlogg
        classes.add(RestSecureLogFeature.class);
        // Sikkerhet - lokal "tilleggsautentisering" sjekker match IdentType og Annotering
        classes.add(AutentiseringAnnoteringFilter.class);
        return Set.copyOf(classes);
    }

    private Set<Class<?>> getApplicationClasses() {
        return Set.of(ForespørselRest.class,
            InntektsmeldingDialogRest.class,
            InntektsmeldingFpsakRest.class,
            ArbeidsgiverinitiertDialogRest.class,
            PdfDokumentRest.class,
            ForespørselApiRest.class,
            InntektsmeldingApiRest.class,
            InntektApiRest.class);
    }

}
