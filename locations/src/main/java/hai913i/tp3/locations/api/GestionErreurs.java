package hai913i.tp3.locations.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import hai913i.tp3.locations.parc.MouvementRefuse;
import hai913i.tp3.locations.parc.ParcIndisponible;
import hai913i.tp3.locations.parc.StationInconnue;
import hai913i.tp3.locations.service.AbonneRefuse;
import hai913i.tp3.locations.service.LocationDejaCloturee;
import hai913i.tp3.locations.service.LocationIntrouvable;

/**
 * Le seul endroit du service qui traduise une faute du métier en réponse
 * HTTP au format {@code ProblemDetail} de la RFC 9457.
 *
 * <p>Un refus du parc reste un conflit (409), tandis qu'une indisponibilité du
 * parc devient une indisponibilité de ce service (503).
 * Un appelant qui ne verrait qu'un code 500
 * ne saurait pas lequel des deux services est en cause.</p>
 */
@RestControllerAdvice
public class GestionErreurs {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GestionErreurs.class);

    private static void refus(String etape, Exception faute, HttpStatus statut) {
        JOURNAL.atWarn()
                .addKeyValue("etape", etape)
                .addKeyValue("cause", faute.getClass().getSimpleName())
                .addKeyValue("statut", statut.value())
                .log("location.refusee");
    }

    @ExceptionHandler({LocationIntrouvable.class, StationInconnue.class})
    public ProblemDetail introuvable(RuntimeException faute) {
        refus(faute instanceof StationInconnue ? "parc" : "location", faute, HttpStatus.NOT_FOUND);
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, faute.getMessage());
    }

    @ExceptionHandler({LocationDejaCloturee.class, MouvementRefuse.class})
    public ProblemDetail conflit(RuntimeException faute) {
        refus(faute instanceof MouvementRefuse ? "parc" : "restitution", faute, HttpStatus.CONFLICT);
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, faute.getMessage());
    }

    @ExceptionHandler(AbonneRefuse.class)
    public ProblemDetail refuse(AbonneRefuse faute) {
        refus("abonne", faute, HttpStatus.UNAUTHORIZED);
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, faute.getMessage());
    }

    @ExceptionHandler(ParcIndisponible.class)
    public ProblemDetail indisponible(ParcIndisponible faute) {
        JOURNAL.atError()
                .addKeyValue("etape", "parc")
                .addKeyValue("cause", faute.getClass().getSimpleName())
                .addKeyValue("statut", 503)
                .setCause(faute)
                .log("location.refusee");
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, faute.getMessage());
    }
}
