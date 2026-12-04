package ni.com.incasa.pesaje.kardex;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import ni.com.incasa.pesaje.catalogo.Area;
import ni.com.incasa.pesaje.usuario.Usuario;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Inventario físico de una bodega a una fecha de corte (hoja «N Lev Fis»).
 * El saldo del KARDEX se calcula SIEMPRE a la misma fecha de corte: en el
 * Excel se mezclaban saldo final (ALA) y saldo inicial (TRE, GAL).
 */
@Entity
@Table(name = "conteo_fisico")
public class ConteoFisico {

    public static final String BORRADOR = "BORRADOR";
    public static final String CERRADO = "CERRADO";
    public static final String AJUSTADO = "AJUSTADO";
    public static final String ANULADO = "ANULADO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "fecha_corte", nullable = false)
    private LocalDate fechaCorte;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "area_id")
    private Area area;

    @Column(nullable = false, length = 10)
    private String estado = BORRADOR;

    @Column(length = 500)
    private String observaciones;

    @Column(name = "creado_por", nullable = false, length = 170)
    private String creadoPor;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(name = "cerrado_por", length = 40)
    private String cerradoPor;

    @Column(name = "cerrado_en")
    private Instant cerradoEn;

    protected ConteoFisico() { }

    public ConteoFisico(LocalDate fechaCorte, Area area, String observaciones, Usuario quien) {
        this.fechaCorte = fechaCorte;
        this.area = area;
        this.observaciones = observaciones;
        this.creadoPor = quien.nombreCompleto();
        this.creadoEn = Instant.now();
    }

    public void cambiarEstado(String nuevo, Usuario quien) {
        this.estado = nuevo;
        this.cerradoPor = quien.getUsuario();
        this.cerradoEn = Instant.now();
    }

    public Long getId()              { return id; }
    public LocalDate getFechaCorte() { return fechaCorte; }
    public Area getArea()            { return area; }
    public String getEstado()        { return estado; }
    public String getObservaciones() { return observaciones; }
    public String getCreadoPor()     { return creadoPor; }
    public Instant getCreadoEn()     { return creadoEn; }
    public String getCerradoPor()    { return cerradoPor; }
    public Instant getCerradoEn()    { return cerradoEn; }

    public void setObservaciones(String v) { this.observaciones = v; }
}
