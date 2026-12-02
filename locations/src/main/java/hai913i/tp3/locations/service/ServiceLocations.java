package hai913i.tp3.locations.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import hai913i.tp3.locations.depot.LocationDepot;
import hai913i.tp3.locations.domaine.Location;
import hai913i.tp3.locations.domaine.Tarif;
import hai913i.tp3.locations.parc.MouvementDistant;
import hai913i.tp3.locations.parc.ParcDistant;
import hai913i.tp3.locations.parc.StationDistante;
import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import io.opentelemetry.instrumentation.annotations.SpanAttribute;
import io.opentelemetry.instrumentation.annotations.WithSpan;

/**
 * Les règles de la location.
 *
 * <p>C'est la couche qui porte les décisions du métier :
 * qui a le droit de louer, quel vélo sort, combien coûte un trajet.
 * Elle s'appuie sur trois collaborateurs :
 * le registre des locations,
 * le parc (derrière un port, {@link ParcDistant})
 * et une horloge.</p>
 *
 * <p>Elle ignore qu'il existe un protocole HTTP.
 * Elle rend des objets du métier ou lève une faute du métier.</p>
 */
@Service
public class ServiceLocations {
    private static final Logger JOURNAL = LoggerFactory.getLogger(ServiceLocations.class);
    private static final Tracer TRACEUR = GlobalOpenTelemetry.getTracer("hai913i.tp3.locations");
    private final LocationDepot depot;
    private final ParcDistant parc;
    private final Abonnes abonnes;
    private final Clock horloge;

    ServiceLocations(LocationDepot depot, ParcDistant parc, Abonnes abonnes, Clock horloge) {
        this.depot = depot;
        this.parc = parc;
        this.abonnes = abonnes;
        this.horloge = horloge;
    }

    /** Les stations, telles que le parc les décrit. */
    public List<StationDistante> stations() {
        return parc.stations();
    }

    public List<Location> locations() {
        return depot.toutes();
    }

    public Location location(String reference) {
        return depot.parReference(reference)
                .orElseThrow(() -> new LocationIntrouvable(reference));
    }

    /**
     * Ouvre une location.
     * Vérifie l'abonné, fait retirer un vélo par le parc,
     * et enregistre le départ.
     *
     * <p>Le mot de passe sert à {@link Abonnes#verifier} et s'arrête là.
     * De l'adresse, seul le domaine est conservé.</p>
     *
     * @throws AbonneRefuse l'abonné n'a pas été reconnu
     */
    @WithSpan("ouverture-location")
    public Location ouvrir(@SpanAttribute("station.depart") String codeStation, String courriel, String motDePasse) {
        String domaine = abonnes.verifier(courriel, motDePasse);
        MouvementDistant mouvement = parc.retirer(codeStation);
        Location location = depot.ouvrir(mouvement.identifiantVelo(), codeStation,
                horloge.instant(), domaine);
        JOURNAL.atInfo()
                .addKeyValue("reference", location.reference())
                .addKeyValue("station.depart", codeStation)
                .addKeyValue("velo", mouvement.identifiantVelo())
                .addKeyValue("abonne.domaine", domaine)
                .log("location.ouverte");
        return location;
    }

    /**
     * Clôture une location.
     * Fait déposer le vélo par le parc,
     * puis calcule la durée et le montant.
     *
     * @throws LocationIntrouvable    la référence est inconnue
     * @throws LocationDejaCloturee   le vélo a déjà été rendu
     */
    public Location restituer(String reference, String codeStation) {
        Span span = TRACEUR.spanBuilder("cloture-location").startSpan();
        try (Scope ignore = span.makeCurrent()) {
            Location location = location(reference);
            if (!location.enCours()) {
                throw new LocationDejaCloturee(reference);
            }
            parc.deposer(codeStation, location.identifiantVelo());
            Instant fin = horloge.instant();
            int duree = Tarif.dureeMinutes(location.debut(), fin);
            BigDecimal montant = Tarif.montant(duree);
            int centimes = montant.movePointRight(2).intValueExact();
            Location cloturee = depot.cloturer(reference, codeStation, fin, duree, montant);
            span.setAttribute("station.arrivee", codeStation);
            span.setAttribute("duree.minutes", duree);
            span.setAttribute("montant.centimes", centimes);
            JOURNAL.atInfo()
                    .addKeyValue("reference", reference)
                    .addKeyValue("station.arrivee", codeStation)
                    .addKeyValue("duree.minutes", duree)
                    .addKeyValue("montant.centimes", centimes)
                    .log("location.restituee");
            return cloturee;
        } catch (RuntimeException e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, e.getClass().getSimpleName());
            throw e;
        } finally {
            span.end();
        }
    }

    /**
     * Établit le rapport d'exploitation d'une location.
     *
     * <p>Pour cela, il faut une donnée que seul le parc sait calculer,
     * mais la calculer prend du temps.
     * C'est l'opération dont l'exploitation se plaint.</p>
     *
     * @throws LocationIntrouvable la référence est inconnue
     */
    @WithSpan("rapport-exploitation")
    public Rapport rapport(String reference) {
        Location location = location(reference);
        Span.current().setAttribute("station.depart", location.codeDepart());
        int indice = parc.indiceRotation(location.codeDepart());
        int locationsDepuis = depot.comptePourDepart(location.codeDepart());
        return new Rapport(reference, location.codeDepart(), indice, locationsDepuis);
    }
}