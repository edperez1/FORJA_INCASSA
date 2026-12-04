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
import ni.com.incasa.pesaje.catalogo.Producto;
import ni.com.incasa.pesaje.usuario.Usuario;

import java.math.BigDecimal;
import java.time.Instant;

/** Consumo ya aplicado en el sistema contable (columna «SISTEMA» de la hoja CONS). */
@Entity
@Table(name = "consumo_contable")
public class ConsumoContable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false) private int anio;
    @Column(nullable = false) private int mes;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "area_id")
    private Area area;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @Column(name = "kg_aplicado", nullable = false, precision = 14, scale = 2)
    private BigDecimal kgAplicado;

    @Column(length = 40)
    private String documento;

    @Column(length = 300)
    private String observaciones;

    @Column(name = "registrado_por", nullable = false, length = 40)
    private String registradoPor;

    @Column(name = "registrado_en", nullable = false)
    private Instant registradoEn;

    protected ConsumoContable() { }

    public ConsumoContable(int anio, int mes, Area area, Producto producto) {
        this.anio = anio;
        this.mes = mes;
        this.area = area;
        this.producto = producto;
    }

    public void fijar(BigDecimal kg, String documento, String observaciones, Usuario quien) {
        this.kgAplicado = kg;
        this.documento = documento;
        this.observaciones = observaciones;
        this.registradoPor = quien.getUsuario();
        this.registradoEn = Instant.now();
    }

    public Long getId()               { return id; }
    public int getAnio()              { return anio; }
    public int getMes()               { return mes; }
    public Area getArea()             { return area; }
    public Producto getProducto()     { return producto; }
    public BigDecimal getKgAplicado() { return kgAplicado; }
    public String getDocumento()      { return documento; }
    public String getObservaciones()  { return observaciones; }
    public String getRegistradoPor()  { return registradoPor; }
    public Instant getRegistradoEn()  { return registradoEn; }
}
