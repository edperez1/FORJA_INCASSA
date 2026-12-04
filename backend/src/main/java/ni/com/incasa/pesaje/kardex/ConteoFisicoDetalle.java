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
import ni.com.incasa.pesaje.catalogo.Producto;

import java.math.BigDecimal;

/** Una línea del conteo físico: kg contados y, al cerrar, kg del KARDEX a la fecha de corte. */
@Entity
@Table(name = "conteo_fisico_detalle")
public class ConteoFisicoDetalle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conteo_id", nullable = false)
    private Long conteoId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @Column(name = "kg_fisico", nullable = false, precision = 14, scale = 2)
    private BigDecimal kgFisico;

    @Column(name = "kg_kardex", precision = 14, scale = 2)
    private BigDecimal kgKardex;

    @Column(length = 300)
    private String observaciones;

    protected ConteoFisicoDetalle() { }

    public ConteoFisicoDetalle(Long conteoId, Producto producto, BigDecimal kgFisico, String observaciones) {
        this.conteoId = conteoId;
        this.producto = producto;
        this.kgFisico = kgFisico;
        this.observaciones = observaciones;
    }

    public Long getId()              { return id; }
    public Long getConteoId()        { return conteoId; }
    public Producto getProducto()    { return producto; }
    public BigDecimal getKgFisico()  { return kgFisico; }
    public BigDecimal getKgKardex()  { return kgKardex; }
    public String getObservaciones() { return observaciones; }

    public void setKgFisico(BigDecimal v)   { this.kgFisico = v; }
    public void setKgKardex(BigDecimal v)   { this.kgKardex = v; }
    public void setObservaciones(String v)  { this.observaciones = v; }
}
