package no.nav.foreldrepenger.inntektsmelding.server.app.internal;

import java.util.Set;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

import no.nav.foreldrepenger.inntektsmelding.server.app.internal.rest.HealtCheckRest;
import no.nav.foreldrepenger.inntektsmelding.server.app.internal.rest.PrometheusRestService;

@ApplicationPath(InternalApiConfig.API_URI)
public class InternalApiConfig extends Application {

    public static final String API_URI = "/internal";

    @Override
    public Set<Class<?>> getClasses() {
        return Set.of(HealtCheckRest.class, PrometheusRestService.class);
    }
}
