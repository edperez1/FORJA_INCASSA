package ni.com.incasa.pesaje.catalogo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Máquina de una planta (Movimientos!I del KARDEX: trefiladoras 1, 2, 5…). */
@Entity
@Table(name = "maquina")
public class Maquina {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 10)
    private String codigo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "area_id")
    private Area area;

    @Column(length = 120)
    private String descripcion;

    @Column(nullable = false)
    private boolean activa = true;

    public Long getId()             { return id; }
    public String getCodigo()       { return codigo; }
    public Area getArea()           { return area; }
    public String getDescripcion()  { return descripcion; }
    public boolean isActiva()       { return activa; }

    public void setCodigo(String v)      { this.codigo = v; }
    public void setArea(Area v)          { this.area = v; }
    public void setDescripcion(String v) { this.descripcion = v; }
    public void setActiva(boolean v)     { this.activa = v; }
}
