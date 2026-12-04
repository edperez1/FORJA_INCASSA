package ni.com.incasa.pesaje.kardex;

/**
 * Dónde está la bobina según su último movimiento vigente.
 *   EN_BODEGA   existencia (SEM, DES, PT): «certificado abierto» del KARDEX.
 *   EN_PLANTA   se despachó a una planta (consumida en proceso).
 *   DESPACHADO  salió a venta, segunda, consumo interno u otro destino.
 *   SIN_UBICAR  registrado pero sin movimientos vigentes.
 *   ANULADO     el registro del certificado se anuló.
 */
public enum EstadoCertificado { EN_BODEGA, EN_PLANTA, DESPACHADO, SIN_UBICAR, ANULADO }
