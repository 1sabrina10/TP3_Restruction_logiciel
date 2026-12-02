package hai913i.tp3.parc.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import hai913i.tp3.parc.service.MouvementImpossible;
import hai913i.tp3.parc.service.StationIndisponible;
import hai913i.tp3.parc.service.StationIntrouvable;

/**
 * Le seul endroit du service qui traduise une faute du métier en réponse
 * HTTP au format {@code ProblemDetail} de la RFC 9457.
 *
 */
@RestControllerAdvice
public class GestionErreurs {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GestionErreurs.class);

    private static void refus(String cause, HttpStatus statut) {
        JOURNAL.atWarn()
                .addKeyValue("cause", cause)
                .addKeyValue("statut", statut.value())
                .log("mouvement.refuse");
    }

    @ExceptionHandler(StationIntrouvable.class)
    public ProblemDetail introuvable(StationIntrouvable faute) {
        refus("STATION_INTROUVABLE", HttpStatus.NOT_FOUND);
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, faute.getMessage());
    }

    @ExceptionHandler(MouvementImpossible.class)
    public ProblemDetail conflit(MouvementImpossible faute) {
        refus(faute.motif().name(), HttpStatus.CONFLICT);
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, faute.getMessage());
    }

    @ExceptionHandler(StationIndisponible.class)
    public ProblemDetail indisponible(StationIndisponible faute) {
        refus("STATION_HORS_SERVICE", HttpStatus.SERVICE_UNAVAILABLE);
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, faute.getMessage());
    }
}