package ni.com.incasa.pesaje.catalogo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Id «SEM…» del KARDEX: el mismo producto visto desde la bodega SEM. En la
 * hoja Movimientos, MID(Id,1,3)="SEM" convierte el origen en 01; aquí esa
 * equivalencia es explícita y sólo se usa al importar.
 */
@Entity
@Table(name = "producto_alias")
public class ProductoAlias {

    @Id
    @Column(length = 24)
    private String alias;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id")
    private Producto producto;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "area_id")
    private Area area;

    public String getAlias()       { return alias; }
    public Producto getProducto()  { return producto; }
    public Area getArea()          { return area; }
}
