package ni.com.incasa.pesaje.config;

import ni.com.incasa.pesaje.comun.Auditor;
import ni.com.incasa.pesaje.usuario.Rol;
import ni.com.incasa.pesaje.usuario.Usuario;
import ni.com.incasa.pesaje.usuario.UsuarioRepositorio;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * SOLO instalador de demostración (perfil «escritorio»).
 *
 * Crea cuentas predefinidas para que los compañeros entren sin pasar por la
 * configuración inicial. Las claves están en COMO-USAR-INCASA.txt.
 * Nunca se activa en planta: allí no existe el perfil «escritorio».
 * Si la cuenta ya existe (o ya hay propietario) no la toca.
 */
@Component
@Profile("escritorio")
public class CuentasDemo implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CuentasDemo.class);

    private final UsuarioRepositorio usuarios;
    private final PasswordEncoder encoder;
    private final Auditor auditor;
    private final String clave;

    public CuentasDemo(UsuarioRepositorio usuarios, PasswordEncoder encoder, Auditor auditor,
                       @Value("${incasa.demo.clave:Forja2026}") String clave) {
        this.usuarios = usuarios;
        this.encoder = encoder;
        this.auditor = auditor;
        this.clave = clave;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!usuarios.existsByRol(Rol.PROPIETARIO)) {
            Usuario admin = crear("admin", "Administrador", "Demostración", Rol.PROPIETARIO, null);
            auditor.anotar(admin, "CONFIGURACION_INICIAL", "usuario", admin.getId(),
                    "Propietario predefinido del instalador de demostración");
        }
        crear("supervisor", "Supervisor", "Demostración", Rol.SUPERVISOR, "admin");
        crear("operario", "Operario", "Demostración", Rol.OPERARIO, "admin");
    }

    private Usuario crear(String usuario, String nombres, String apellidos, Rol rol, String creadoPor) {
        if (usuarios.existsByUsuarioIgnoreCase(usuario)) return null;
        Usuario u = usuarios.saveAndFlush(new Usuario(usuario, nombres, apellidos, null, rol,
                encoder.encode(clave), creadoPor));
        log.info("Cuenta de demostración creada: {} ({})", usuario, rol);
        return u;
    }
}
