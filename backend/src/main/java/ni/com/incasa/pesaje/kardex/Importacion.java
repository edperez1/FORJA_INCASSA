package ni.com.incasa.pesaje.kardex;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import ni.com.incasa.pesaje.usuario.Usuario;

import java.time.Instant;

/** Un archivo de la hoja Movimientos importado. La huella impide cargarlo dos veces. */
@Entity
@Table(name = "importacion")
public class Importacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String archivo;

    @Column(nullable = false, length = 64)
    private String huella;

    @Column(nullable = false)
    private int filas;

    @Column(nullable = false)
    private int movimientos;

    @Column(name = "creado_por_id", nullable = false)
    private Long creadoPorId;

    @Column(name = "creado_por", nullable = false, length = 170)
    private String creadoPor;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    @Column(length = 500)
    private String observaciones;

    protected Importacion() { }

    public Importacion(String archivo, String huella, int filas, Usuario quien) {
        this.archivo = archivo;
        this.huella = huella;
        this.filas = filas;
        this.creadoPorId = quien.getId();
        this.creadoPor = quien.nombreCompleto();
        this.creadoEn = Instant.now();
    }

    public Long getId()              { return id; }
    public String getArchivo()       { return archivo; }
    public String getHuella()        { return huella; }
    public int getFilas()            { return filas; }
    public int getMovimientos()      { return movimientos; }
    public String getCreadoPor()     { return creadoPor; }
    public Instant getCreadoEn()     { return creadoEn; }
    public String getObservaciones() { return observaciones; }

    public void setMovimientos(int v)      { this.movimientos = v; }
    public void setObservaciones(String v) { this.observaciones = v; }
}
