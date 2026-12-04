package ni.com.incasa.pesaje.kardex;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.catalogo.Maquina;
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.catalogo.UnidadMedida;
import ni.com.incasa.pesaje.usuario.Usuario;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Una fila del libro mayor del KARDEX (hoja Movimientos). Nunca se borra: se anula. */
@Entity
@Table(name = "movimiento")
public class Movimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3, updatable = false)
    private TipoMovimiento tipo;

    @Column(nullable = false)
    private LocalDate fecha;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", updatable = false)
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "origen_id", updatable = false)
    private Area origen;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destino_id", updatable = false)
    private Area destino;

    @Column(name = "peso_kg", nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal pesoKg;

    @Column(precision = 14, scale = 2)
    private BigDecimal cantidad;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id")
    private UnidadMedida unidad;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "certificado_id", updatable = false)
    private Certificado certificado;

    @Column(name = "pesaje_id", updatable = false)
    private Long pesajeId;

    @Column(name = "produccion_id")
    private Long produccionId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maquina_id")
    private Maquina maquina;

    @Column(length = 1)
    private String turno;

    @Column(length = 40)
    private String documento;

    @Column(length = 500)
    private String observaciones;

    @Column(nullable = false, length = 12, updatable = false)
    private String registro = "MANUAL";

    @Column(name = "importacion_id", updatable = false)
    private Long importacionId;

    @Column(name = "fila_origen", updatable = false)
    private Integer filaOrigen;

    @Column(name = "creado_por_id", nullable = false, updatable = false)
    private Long creadoPorId;

    @Column(name = "creado_por", nullable = false, length = 170, updatable = false)
    private String creadoPor;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @Column(name = "modificado_en")
    private Instant modificadoEn;

    @Column(name = "modificado_por", length = 40)
    private String modificadoPor;

    @Column(name = "anulado_en")
    private Instant anuladoEn;

    @Column(name = "anulado_por", length = 40)
    private String anuladoPor;

    @Column(name = "motivo_anulacion", length = 300)
    private String motivoAnulacion;

    protected Movimiento() { }

    public Movimiento(TipoMovimiento tipo, LocalDate fecha, Producto producto, Area origen, Area destino,
                      BigDecimal pesoKg, Usuario quien) {
        this.tipo = tipo;
        this.fecha = fecha;
        this.producto = producto;
        this.origen = origen;
        this.destino = destino;
        this.pesoKg = pesoKg;
        this.creadoPorId = quien.getId();
        this.creadoPor = quien.nombreCompleto();
        this.creadoEn = Instant.now();
    }

    public void anular(Usuario quien, String motivo) {
        this.anuladoEn = Instant.now();
        this.anuladoPor = quien.getUsuario();
        this.motivoAnulacion = motivo;
    }

    public void marcarModificado(Usuario quien) {
        this.modificadoEn = Instant.now();
        this.modificadoPor = quien.getUsuario();
    }

    public boolean vigente() { return anuladoEn == null; }

    public Long getId()                  { return id; }
    public TipoMovimiento getTipo()      { return tipo; }
    public LocalDate getFecha()          { return fecha; }
    public Producto getProducto()        { return producto; }
    public Area getOrigen()              { return origen; }
    public Area getDestino()             { return destino; }
    public BigDecimal getPesoKg()        { return pesoKg; }
    public BigDecimal getCantidad()      { return cantidad; }
    public UnidadMedida getUnidad()      { return unidad; }
    public Certificado getCertificado()  { return certificado; }
    public Long getPesajeId()            { return pesajeId; }
    public Long getProduccionId()        { return produccionId; }
    public Maquina getMaquina()          { return maquina; }
    public String getTurno()             { return turno; }
    public String getDocumento()         { return documento; }
    public String getObservaciones()     { return observaciones; }
    public String getRegistro()          { return registro; }
    public Long getImportacionId()       { return importacionId; }
    public Integer getFilaOrigen()       { return filaOrigen; }
    public Long getCreadoPorId()         { return creadoPorId; }
    public String getCreadoPor()         { return creadoPor; }
    public Instant getCreadoEn()         { return creadoEn; }
    public Instant getModificadoEn()     { return modificadoEn; }
    public String getModificadoPor()     { return modificadoPor; }
    public Instant getAnuladoEn()        { return anuladoEn; }
    public String getAnuladoPor()        { return anuladoPor; }
    public String getMotivoAnulacion()   { return motivoAnulacion; }

    public void setFecha(LocalDate v)           { this.fecha = v; }
    public void setCantidad(BigDecimal v)       { this.cantidad = v; }
    public void setUnidad(UnidadMedida v)       { this.unidad = v; }
    public void setCertificado(Certificado v)   { this.certificado = v; }
    public void setPesajeId(Long v)             { this.pesajeId = v; }
    public void setProduccionId(Long v)         { this.produccionId = v; }
    public void setMaquina(Maquina v)           { this.maquina = v; }
    public void setTurno(String v)              { this.turno = v; }
    public void setDocumento(String v)          { this.documento = v; }
    public void setObservaciones(String v)      { this.observaciones = v; }
    public void setRegistro(String v)           { this.registro = v; }
    public void setImportacionId(Long v)        { this.importacionId = v; }
    public void setFilaOrigen(Integer v)        { this.filaOrigen = v; }
}
