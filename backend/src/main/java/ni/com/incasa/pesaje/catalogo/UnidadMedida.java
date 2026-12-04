package ni.com.incasa.pesaje.catalogo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Unidad en que se mide la CANTIDAD a producir (kg, pie, und…). No es la
 * unidad del peso: el peso es siempre kg.
 */
@Entity
@Table(name = "unidad_medida")
public class UnidadMedida extends ElementoCatalogo {

    @Column(nullable = false, length = 10)
    private String codigo;

    /** Kilos por unidad (qq = 45.36, lb = 0.45359, t = 1000). Null si no aplica. */
    @Column(name = "factor_kg", precision = 12, scale = 5)
    private BigDecimal factorKg;

    @Override
    public String getCodigo()     { return codigo; }
    public void setCodigo(String v) { this.codigo = v; }
    public BigDecimal getFactorKg()   { return factorKg; }
    public void setFactorKg(BigDecimal v) { this.factorKg = v; }
}
