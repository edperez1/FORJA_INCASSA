package ni.com.incasa.pesaje.kardex;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.catalogo.Maquina;
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.catalogo.UnidadMedida;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Lo que viaja entre el frontend y el módulo KARDEX. Pesos en kg con dos decimales. */
public final class KardexDtos {

    private KardexDtos() { }

    static double kg(BigDecimal v) { return v == null ? 0 : v.doubleValue(); }

    /* ===================== Catálogo ===================== */

    public record CentroDto(Long id, String nombre, String abreviatura, String codigoContable, String clase,
                            Long plantaId, String observaciones, boolean activo) {
        public static CentroDto de(Area a) {
            return new CentroDto(a.getId(), a.getNombre(), a.getAbreviatura(), a.getCodigoContable(), a.getClase(),
                    a.getPlantaId(), a.getObservaciones(), a.isActivo());
        }
    }

    public record ProductoDto(Long id, String nombre, String idKardex, String codigoContable, Long familiaId,
                              String familia, String tipoProducto, String calibre, String sae, Long unidadId,
                              String unidad, Double kgPorUnidad, Integer numeroKardex, String observaciones,
                              boolean activo, String codigoAlterno) {
        public static ProductoDto de(Producto p) {
            Area f = p.getFamilia();
            UnidadMedida u = p.getUnidad();
            return new ProductoDto(p.getId(), p.getNombre(), p.getIdKardex(), p.getCodigoContable(),
                    f == null ? null : f.getId(), f == null ? null : f.getAbreviatura(), p.getTipoProducto(),
                    p.getCalibre(), p.getSae(), u == null ? null : u.getId(), u == null ? null : u.getCodigo(),
                    p.getKgPorUnidad() == null ? null : p.getKgPorUnidad().doubleValue(), p.getNumeroKardex(),
                    p.getObservaciones(), p.isActivo(), p.getCodigoAlterno());
        }
    }

    public record MaquinaDto(Long id, String codigo, Long areaId, String area, String descripcion, boolean activa) {
        public static MaquinaDto de(Maquina m) {
            return new MaquinaDto(m.getId(), m.getCodigo(), m.getArea().getId(), m.getArea().getAbreviatura(),
                    m.getDescripcion(), m.isActiva());
        }
    }

    public record UnidadDto(Long id, String nombre, String codigo, Double factorKg, boolean activo) {
        public static UnidadDto de(UnidadMedida u) {
            return new UnidadDto(u.getId(), u.getNombre(), u.getCodigo(),
                    u.getFactorKg() == null ? null : u.getFactorKg().doubleValue(), u.isActivo());
        }
    }

    public record Codigo(String codigo, String nombre) { }

    public record Configuracion(boolean certificadoAutomatico, double zincTeoricoKgPorTonelada,
                                double mermaMaximaPct) { }

    public record Catalogo(List<CentroDto> centros, List<ProductoDto> productos, List<Codigo> tiposProducto,
                           List<MaquinaDto> maquinas, List<UnidadDto> unidades, List<Codigo> tiposMovimiento,
                           Configuracion configuracion) { }

    public record ProductoPeticion(
            @NotBlank(message = "Indica la descripción")
            @Size(max = 160, message = "La descripción admite 160 caracteres") String nombre,
            @Size(max = 24, message = "El Id KARDEX admite 24 caracteres") String idKardex,
            @Size(max = 16, message = "El código contable admite 16 caracteres") String codigoContable,
            Long familiaId,
            @Size(max = 2) String tipoProducto,
            @Size(max = 16, message = "El calibre admite 16 caracteres") String calibre,
            @Size(max = 12, message = "El SAE admite 12 caracteres") String sae,
            Long unidadId,
            @DecimalMin(value = "0.0001", message = "Los kg por unidad deben ser mayores que cero") BigDecimal kgPorUnidad,
            Integer numeroKardex,
            @Size(max = 300) String observaciones,
            Boolean activo) { }

    public record CentroPeticion(
            @NotBlank(message = "Indica el nombre")
            @Size(max = 80, message = "El nombre admite 80 caracteres") String nombre,
            @NotBlank(message = "Indica la abreviatura")
            @Size(max = 8, message = "La abreviatura admite 8 caracteres") String abreviatura,
            @Size(max = 8, message = "El código contable admite 8 caracteres") String codigoContable,
            @NotBlank(message = "Indica la clase") String clase,
            Long plantaId,
            @Size(max = 300) String observaciones,
            Boolean activo) { }

    public record MaquinaPeticion(
            @NotBlank(message = "Indica el código de la máquina")
            @Size(max = 10, message = "El código admite 10 caracteres") String codigo,
            @NotNull(message = "Elige la planta") Long areaId,
            @Size(max = 120) String descripcion,
            Boolean activa) { }

    /* ===================== Movimientos ===================== */

    public record MovimientoDto(Long id, String tipo, String tipoNombre, LocalDate fecha,
                                Long productoId, String producto, String codigoContable, String idKardex,
                                Long origenId, String origen, Long destinoId, String destino,
                                double pesoKg, Double cantidad, String unidad,
                                Long certificadoId, String certificado, Long pesajeId, Long produccionId,
                                Long maquinaId, String maquina, String turno, String documento,
                                String observaciones, String registro, Integer filaOrigen,
                                String creadoPor, Instant creadoEn, Instant modificadoEn, String modificadoPor,
                                Instant anuladoEn, String anuladoPor, String motivoAnulacion) {
        public static MovimientoDto de(Movimiento m) {
            Producto p = m.getProducto();
            Area o = m.getOrigen(), d = m.getDestino();
            return new MovimientoDto(m.getId(), m.getTipo().name(), m.getTipo().nombre(), m.getFecha(),
                    p.getId(), p.getNombre(), p.getCodigoContable(), p.getIdKardex(),
                    o == null ? null : o.getId(), o == null ? null : o.etiqueta(),
                    d == null ? null : d.getId(), d == null ? null : d.etiqueta(),
                    kg(m.getPesoKg()), m.getCantidad() == null ? null : m.getCantidad().doubleValue(),
                    m.getUnidad() == null ? null : m.getUnidad().getCodigo(),
                    m.getCertificado() == null ? null : m.getCertificado().getId(),
                    m.getCertificado() == null ? null : m.getCertificado().getNumero(),
                    m.getPesajeId(), m.getProduccionId(),
                    m.getMaquina() == null ? null : m.getMaquina().getId(),
                    m.getMaquina() == null ? null : m.getMaquina().getCodigo(),
                    m.getTurno(), m.getDocumento(), m.getObservaciones(), m.getRegistro(), m.getFilaOrigen(),
                    m.getCreadoPor(), m.getCreadoEn(), m.getModificadoEn(), m.getModificadoPor(),
                    m.getAnuladoEn(), m.getAnuladoPor(), m.getMotivoAnulacion());
        }
    }

    public record MovimientoPeticion(
            @NotBlank(message = "Elige el tipo de movimiento") String tipo,
            @NotNull(message = "Indica la fecha") LocalDate fecha,
            @NotNull(message = "Elige el producto") Long productoId,
            Long origenId,
            Long destinoId,
            BigDecimal pesoKg,
            BigDecimal cantidad,
            Long unidadId,
            @Size(max = 20, message = "El número de certificado admite 20 caracteres") String certificado,
            Long pesajeId,
            Long produccionId,
            Long maquinaId,
            @Size(max = 1) String turno,
            @Size(max = 40, message = "El documento admite 40 caracteres") String documento,
            @Size(max = 500, message = "Las observaciones admiten 500 caracteres") String observaciones) { }

    public record MovimientoCorreccion(
            @Size(max = 40) String documento,
            @Size(max = 500) String observaciones,
            @Size(max = 1) String turno,
            Long maquinaId,
            Boolean quitarMaquina) { }

    public record Pagina<T>(List<T> datos, Map<String, Object> meta) { }

    /* ===================== Certificados ===================== */

    public record CertificadoDto(Long id, String numero, Long productoId, String producto, String codigoContable,
                                 double pesoKg, LocalDate fecha, Long areaEmisoraId, String areaEmisora,
                                 Long pesajeId, String registro, String estado, Long areaActualId,
                                 String areaActual, String observaciones, String creadoPor, Instant creadoEn,
                                 Instant anuladoEn, String anuladoPor, String motivoAnulacion,
                                 List<MovimientoDto> movimientos, List<String> alertas) {
        public static CertificadoDto de(Certificado c, List<MovimientoDto> movs, List<String> alertas) {
            Producto p = c.getProducto();
            Area e = c.getAreaEmisora(), a = c.getAreaActual();
            return new CertificadoDto(c.getId(), c.getNumero(), p.getId(), p.getNombre(), p.getCodigoContable(),
                    kg(c.getPesoKg()), c.getFecha(), e == null ? null : e.getId(), e == null ? null : e.etiqueta(),
                    c.getPesajeId(), c.getRegistro(), c.getEstado().name(), a == null ? null : a.getId(),
                    a == null ? null : a.etiqueta(), c.getObservaciones(), c.getCreadoPor(), c.getCreadoEn(),
                    c.getAnuladoEn(), c.getAnuladoPor(), c.getMotivoAnulacion(), movs, alertas);
        }
    }

    public record CertificadoPeticion(
            @NotBlank(message = "Indica el número de certificado")
            @Size(max = 20, message = "El número admite 20 caracteres") String numero,
            @NotNull(message = "Elige el producto") Long productoId,
            @NotNull(message = "Indica el peso certificado")
            @DecimalMin(value = "0.01", message = "El peso debe ser mayor que cero") BigDecimal pesoKg,
            @NotNull(message = "Indica la fecha") LocalDate fecha,
            Long areaEmisoraId,
            Long pesajeId,
            @Size(max = 500) String observaciones) { }

    public record CertificadoCorreccion(Long pesajeId, Boolean quitarPesaje, @Size(max = 500) String observaciones) { }

    /* ===================== Reportes ===================== */

    public record Columna(String clave, String titulo) { }

    public record FilaKardexDto(Long productoId, String producto, String codigoContable, String idKardex,
                                String familia, double saldoInicial, Map<String, Double> produccion,
                                double totalProduccion, Map<String, Double> devoluciones, double totalDevoluciones,
                                double otrasEntradas, Map<String, Double> salidas, double otrasSalidas,
                                double totalSalidas, double saldoFinal, int movimientos) { }

    public record KardexBodega(Long bodegaId, String bodega, LocalDate desde, LocalDate hasta,
                               List<Columna> turnos, List<Columna> devoluciones, List<Columna> salidas,
                               List<FilaKardexDto> filas, FilaKardexDto total) { }

    public record ExistenciaDto(Long productoId, String producto, String codigoContable, String idKardex,
                                String familia, String tipoProducto, Long areaId, String area,
                                double kg, int certificados, double kgCertificados, double kgSinCertificado,
                                String unidad, Double unidades) { }

    public record Existencias(LocalDate fecha, List<ExistenciaDto> filas, double totalKg, int totalCertificados) { }

    public record LineaKardexProducto(Long movimientoId, LocalDate fecha, String tipo, String tipoNombre,
                                      String origen, String destino, String certificado, String turno,
                                      String maquina, double entrada, double salida, double saldo,
                                      String documento) { }

    public record KardexProducto(ProductoDto producto, Long bodegaId, String bodega, LocalDate desde,
                                 LocalDate hasta, double saldoInicial, double entradas, double salidas,
                                 double saldoFinal, List<LineaKardexProducto> lineas) { }

    public record DiferenciaDto(Long plantaId, String planta, String grupo, double recepcion, double devolucion,
                                double desperdicio, double real, double informadaSemielaborado,
                                double informadaTerminado, double informada, double diferencia, Double mermaPct,
                                String estado, LocalDate ultimaRecepcion, LocalDate ultimaInformada,
                                boolean informePendiente) { }

    public record Diferencias(LocalDate desde, LocalDate hasta, List<DiferenciaDto> filas,
                              DiferenciaDto totalSemielaborado, DiferenciaDto totalTerminado,
                              List<String> notas) { }

    public record ConsumoDto(Long plantaId, String planta, Long productoId, String producto, String codigoContable,
                             double salidas, double devoluciones, double neto, Double aplicado,
                             double porAplicar, String documento) { }

    public record Consumos(int anio, int mes, LocalDate desde, LocalDate hasta, List<ConsumoDto> filas,
                           double totalNeto, double totalAplicado, double totalPorAplicar, List<String> notas) { }

    public record ProduccionDto(Long plantaId, String planta, String turno, Long maquinaId, String maquina,
                                double kg, double toneladas, int registros) { }

    public record ProduccionMes(LocalDate desde, LocalDate hasta, List<ProduccionDto> detalle,
                                List<ProduccionDto> porPlanta, double totalKg) { }

    public record ZincDto(String calibre, double recibido, double devuelto, double disponible, double producido,
                          double capaReal, Double kgPorTonelada, double capaTeorica, double realMenosTeorica) { }

    public record Zinc(LocalDate desde, LocalDate hasta, Long plantaId, String planta,
                       double teoricoKgPorTonelada, List<ZincDto> filas, ZincDto total, List<String> notas) { }

    public record BalanceDto(Long areaId, String area, double saldoInicial, double entradas, double salidas,
                             double saldoFinal, Map<String, Double> entradasPorTipo,
                             Map<String, Double> salidasPorTipo) { }

    public record Balance(LocalDate desde, LocalDate hasta, List<BalanceDto> bodegas, double materiaPrimaRecibida,
                          double produccionInformada, double desperdicio, double ventasYDespachos,
                          double saldoInicial, double saldoFinal, List<String> notas) { }

    public record ControlCertificadoDto(Long certificadoId, String numero, String producto, String codigoContable,
                                        int movimientos, double kgEntrada, double kgSalida, double diferenciaKg,
                                        boolean productoDistinto, boolean salidaAntesDeEntrada, boolean abierto,
                                        String estado, String ubicacion) { }

    public record ControlCertificados(LocalDate desde, LocalDate hasta, int certificados, int pares, int abiertos,
                                      int conObservaciones, double kgAbiertos, int movimientosSinCertificado,
                                      double kgSinCertificado, List<ControlCertificadoDto> observados,
                                      List<MovimientoDto> sinCertificado) { }

    /* ===================== Periodos, inventario físico, consumo contable ===================== */

    public record PeriodoDto(Long id, int anio, int mes, String estado, String cerradoPor, Instant cerradoEn,
                             String observaciones, long movimientos, double existenciaFinalKg) { }

    public record PeriodoPeticion(@NotNull Integer anio, @NotNull Integer mes, @Size(max = 500) String observaciones) { }

    public record ConteoDto(Long id, LocalDate fechaCorte, Long areaId, String area, String estado,
                            String observaciones, String creadoPor, Instant creadoEn, String cerradoPor,
                            Instant cerradoEn, List<LineaConteoDto> lineas, double totalFisico,
                            double totalKardex, double totalDiferencia) { }

    public record LineaConteoDto(Long id, Long productoId, String producto, String codigoContable,
                                 double kgFisico, Double kgKardex, Double diferencia, String observaciones) { }

    public record ConteoPeticion(@NotNull(message = "Indica la fecha de corte") LocalDate fechaCorte,
                                 @NotNull(message = "Elige la bodega") Long areaId,
                                 @Size(max = 500) String observaciones) { }

    public record LineaConteoPeticion(@NotNull(message = "Elige el producto") Long productoId,
                                      @NotNull(message = "Indica los kg contados")
                                      @DecimalMin(value = "0", message = "Los kg no pueden ser negativos") BigDecimal kgFisico,
                                      @Size(max = 300) String observaciones) { }

    public record ConsumoContablePeticion(@NotNull Integer anio, @NotNull Integer mes,
                                          @NotNull(message = "Elige la planta") Long areaId,
                                          @NotNull(message = "Elige el producto") Long productoId,
                                          @NotNull(message = "Indica los kg aplicados")
                                          @DecimalMin(value = "0", message = "Los kg no pueden ser negativos") BigDecimal kgAplicado,
                                          @Size(max = 40) String documento,
                                          @Size(max = 300) String observaciones) { }

    /* ===================== Importación ===================== */

    public record ImportacionPeticion(@NotBlank(message = "Indica el nombre del archivo")
                                      @Size(max = 200) String archivo,
                                      @NotBlank(message = "El archivo está vacío") String contenido) { }

    public record ErrorFila(int fila, String mensaje) { }

    public record ResumenImportacion(String archivo, int lineas, int filasConDatos, int validas, int conError,
                                     Map<String, Integer> porTipo, Map<String, Double> kgPorTipo,
                                     int certificadosNuevos, int certificadosExistentes,
                                     LocalDate desde, LocalDate hasta, List<ErrorFila> errores,
                                     List<ErrorFila> avisos, boolean guardado, Long importacionId,
                                     List<String> notas) { }

    public record ImportacionDto(Long id, String archivo, int filas, int movimientos, String creadoPor,
                                 Instant creadoEn, String observaciones) {
        public static ImportacionDto de(Importacion i) {
            return new ImportacionDto(i.getId(), i.getArchivo(), i.getFilas(), i.getMovimientos(), i.getCreadoPor(),
                    i.getCreadoEn(), i.getObservaciones());
        }
    }
}
