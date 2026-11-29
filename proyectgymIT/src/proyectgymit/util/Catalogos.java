package proyectgymit.util;

import java.util.LinkedHashMap;
import java.util.Map;

/** Valores de los combos. Deben coincidir con los ENUM / valores de la base de datos (ver schema.sql). */
public final class Catalogos {
    private Catalogos() {}
    /** Plan -> duración sugerida en días. */
    public static final Map<String, Integer> PLANES = new LinkedHashMap<>();
    /** Plan -> precio fijo en pesos (la caja no permite cambiarlo). */
    public static final Map<String, Double> PRECIOS = new LinkedHashMap<>();
    static {
        PLANES.put("MENSUAL", 30);
        PLANES.put("TRIMESTRAL", 90);
        PLANES.put("SEMESTRAL", 180);
        PLANES.put("ANUAL", 365);
        PRECIOS.put("MENSUAL", 300.0);
        PRECIOS.put("TRIMESTRAL", 500.0);
        PRECIOS.put("SEMESTRAL", 950.0);
        PRECIOS.put("ANUAL", 1450.0);
    }
    public static double precio(String plan) { Double v = PRECIOS.get(plan); return v == null ? 0 : v; }
    public static final String[] METODOS_PAGO = {"EFECTIVO", "TARJETA", "TRANSFERENCIA"};
    public static final String[] ESTADOS_MEMBRESIA = {"ACTIVA", "VENCIDA", "CANCELADA"};
    public static final String[] ROLES = {"ADMIN", "RECEPCION", "ENTRENADOR", "CLIENTE"};
    public static final String[] GRUPOS_MUSCULARES = {"Pecho", "Espalda", "Piernas", "Hombros", "Brazos", "Core", "Cardio", "Cuerpo completo"};
}
