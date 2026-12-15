package no.nav.foreldrepenger.inntektsmelding.server.app.forvaltning;

import java.util.HashSet;
import java.util.Set;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

import no.nav.foreldrepenger.inntektsmelding.forvaltning.DialogportenForvaltningRestTjeneste;
import no.nav.foreldrepenger.inntektsmelding.forvaltning.ForespørselForvaltningRestTjeneste;
import no.nav.foreldrepenger.inntektsmelding.forvaltning.ProsessTaskRestTjeneste;
import no.nav.foreldrepenger.inntektsmelding.forvaltning.rest.ForespørselVtpRest;
import no.nav.foreldrepenger.inntektsmelding.server.auth.AutentiseringAnnoteringFilter;
import no.nav.foreldrepenger.inntektsmelding.server.openapi.OpenApiRest;
import no.nav.foreldrepenger.konfig.Environment;
import no.nav.vedtak.openapi.OpenApiUtils;
import no.nav.vedtak.server.rest.AuthenticationFilter;
import no.nav.vedtak.server.rest.ForvaltningAuthorizationFilter;
import no.nav.vedtak.server.rest.FpRestJacksonFeature;

@ApplicationPath(ForvaltningApiConfig.API_URI)
public class ForvaltningApiConfig extends Application {

    public static final String API_URI = "/forvaltning/api";
    private static final Environment ENV = Environment.current();

    public ForvaltningApiConfig() {
        var contextPath = ENV.getProperty("context.path", "/fpinntektsmelding");
        OpenApiUtils.setupOpenApi("FP-inntektsmelding - Forvaltning", contextPath, getApplicationClasses(), this);
    }

    @Override
    public Set<Class<?>> getClasses() {
        var classes = new HashSet<>(getApplicationClasses());
        classes.add(AuthenticationFilter.class);
        classes.add(FpRestJacksonFeature.class);
        // Sikkerhet - lokal autentisering - kan antagelig saneres gitt import av abac/BeskyttetRessurs
        classes.add(AutentiseringAnnoteringFilter.class);
        classes.add(ForvaltningAuthorizationFilter.class);
        classes.add(OpenApiRest.class);
        return Set.copyOf(classes);
    }

    private Set<Class<?>> getApplicationClasses() {
        var classes = new HashSet<Class<?>>();
        classes.add(ProsessTaskRestTjeneste.class);
        classes.add(ForespørselForvaltningRestTjeneste.class);
        if (!Environment.current().isProd()) {
            // kun skal være tilgjengelig i dev for testing
            classes.add(DialogportenForvaltningRestTjeneste.class);
        }
        if (Environment.current().isLocal()) {
            classes.add(ForespørselVtpRest.class);
        }
        return classes;
    }

}
