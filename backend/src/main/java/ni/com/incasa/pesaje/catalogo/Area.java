package ni.com.incasa.pesaje.catalogo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Área de planta. Sirve como área de PROCESO y de DESTINO de una producción
 * y, desde el KARDEX (V5), también como CENTRO DE COSTO: plantas, bodegas
 * (SEM, DES, PT), orígenes de materia prima (ALA, IMP), consumos internos
 * (15.x) y destinos (venta, segunda, amarra…).
 *
 * La clave del KARDEX es la ABREVIATURA: el código contable se repite
 * (00 = ALA e IMP; 05 = GAL y REG; 08 = ROL, ALT, ALG y ALR).
 */
@Entity
@Table(name = "area")
public class Area extends ElementoCatalogo {

    @Column(length = 8)
    private String abreviatura;

    @Column(name = "codigo_contable", length = 8)
    private String codigoContable;

    /** {@link ClaseCentro}; null en las áreas anteriores al KARDEX. */
    @Column(length = 10)
    private String clase;

    /** Planta física que agrupa a esta familia en las diferencias (ALR → REC, ALG → ROL). */
    @Column(name = "planta_id")
    private Long plantaId;

    public String getAbreviatura()    { return abreviatura; }
    public String getCodigoContable() { return codigoContable; }
    public String getClase()          { return clase; }
    public ClaseCentro claseCentro()  { return ClaseCentro.desde(clase); }
    public Long getPlantaId()         { return plantaId; }
    public void setPlantaId(Long v)   { this.plantaId = v; }

    public void setAbreviatura(String v)    { this.abreviatura = v; }
    public void setCodigoContable(String v) { this.codigoContable = v; }
    public void setClase(String v)          { this.clase = v; }

    /** «TRE · Trefilado», o sólo el nombre si el área no es del KARDEX. */
    public String etiqueta() {
        return abreviatura == null ? getNombre() : abreviatura + " · " + getNombre();
    }

    public boolean esBodega() { return claseCentro() == ClaseCentro.BODEGA; }
}
