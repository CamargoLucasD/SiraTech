package backend;

public class GeofenceService {
    private static final double RAIO_TERRA_KM = 6371.0;

    public double calcularDistanciaMetros(double lat1, double lon1,
                                          double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return RAIO_TERRA_KM * c * 1000;
    }

    public String verificarStatus(Localizacao loc, Fazenda fazenda) {
        // A cerca da fazenda (no jogo e no mapa do sistema) é um quadrado: vai "raio" metros
        // para cada lado a partir do centro. Antes era um círculo, e a vaca no canto do pasto
        // (ainda dentro da cerca) virava "Fora" e gerava alerta falso.
        double cos = Math.cos(Math.toRadians(fazenda.getLatitudeCentro()));
        double dx = (loc.getLongitude() - fazenda.getLongitudeCentro()) * 111320.0 * cos;
        double dy = (loc.getLatitude() - fazenda.getLatitudeCentro()) * 111320.0;
        double distancia = Math.max(Math.abs(dx), Math.abs(dy));
        double raio      = fazenda.getRaioMetros() > 0 ? fazenda.getRaioMetros() : 500.0;
        double tolerancia = fazenda.getToleranciaMetros();

        if (distancia <= raio - tolerancia) return "Dentro";
        else if (distancia <= raio + tolerancia) return "Limite";
        else return "Fora";
    }

    public boolean estaDentro(Localizacao loc, Fazenda fazenda) {
        return "Dentro".equals(verificarStatus(loc, fazenda));
    }
}
