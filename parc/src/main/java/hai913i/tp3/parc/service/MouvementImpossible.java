package hai913i.tp3.parc.service;

/**
 * Le mouvement demandé contredit l'état du parc.
 * Plus aucun vélo à retirer, ou plus aucune borne libre pour en déposer un.
 */
public class MouvementImpossible extends RuntimeException {

    /** Le motif, stable et typé, utilisé par le journal. */
    public enum Cause { AUCUN_VELO, VELO_INCONNU, VELO_PAS_EN_COURSE, BORNES_PLEINES }

    private final Cause motif;

    public MouvementImpossible(Cause motif, String message) {
        super(message);
        this.motif = motif;
    }

    public Cause motif() {
        return motif;
    }
}