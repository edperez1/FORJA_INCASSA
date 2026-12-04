package ni.com.incasa.pesaje.kardex;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Objects;

/** Inventario final de un periodo cerrado, por producto y bodega (Trans «F» del KARDEX). */
@Entity
@Table(name = "saldo_periodo")
@IdClass(SaldoPeriodo.Clave.class)
public class SaldoPeriodo {

    @Id @Column(name = "periodo_id")  private Long periodoId;
    @Id @Column(name = "producto_id") private Long productoId;
    @Id @Column(name = "area_id")     private Long areaId;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal kg;

    @Column(nullable = false)
    private int certificados;

    protected SaldoPeriodo() { }

    public SaldoPeriodo(Long periodoId, Long productoId, Long areaId, BigDecimal kg, int certificados) {
        this.periodoId = periodoId;
        this.productoId = productoId;
        this.areaId = areaId;
        this.kg = kg;
        this.certificados = certificados;
    }

    public Long getPeriodoId()   { return periodoId; }
    public Long getProductoId()  { return productoId; }
    public Long getAreaId()      { return areaId; }
    public BigDecimal getKg()    { return kg; }
    public int getCertificados() { return certificados; }

    public static class Clave implements Serializable {
        private Long periodoId;
        private Long productoId;
        private Long areaId;

        public Clave() { }

        @Override public boolean equals(Object o) {
            return o instanceof Clave c && Objects.equals(periodoId, c.periodoId)
                    && Objects.equals(productoId, c.productoId) && Objects.equals(areaId, c.areaId);
        }
        @Override public int hashCode() { return Objects.hash(periodoId, productoId, areaId); }
    }
}
