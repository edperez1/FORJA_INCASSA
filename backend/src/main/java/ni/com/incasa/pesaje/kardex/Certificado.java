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
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.usuario.Usuario;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Certificado de una bobina según el procedimiento de INCASA: el número se
 * REGISTRA tal como lo emite la planta (no lo genera el sistema) y acompaña a
 * la bobina en todos sus movimientos (Movimientos!P del KARDEX).
 */
@Entity
@Table(name = "certificado")
public class Certificado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20, updatable = false)
    private String numero;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @Column(name = "peso_kg", nullable = false, precision = 12, scale = 2)
    private BigDecimal pesoKg;

    @Column(nullable = false)
    private LocalDate fecha;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "area_emisora_id")
    private Area areaEmisora;

    @Column(name = "pesaje_id")
    private Long pesajeId;

    @Column(nullable = false, length = 12, updatable = false)
    private String registro = "MANUAL";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private EstadoCertificado estado = EstadoCertificado.SIN_UBICAR;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "area_actual_id")
    private Area areaActual;

    @Column(length = 500)
    private String observaciones;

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

    protected Certificado() { }

    public Certificado(String numero, Producto producto, BigDecimal pesoKg, LocalDate fecha, Usuario quien) {
        this.numero = numero;
        this.producto = producto;
        this.pesoKg = pesoKg;
        this.fecha = fecha;
        this.creadoPor = quien.nombreCompleto();
        this.creadoEn = Instant.now();
    }

    public void ubicar(EstadoCertificado estado, Area area) {
        this.estado = estado;
        this.areaActual = area;
    }

    public void anular(Usuario quien, String motivo) {
        this.anuladoEn = Instant.now();
        this.anuladoPor = quien.getUsuario();
        this.motivoAnulacion = motivo;
        this.estado = EstadoCertificado.ANULADO;
        this.areaActual = null;
    }

    public void marcarModificado(Usuario quien) {
        this.modificadoEn = Instant.now();
        this.modificadoPor = quien.getUsuario();
    }

    public boolean vigente() { return anuladoEn == null; }

    public Long getId()                    { return id; }
    public String getNumero()              { return numero; }
    public Producto getProducto()          { return producto; }
    public BigDecimal getPesoKg()          { return pesoKg; }
    public LocalDate getFecha()            { return fecha; }
    public Area getAreaEmisora()           { return areaEmisora; }
    public Long getPesajeId()              { return pesajeId; }
    public String getRegistro()            { return registro; }
    public EstadoCertificado getEstado()   { return estado; }
    public Area getAreaActual()            { return areaActual; }
    public String getObservaciones()       { return observaciones; }
    public String getCreadoPor()           { return creadoPor; }
    public Instant getCreadoEn()           { return creadoEn; }
    public Instant getModificadoEn()       { return modificadoEn; }
    public String getModificadoPor()       { return modificadoPor; }
    public Instant getAnuladoEn()          { return anuladoEn; }
    public String getAnuladoPor()          { return anuladoPor; }
    public String getMotivoAnulacion()     { return motivoAnulacion; }

    public void setProducto(Producto v)      { this.producto = v; }
    public void setPesoKg(BigDecimal v)      { this.pesoKg = v; }
    public void setFecha(LocalDate v)        { this.fecha = v; }
    public void setAreaEmisora(Area v)       { this.areaEmisora = v; }
    public void setPesajeId(Long v)          { this.pesajeId = v; }
    public void setRegistro(String v)        { this.registro = v; }
    public void setObservaciones(String v)   { this.observaciones = v; }
}
