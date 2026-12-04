package ni.com.incasa.pesaje.catalogo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Tipo de producto: el «TT» del código contable CC-TT-NNNN (Catalog CC!G18:H23). */
@Entity
@Table(name = "tipo_producto")
public class TipoProducto {

    @Id
    @Column(length = 2)
    private String codigo;

    @Column(nullable = false, length = 60)
    private String nombre;

    public String getCodigo() { return codigo; }
    public String getNombre() { return nombre; }
}
