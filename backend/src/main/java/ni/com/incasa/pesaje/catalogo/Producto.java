package ni.com.incasa.pesaje.catalogo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/**
 * Lo que se fabrica o se mueve: clavos, alambre, púas, malla… y, desde el
 * KARDEX (V5), cada producto del catálogo «Cat. Prod» con su Id KARDEX
 * (TRE14, GALP13E…), código contable CC-TT-NNNN, familia (centro de costo),
 * tipo, calibre, SAE y unidad de presentación.
 *
 * Los campos del KARDEX son opcionales: los productos genéricos anteriores
 * siguen funcionando igual en las producciones.
 */
@Entity
@Table(name = "producto")
public class Producto extends ElementoCatalogo {

    @Column(name = "id_kardex", length = 24)
    private String idKardex;

    @Column(name = "codigo_contable", length = 16)
    private String codigoContable;

    /** Familia: centro de costo al que pertenece (TRE, GAL, CLA…). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "area_id")
    private Area familia;

    @Column(name = "tipo_producto", length = 2)
    private String tipoProducto;

    @Column(length = 16)
    private String calibre;

    @Column(length = 12)
    private String sae;

    /** Unidad de presentación (rollo, atado, qq…). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unidad_id")
    private UnidadMedida unidad;

    @Column(name = "kg_por_unidad", precision = 12, scale = 4)
    private BigDecimal kgPorUnidad;

    @Column(name = "numero_kardex")
    private Integer numeroKardex;

    /** Código sin encabezado de la columna C de Cat. Prod (p. ej. 0402-0001). */
    @Column(name = "codigo_alterno", length = 30)
    private String codigoAlterno;

    public String getIdKardex()          { return idKardex; }
    public String getCodigoContable()    { return codigoContable; }
    public Area getFamilia()             { return familia; }
    public String getTipoProducto()      { return tipoProducto; }
    public String getCalibre()           { return calibre; }
    public String getSae()               { return sae; }
    public UnidadMedida getUnidad()      { return unidad; }
    public BigDecimal getKgPorUnidad()   { return kgPorUnidad; }
    public Integer getNumeroKardex()     { return numeroKardex; }
    public String getCodigoAlterno()     { return codigoAlterno; }
    public void setCodigoAlterno(String v)     { this.codigoAlterno = v; }

    public void setIdKardex(String v)          { this.idKardex = v; }
    public void setCodigoContable(String v)    { this.codigoContable = v; }
    public void setFamilia(Area v)             { this.familia = v; }
    public void setTipoProducto(String v)      { this.tipoProducto = v; }
    public void setCalibre(String v)           { this.calibre = v; }
    public void setSae(String v)               { this.sae = v; }
    public void setUnidad(UnidadMedida v)      { this.unidad = v; }
    public void setKgPorUnidad(BigDecimal v)   { this.kgPorUnidad = v; }
    public void setNumeroKardex(Integer v)     { this.numeroKardex = v; }

    /** «02-02-0052 · Trefilado Calibre 14 Estándar» o sólo el nombre. */
    public String etiqueta() {
        return codigoContable == null ? getNombre() : codigoContable + " · " + getNombre();
    }

    /** Tipo 06 = desperdicio (también 02-04-…: desperdicios de trefilado). */
    public boolean esDesperdicio() {
        return "06".equals(tipoProducto) || (codigoContable != null && codigoContable.startsWith("02-04-"));
    }
}
