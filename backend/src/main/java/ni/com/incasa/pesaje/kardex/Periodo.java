package ni.com.incasa.pesaje.kardex;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import ni.com.incasa.pesaje.usuario.Usuario;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;

/** Mes contable del KARDEX. Cerrado, no admite movimientos con fecha dentro de él. */
@Entity
@Table(name = "periodo")
public class Periodo {

    public static final String ABIERTO = "ABIERTO";
    public static final String CERRADO = "CERRADO";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private int anio;

    @Column(nullable = false)
    private int mes;

    @Column(nullable = false, length = 10)
    private String estado = ABIERTO;

    @Column(name = "cerrado_por", length = 40)
    private String cerradoPor;

    @Column(name = "cerrado_en")
    private Instant cerradoEn;

    @Column(length = 500)
    private String observaciones;

    protected Periodo() { }

    public Periodo(YearMonth ym) {
        this.anio = ym.getYear();
        this.mes = ym.getMonthValue();
    }

    public void cerrar(Usuario quien, String obs) {
        this.estado = CERRADO;
        this.cerradoPor = quien.getUsuario();
        this.cerradoEn = Instant.now();
        this.observaciones = obs;
    }

    public void reabrir(String obs) {
        this.estado = ABIERTO;
        this.observaciones = obs;
    }

    public YearMonth mes()        { return YearMonth.of(anio, mes); }
    public LocalDate desde()      { return mes().atDay(1); }
    public LocalDate hasta()      { return mes().atEndOfMonth(); }
    public boolean cerrado()      { return CERRADO.equals(estado); }

    public Long getId()               { return id; }
    public int getAnio()              { return anio; }
    public int getMes()               { return mes; }
    public String getEstado()         { return estado; }
    public String getCerradoPor()     { return cerradoPor; }
    public Instant getCerradoEn()     { return cerradoEn; }
    public String getObservaciones()  { return observaciones; }
}
